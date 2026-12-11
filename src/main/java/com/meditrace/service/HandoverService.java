package com.meditrace.service;

import com.meditrace.blockchain.Miner;
import com.meditrace.blockchain.MiningTask;
import com.meditrace.dao.BatchDAO;
import com.meditrace.dao.PackDAO;
import com.meditrace.dao.RecallDAO;
import com.meditrace.dao.TransactionDAO;
import com.meditrace.dao.UserDAO;
import com.meditrace.exception.DataAccessException;
import com.meditrace.exception.MediTraceException;
import com.meditrace.exception.UnauthorizedException;
import com.meditrace.model.Batch;
import com.meditrace.model.Consignment;
import com.meditrace.model.HandoverPanel;
import com.meditrace.model.Pack;
import com.meditrace.model.PackStatus;
import com.meditrace.model.Role;
import com.meditrace.model.StockLine;
import com.meditrace.model.Transaction;
import com.meditrace.model.TxType;
import com.meditrace.model.User;
import com.meditrace.util.AppConstants;
import com.meditrace.util.ConnectionProvider;
import com.meditrace.util.DateUtil;
import com.meditrace.util.HashUtil;
import com.meditrace.util.ValidationUtil;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * The custody chain after a batch is registered:
 * <pre>
 *   Manufacturer --ship--&gt; Distributor --receive, ship--&gt; Pharmacy --receive, sell--&gt; Customer
 * </pre>
 * <ul>
 *   <li>{@link #ship} - the holder sends N in-stock packs of a batch to the next role. In ONE
 *       JDBC transaction it locks the packs, writes a HANDOVER transaction, moves the packs to
 *       the receiver as IN_TRANSIT and records which packs travelled; after the commit the
 *       HANDOVER is queued for the Miner (same pattern as {@link BatchService}).</li>
 *   <li>{@link #receive} - the receiver confirms the consignment; its packs become IN_CHAIN
 *       (in stock) with the receiver.</li>
 *   <li>{@link #sell} - a pharmacy marks one pack SOLD and records the city of sale. A later
 *       scan of that code then shows "Possible fake".</li>
 * </ul>
 * Every rule (role, current holder, quantity, pack status, recall, expiry) is checked on
 * the server, and the SQL updates repeat the holder/status guards so concurrent requests
 * cannot double-ship or double-sell a pack.
 */
public class HandoverService {

    private static final Logger LOG = Logger.getLogger(HandoverService.class.getName());

    /** Maximum rows in the dashboard pick lists. */
    static final int LIST_LIMIT = 50;
    /** Maximum pack codes offered in the pharmacy's "sell" pick list. */
    static final int SELLABLE_LIMIT = 200;

    private final Miner miner;
    private final PackDAO packDAO;
    private final BatchDAO batchDAO;
    private final TransactionDAO transactionDAO;
    private final UserDAO userDAO;
    private final RecallDAO recallDAO;
    private final ConnectionProvider connections;

    /**
     * Production constructor: DAOs and connections use MySQL.
     *
     * @param miner the background miner that seals HANDOVER records (may be null in tools)
     */
    public HandoverService(Miner miner) {
        this(miner, new PackDAO(), new BatchDAO(), new TransactionDAO(), new UserDAO(), new RecallDAO(),
                ConnectionProvider.mysql());
    }

    /**
     * Constructor with every collaborator supplied (used by unit tests with Mockito mocks).
     *
     * @param miner          miner to queue sealed transactions on (may be null)
     * @param packDAO        packs table
     * @param batchDAO       batches table
     * @param transactionDAO transactions and transaction_packs tables
     * @param userDAO        users table
     * @param recallDAO      recalls table
     * @param connections    source of the connection used for the JDBC transactions
     */
    public HandoverService(Miner miner, PackDAO packDAO, BatchDAO batchDAO, TransactionDAO transactionDAO,
                           UserDAO userDAO, RecallDAO recallDAO, ConnectionProvider connections) {
        this.miner = miner;
        this.packDAO = packDAO;
        this.batchDAO = batchDAO;
        this.transactionDAO = transactionDAO;
        this.userDAO = userDAO;
        this.recallDAO = recallDAO;
        this.connections = connections;
    }

    // ================================================================ ship

    /**
     * Ships {@code quantity} in-stock packs of a batch from {@code sender} to {@code receiverId}.
     *
     * @param sender     the logged-in manufacturer or distributor
     * @param batchNo    batch to ship from (e.g. "B1023")
     * @param receiverId user id of the distributor / pharmacy receiving the stock
     * @param quantity   number of packs
     * @param remarks    optional note such as an invoice number (max 255 chars)
     * @return the saved HANDOVER transaction (block index still null; the Miner seals it)
     * @throws UnauthorizedException if the sender's role cannot ship, the receiver has the
     *                               wrong role, or the sender holds no stock of the batch
     * @throws MediTraceException    for invalid input, recalled/expired batches or too few packs
     */
    public Transaction ship(User sender, String batchNo, long receiverId, int quantity, String remarks)
            throws MediTraceException {
        Optional<Role> next = sender.getShipsToRole();
        if (next.isEmpty()) {
            throw new UnauthorizedException("A " + sender.getRole().getDisplayName().toLowerCase()
                    + " sells packs to customers and cannot ship stock onward.");
        }
        if (quantity < 1 || quantity > AppConstants.MAX_PACKS_PER_BATCH) {
            throw new MediTraceException("Quantity must be between 1 and " + AppConstants.MAX_PACKS_PER_BATCH + ".");
        }
        String no = ValidationUtil.normalisePackCode(batchNo);
        Batch batch = batchDAO.findByBatchNo(no)
                .orElseThrow(() -> new MediTraceException("There is no batch numbered " + no + "."));
        User receiver = userDAO.findById(receiverId)
                .orElseThrow(() -> new MediTraceException("Please choose who receives the consignment."));
        if (!sender.canShipTo(receiver.getRole())) {
            throw new UnauthorizedException("A " + sender.getRole().getDisplayName().toLowerCase()
                    + " can only ship to a " + next.get().getDisplayName().toLowerCase() + ".");
        }
        ensureSaleable(batch, "shipped");
        RecordSigner.requireKey(sender);                 // must be able to sign before writing anything

        Transaction handover = new Transaction();
        handover.setBatchId(batch.getBatchId());
        handover.setTxType(TxType.HANDOVER);
        handover.setFromUserId(sender.getUserId());
        handover.setToUserId(receiver.getUserId());
        handover.setQuantity(quantity);
        handover.setTxTime(now());
        handover.setRemarks(ValidationUtil.truncate(ValidationUtil.clean(remarks), 255));

        try (Connection con = connections.getConnection()) {
            con.setAutoCommit(false);                                   // start the JDBC transaction
            try {
                List<Pack> packs = packDAO.lockInStock(con, batch.getBatchId(), sender.getUserId(), quantity);
                if (packs.isEmpty()) {
                    throw new UnauthorizedException("You do not hold any packs of batch " + no + " in stock.");
                }
                if (packs.size() < quantity) {
                    throw new MediTraceException("You hold only " + packs.size() + " pack"
                            + (packs.size() == 1 ? "" : "s") + " of batch " + no + " in stock.");
                }
                List<Long> ids = packs.stream().map(Pack::getPackId).toList();
                transactionDAO.insert(con, handover);
                if (packDAO.moveToHolder(con, ids, receiver.getUserId(), PackStatus.IN_TRANSIT) != quantity) {
                    throw new DataAccessException("Pack holders changed during the handover");
                }
                transactionDAO.insertPackLinks(con, handover.getTxId(), ids);
                // The sender signs the record together with the exact list of packs handed over.
                String packsHash = HashUtil.fingerprintCodes(packs.stream().map(Pack::getPackCode).toList());
                handover.setSignature(RecordSigner.sign(sender, handover, packsHash));
                transactionDAO.saveSignature(con, handover.getTxId(), handover.getSignature());
                con.commit();                                           // all changes become permanent together
            } catch (MediTraceException | RuntimeException e) {
                con.rollback();                                         // nothing half-shipped can remain
                LOG.warning("Handover of " + no + " rolled back: " + e.getMessage());
                throw e;
            } finally {
                con.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not ship batch " + no, e);
        }

        queueForMining(handover);
        LOG.info("Shipped " + quantity + " packs of " + no + " from " + sender.getUsername()
                + " to " + receiver.getUsername() + " (tx " + handover.getTxId() + ")");
        return handover;
    }

    // ================================================================ receive

    /**
     * Confirms receipt of a consignment shipped to {@code receiver}.
     *
     * @param receiver the logged-in distributor or pharmacy
     * @param txId     the HANDOVER transaction id
     * @return the number of packs now in the receiver's stock
     * @throws UnauthorizedException if the consignment was not shipped to this user
     * @throws MediTraceException    if it does not exist or was already received
     */
    public int receive(User receiver, long txId) throws MediTraceException {
        Transaction tx = transactionDAO.findById(txId)
                .orElseThrow(() -> new MediTraceException("Consignment #" + txId + " was not found."));
        if (tx.getTxType() != TxType.HANDOVER || tx.getToUserId() == null
                || tx.getToUserId() != receiver.getUserId()) {
            throw new UnauthorizedException("Consignment #" + txId + " was not shipped to you.");
        }
        if (tx.isReceived()) {
            throw new MediTraceException("Consignment #" + txId + " was already received on "
                    + tx.getReceivedAtText() + ".");
        }

        int received;
        try (Connection con = connections.getConnection()) {
            con.setAutoCommit(false);
            try {
                if (!transactionDAO.markReceived(con, txId, receiver.getUserId(), now())) {
                    throw new MediTraceException("Consignment #" + txId + " was already received.");
                }
                received = packDAO.markReceived(con, txId, receiver.getUserId());
                con.commit();
            } catch (MediTraceException | RuntimeException e) {
                con.rollback();
                throw e;
            } finally {
                con.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not receive consignment #" + txId, e);
        }
        LOG.info(receiver.getUsername() + " received consignment #" + txId + " (" + received + " packs)");
        return received;
    }

    // ================================================================ sell

    /**
     * Marks one pack as sold to a customer.
     *
     * @param pharmacy the logged-in pharmacy
     * @param rawCode  the pack code (as typed or scanned)
     * @param city     city of sale; blank means the pharmacy's own city
     * @return the pack, now SOLD
     * @throws UnauthorizedException if the user is not a pharmacy or does not hold the pack
     * @throws MediTraceException    if the code is unknown, the pack is not on the shelf
     *                               (in transit or already sold), or its batch is recalled/expired
     */
    public Pack sell(User pharmacy, String rawCode, String city) throws MediTraceException {
        if (!pharmacy.canSellToCustomer()) {                            // polymorphic permission check
            throw new UnauthorizedException("Only pharmacies can sell packs to customers.");
        }
        String code = ValidationUtil.normalisePackCode(rawCode);
        if (!ValidationUtil.isValidPackCode(code)) {
            throw new MediTraceException("'" + ValidationUtil.truncate(code, 40)
                    + "' is not a valid pack code (e.g. MT-B1023-7F3A9C).");
        }
        Pack pack = packDAO.findByCode(code)
                .orElseThrow(() -> new MediTraceException("No pack is registered with code " + code + "."));
        if (pack.getCurrentHolderId() == null || pack.getCurrentHolderId() != pharmacy.getUserId()) {
            throw new UnauthorizedException("Pack " + code + " is not in your stock.");
        }
        if (pack.getStatus() == PackStatus.SOLD) {
            throw new MediTraceException("Pack " + code + " was already sold on " + pack.getSoldAtText() + ".");
        }
        if (pack.getStatus() == PackStatus.IN_TRANSIT) {
            throw new MediTraceException("Pack " + code + " is still in transit. Confirm receipt of its "
                    + "consignment first.");
        }
        Batch batch = batchDAO.findById(pack.getBatchId())
                .orElseThrow(() -> new DataAccessException("Batch of pack " + code + " is missing"));
        ensureSaleable(batch, "sold");

        String soldCity = ValidationUtil.truncate(
                Optional.ofNullable(ValidationUtil.clean(city)).orElse(pharmacy.getCity()), 60);
        LocalDateTime soldAt = now();
        if (!packDAO.markSold(pack.getPackId(), pharmacy.getUserId(), soldCity, soldAt)) {
            throw new MediTraceException("Pack " + code + " changed while it was being sold. Please try again.");
        }
        pack.setStatus(PackStatus.SOLD);
        pack.setSoldCity(soldCity);
        pack.setSoldAt(soldAt);
        LOG.info(pharmacy.getUsername() + " sold " + code + " in " + soldCity);
        return pack;
    }

    // ================================================================ dashboard data

    /**
     * Collects the pick lists for the handover forms on the user's dashboard.
     *
     * @param user the logged-in user
     * @return recipients, shippable batches, incoming consignments and sellable codes
     * @throws DataAccessException on database errors
     */
    public HandoverPanel buildPanel(User user) throws DataAccessException {
        long id = user.getUserId();
        Optional<Role> next = user.getShipsToRole();
        List<User> recipients = next.isPresent() ? userDAO.findByRole(next.get()) : List.of();
        List<StockLine> shippable = next.isPresent()
                ? batchDAO.findStockByHolder(id, LIST_LIMIT).stream()
                        .filter(s -> s.getInChain() > 0 && !s.isRecalled()).toList()
                : List.of();
        List<Consignment> incoming = user.getRole() == Role.MANUFACTURER
                ? List.of() : transactionDAO.findIncoming(id, LIST_LIMIT);
        List<String> sellable = user.canSellToCustomer()
                ? packDAO.findCodesByHolderAndStatus(id, PackStatus.IN_CHAIN, SELLABLE_LIMIT)
                : List.of();
        return new HandoverPanel(recipients, shippable, incoming, sellable);
    }

    // ================================================================ helpers

    /** Recalled or expired stock must not move further down the chain. */
    private void ensureSaleable(Batch batch, String action) throws MediTraceException {
        if (recallDAO.findActiveByBatch(batch.getBatchId()).isPresent()) {
            throw new MediTraceException("Batch " + batch.getBatchNo() + " is under an active recall and cannot be "
                    + action + ".");
        }
        if (batch.getExpiryDate() != null && batch.getExpiryDate().isBefore(LocalDate.now(DateUtil.IST))) {
            throw new MediTraceException("Batch " + batch.getBatchNo() + " has expired and cannot be " + action + ".");
        }
    }

    /** Queues the committed transaction for the Miner (producer side of the queue). */
    private void queueForMining(Transaction tx) {
        if (miner != null) {
            miner.submit(MiningTask.of(tx.getTxId()));
        }
    }

    /** Current IST time in whole seconds (MySQL DATETIME precision), so Java and DB agree. */
    private static LocalDateTime now() {
        return LocalDateTime.now(DateUtil.IST).truncatedTo(ChronoUnit.SECONDS);
    }
}
