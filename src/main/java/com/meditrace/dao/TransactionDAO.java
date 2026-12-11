package com.meditrace.dao;

import com.meditrace.exception.DataAccessException;
import com.meditrace.model.ActivityItem;
import com.meditrace.model.Consignment;
import com.meditrace.model.Transaction;
import com.meditrace.model.TxType;
import com.meditrace.util.ConnectionProvider;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * JDBC access to the {@code transactions} table (supply-chain events).
 * Append-only: rows are never updated except to record which block sealed them.
 */
public class TransactionDAO extends AbstractDAO implements GenericDAO<Transaction, Long> {

    /** Creates a DAO that uses the application's MySQL database. */
    public TransactionDAO() {
        super();
    }

    /**
     * Creates a DAO on a specific connection source.
     *
     * @param connections where to get JDBC connections (H2 in tests)
     */
    public TransactionDAO(ConnectionProvider connections) {
        super(connections);
    }

    private static final String COLUMNS =
            "tx_id, batch_id, tx_type, from_user_id, to_user_id, quantity, tx_time, block_index, remarks, received_at, "
                    + "signature";

    private static final String INSERT_SQL = "INSERT INTO transactions "
            + "(batch_id, tx_type, from_user_id, to_user_id, quantity, tx_time, remarks) VALUES (?, ?, ?, ?, ?, ?, ?)";

    private static final RowMapper<Transaction> MAPPER = rs -> {
        Transaction t = new Transaction();
        t.setTxId(rs.getLong("tx_id"));
        t.setBatchId(rs.getLong("batch_id"));
        t.setTxType(TxType.valueOf(rs.getString("tx_type")));
        t.setFromUserId(rs.getLong("from_user_id"));
        t.setToUserId(getNullableLong(rs, "to_user_id"));
        t.setQuantity(rs.getInt("quantity"));
        t.setTxTime(rs.getObject("tx_time", LocalDateTime.class));
        t.setBlockIndex(getNullableInt(rs, "block_index"));
        t.setRemarks(rs.getString("remarks"));
        t.setReceivedAt(rs.getObject("received_at", LocalDateTime.class));
        t.setSignature(rs.getString("signature"));
        return t;
    };

    @Override
    public Optional<Transaction> findById(Long id) throws DataAccessException {
        return queryOne("SELECT " + COLUMNS + " FROM transactions WHERE tx_id = ?", MAPPER, id);
    }

    @Override
    public List<Transaction> findAll() throws DataAccessException {
        return queryList("SELECT " + COLUMNS + " FROM transactions ORDER BY tx_time, tx_id", MAPPER);
    }

    @Override
    public Long save(Transaction t) throws DataAccessException {
        try (Connection con = open()) {
            return insert(con, t);
        } catch (SQLException e) {
            throw new DataAccessException("Could not save transaction", e);
        }
    }

    /** Insert on a caller-supplied connection (part of a JDBC transaction). */
    public long insert(Connection con, Transaction t) throws DataAccessException {
        long id = insertAndGetKey(con, INSERT_SQL, t.getBatchId(), t.getTxType(), t.getFromUserId(),
                t.getToUserId(), t.getQuantity(), t.getTxTime(), t.getRemarks());
        t.setTxId(id);
        return id;
    }

    @Override
    public long count() throws DataAccessException {
        return queryLong("SELECT COUNT(*) FROM transactions");
    }

    // ---------------------------------------------------------------- ledger support

    /**
     * Stores the acting user's digital signature for a record just inserted on this connection.
     *
     * @param con       the connection of the open JDBC transaction
     * @param txId      the record
     * @param signature Base64 RSA signature
     * @throws DataAccessException if the row does not exist or on SQL errors
     */
    public void saveSignature(Connection con, long txId, String signature) throws DataAccessException {
        if (executeUpdate(con, "UPDATE transactions SET signature = ? WHERE tx_id = ?", signature, txId) != 1) {
            throw new DataAccessException("Transaction " + txId + " not found for signing");
        }
    }

    /** Records which block sealed the transaction. Only allowed once (block_index IS NULL guard). */
    public boolean linkToBlock(Connection con, long txId, int blockIndex) throws DataAccessException {
        return executeUpdate(con, "UPDATE transactions SET block_index = ? WHERE tx_id = ? AND block_index IS NULL",
                blockIndex, txId) == 1;
    }

    /** Transactions waiting for the Miner, oldest first. */
    public List<Long> findUnanchoredIds() throws DataAccessException {
        return queryList("SELECT tx_id FROM transactions WHERE block_index IS NULL ORDER BY tx_time, tx_id",
                rs -> rs.getLong(1));
    }

    /** Full custody history of a batch, in time order (the verify-page journey). */
    public List<Transaction> findByBatch(long batchId) throws DataAccessException {
        return queryList("SELECT " + COLUMNS + " FROM transactions WHERE batch_id = ? ORDER BY tx_time, tx_id",
                MAPPER, batchId);
    }

    /**
     * Counts the consignments shipped to a user.
     *
     * @param userId the receiver
     * @return number of HANDOVER records
     * @throws DataAccessException on SQL errors
     */
    public long countHandoversTo(long userId) throws DataAccessException {
        return queryLong("SELECT COUNT(*) FROM transactions WHERE tx_type = 'HANDOVER' AND to_user_id = ?", userId);
    }

    /**
     * Counts the consignments shipped by a user.
     *
     * @param userId the sender
     * @return number of HANDOVER records
     * @throws DataAccessException on SQL errors
     */
    public long countHandoversFrom(long userId) throws DataAccessException {
        return queryLong("SELECT COUNT(*) FROM transactions WHERE tx_type = 'HANDOVER' AND from_user_id = ?", userId);
    }

    /**
     * Latest events involving a user, phrased from that user's point of view.
     * The lambda captures {@code userId} (a closure) to decide "Sent to" vs "Received from".
     */
    public List<ActivityItem> findRecentActivity(long userId, int limit) throws DataAccessException {
        String sql = "SELECT t.tx_type, t.from_user_id, t.quantity, t.tx_time, t.block_index, t.received_at, "
                + "b.batch_no, b.medicine_name, b.strength, "
                + "fu.company AS from_company, fu.city AS from_city, tu.company AS to_company, tu.city AS to_city "
                + "FROM transactions t "
                + "JOIN batches b ON b.batch_id = t.batch_id "
                + "JOIN users fu ON fu.user_id = t.from_user_id "
                + "LEFT JOIN users tu ON tu.user_id = t.to_user_id "
                + "WHERE t.from_user_id = ? OR t.to_user_id = ? "
                + "ORDER BY t.tx_time DESC, t.tx_id DESC LIMIT ?";
        return queryList(sql, rs -> {
            TxType type = TxType.valueOf(rs.getString("tx_type"));
            String headline;
            if (type == TxType.REGISTER) {
                headline = "Batch registered & sealed";
            } else if (rs.getLong("from_user_id") == userId) {
                headline = "Sent to " + rs.getString("to_company") + ", " + rs.getString("to_city");
            } else if (rs.getObject("received_at") == null) {
                headline = "Incoming from " + rs.getString("from_company") + ", " + rs.getString("from_city");
            } else {
                headline = "Received from " + rs.getString("from_company") + ", " + rs.getString("from_city");
            }
            return new ActivityItem(type, headline, rs.getString("batch_no"),
                    rs.getString("medicine_name") + " " + rs.getString("strength"),
                    rs.getInt("quantity"), rs.getObject("tx_time", LocalDateTime.class),
                    getNullableInt(rs, "block_index"));
        }, userId, userId, limit);
    }

    // ---------------------------------------------------------------- handover support

    /**
     * Records exactly which packs travelled in a handover (table {@code transaction_packs}),
     * as one JDBC batch on the caller's connection.
     *
     * @param con     connection of the surrounding JDBC transaction
     * @param txId    the HANDOVER transaction
     * @param packIds the packs shipped
     * @throws DataAccessException on SQL errors
     */
    public void insertPackLinks(Connection con, long txId, List<Long> packIds) throws DataAccessException {
        try (PreparedStatement ps = con.prepareStatement(
                "INSERT INTO transaction_packs (tx_id, pack_id) VALUES (?, ?)")) {
            for (Long packId : packIds) {
                bind(ps, txId, packId);
                ps.addBatch();
            }
            ps.executeBatch();
        } catch (SQLException e) {
            throw new DataAccessException("Could not link packs to transaction " + txId + ": " + e.getMessage(), e);
        }
    }

    /**
     * Stamps a handover as received. The guards make it succeed once only, and only for
     * the intended receiver.
     *
     * @param con        connection of the surrounding JDBC transaction
     * @param txId       the HANDOVER transaction
     * @param receiverId the user confirming receipt
     * @param receivedAt time of receipt
     * @return true if the row was updated
     * @throws DataAccessException on SQL errors
     */
    public boolean markReceived(Connection con, long txId, long receiverId, LocalDateTime receivedAt)
            throws DataAccessException {
        return executeUpdate(con, "UPDATE transactions SET received_at = ? WHERE tx_id = ? AND to_user_id = ? "
                + "AND tx_type = 'HANDOVER' AND received_at IS NULL", receivedAt, txId, receiverId) == 1;
    }

    /**
     * Consignments shipped to a user that are still waiting for confirmation.
     *
     * @param userId the receiver
     * @param limit  maximum rows
     * @return oldest first
     * @throws DataAccessException on SQL errors
     */
    public List<Consignment> findIncoming(long userId, int limit) throws DataAccessException {
        String sql = "SELECT t.tx_id, t.quantity, t.tx_time, t.received_at, t.block_index, t.remarks, "
                + "b.batch_no, b.medicine_name, b.strength, fu.company, fu.city "
                + "FROM transactions t JOIN batches b ON b.batch_id = t.batch_id "
                + "JOIN users fu ON fu.user_id = t.from_user_id "
                + "WHERE t.tx_type = 'HANDOVER' AND t.to_user_id = ? AND t.received_at IS NULL "
                + "ORDER BY t.tx_time, t.tx_id LIMIT ?";
        return queryList(sql, rs -> new Consignment(rs.getLong("tx_id"), rs.getString("batch_no"),
                rs.getString("medicine_name") + " " + rs.getString("strength"),
                rs.getString("company") + ", " + rs.getString("city"), rs.getInt("quantity"),
                rs.getObject("tx_time", LocalDateTime.class), rs.getObject("received_at", LocalDateTime.class),
                getNullableInt(rs, "block_index"), rs.getString("remarks")), userId, limit);
    }

    /**
     * Pack codes carried by one handover - sealed into its block as {@code packsHash}.
     *
     * @param txId the transaction
     * @return codes (unordered; callers sort before hashing)
     * @throws DataAccessException on SQL errors
     */
    public List<String> findPackCodesByTransaction(long txId) throws DataAccessException {
        return queryList("SELECT p.pack_code FROM transaction_packs tp JOIN packs p ON p.pack_id = tp.pack_id "
                + "WHERE tp.tx_id = ?", rs -> rs.getString(1), txId);
    }

    /**
     * For every transaction of a batch that has a pack list, the codes it carried.
     * Transactions without a pack list (older batch-level records) are absent from the map.
     *
     * @param batchId the batch
     * @return tx_id to pack codes
     * @throws DataAccessException on SQL errors
     */
    public Map<Long, List<String>> findPackCodesByBatch(long batchId) throws DataAccessException {
        Map<Long, List<String>> byTx = new HashMap<>();
        queryList("SELECT tp.tx_id, p.pack_code FROM transaction_packs tp "
                        + "JOIN packs p ON p.pack_id = tp.pack_id JOIN transactions t ON t.tx_id = tp.tx_id "
                        + "WHERE t.batch_id = ?",
                rs -> byTx.computeIfAbsent(rs.getLong(1), k -> new ArrayList<>()).add(rs.getString(2)), batchId);
        return byTx;
    }
}
