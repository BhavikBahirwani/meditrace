package com.meditrace.dao;

import com.meditrace.blockchain.Block;
import com.meditrace.exception.DataAccessException;
import com.meditrace.exception.MediTraceException;
import com.meditrace.model.ActivityItem;
import com.meditrace.model.Batch;
import com.meditrace.model.Consignment;
import com.meditrace.model.Pack;
import com.meditrace.model.PackStatus;
import com.meditrace.model.Recall;
import com.meditrace.model.Report;
import com.meditrace.model.Role;
import com.meditrace.model.Scan;
import com.meditrace.model.StockLine;
import com.meditrace.model.Transaction;
import com.meditrace.model.User;
import com.meditrace.model.VerificationStatus;
import com.meditrace.service.BatchService;
import com.meditrace.service.HandoverService;
import com.meditrace.testsupport.H2Database;
import com.meditrace.testsupport.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration tests: the real DAO SQL (and the services' JDBC transactions) run against an
 * in-memory H2 database in MySQL mode, created from a schema adapted from {@code sql/schema.sql}.
 */
class DaoIntegrationTest {

    private H2Database db;
    private UserDAO userDAO;
    private BatchDAO batchDAO;
    private PackDAO packDAO;
    private TransactionDAO transactionDAO;
    private RecallDAO recallDAO;
    private User xyz;
    private User abc;
    private User sharma;

    @BeforeEach
    void setUp() throws Exception {
        db = H2Database.create();
        userDAO = new UserDAO(db);
        batchDAO = new BatchDAO(db);
        packDAO = new PackDAO(db);
        transactionDAO = new TransactionDAO(db);
        recallDAO = new RecallDAO(db);
        xyz = save(TestData.manufacturer());
        abc = save(TestData.distributor());
        sharma = save(TestData.pharmacy());
    }

    private User save(User u) throws DataAccessException {
        u.setUserId(0);
        userDAO.save(u);
        return u;
    }

    private BatchService batchService() {
        return new BatchService(null, batchDAO, packDAO, transactionDAO, db);
    }

    private HandoverService handoverService() {
        return new HandoverService(null, packDAO, batchDAO, transactionDAO, userDAO, recallDAO, db);
    }

    private Batch register(String batchNo, int packs) throws MediTraceException {
        return batchService().registerBatch(xyz, TestData.batch(batchNo, packs));
    }

    // ------------------------------------------------------------------ users

    @Test
    @DisplayName("UserDAO saves users and rebuilds the right subclass by role")
    void userRoundTrip() throws Exception {
        assertTrue(xyz.getUserId() > 0);
        User found = userDAO.findByUsername("abcdist").orElseThrow();
        assertEquals(Role.DISTRIBUTOR, found.getRole());
        assertEquals("ABC Distributors, Delhi", found.getDisplayName());
        assertTrue(userDAO.existsByUsername("sharmamed"));
        assertTrue(userDAO.existsByEmail("xyzpharma@example.in"));
        assertFalse(userDAO.existsByUsername("nobody"));
        assertEquals(List.of(abc), userDAO.findByRole(Role.DISTRIBUTOR));
        assertEquals(1L, userDAO.countByRole().get(Role.PHARMACY));
        assertEquals(3, userDAO.count());

        found.setCity("Gurugram");
        assertTrue(userDAO.update(found));
        assertEquals("Gurugram", userDAO.findById(found.getUserId()).orElseThrow().getCity());
    }

    // ------------------------------------------------------------------ batches

    @Test
    @DisplayName("Batch registration writes the batch, every pack and one REGISTER record in one transaction")
    void registerBatchOnH2() throws Exception {
        Batch saved = register("B2001", 5);

        Batch loaded = batchDAO.findByBatchNo("B2001").orElseThrow();
        assertEquals(saved.getBatchId(), loaded.getBatchId());
        assertEquals(5, packDAO.findCodesByBatch(loaded.getBatchId()).size());
        assertEquals(5, packDAO.countInStock(loaded.getBatchId(), xyz.getUserId()));
        List<Transaction> history = transactionDAO.findByBatch(loaded.getBatchId());
        assertEquals(1, history.size());
        assertFalse(history.get(0).isAnchored());
        assertEquals(List.of(history.get(0).getTxId()), transactionDAO.findUnanchoredIds());
        assertTrue(batchDAO.existsByBatchNo("B2001"));
        assertEquals(1, batchDAO.countByManufacturer(xyz.getUserId()));
        assertEquals(5, packDAO.countByManufacturer(xyz.getUserId()));
    }

    @Test
    @DisplayName("A failure half-way through registration rolls everything back")
    void registerBatchRollsBack() {
        PackDAO failingPacks = new PackDAO(db) {
            @Override
            public void insertAll(Connection con, List<Pack> packs) throws DataAccessException {
                throw new DataAccessException("disk full");
            }
        };
        BatchService service = new BatchService(null, batchDAO, failingPacks, transactionDAO, db);

        assertThrows(DataAccessException.class, () -> service.registerBatch(xyz, TestData.batch("B2002", 3)));
        assertEquals(0, db.queryLong("SELECT COUNT(*) FROM batches"));
        assertEquals(0, db.queryLong("SELECT COUNT(*) FROM transactions"));
    }

    @Test
    @DisplayName("Stock summaries count in-chain and sold packs per batch")
    void stockSummary() throws Exception {
        Batch b = register("B2003", 4);
        Pack first = packDAO.findByBatch(b.getBatchId()).get(0);
        assertTrue(packDAO.markSold(first.getPackId(), xyz.getUserId(), "Baddi", java.time.LocalDateTime.now()));

        List<StockLine> stock = batchDAO.findStockByHolder(xyz.getUserId(), 10);
        assertEquals(1, stock.size());
        assertEquals(3, stock.get(0).getInChain());
        assertEquals(1, stock.get(0).getSold());
        assertFalse(stock.get(0).isRecalled());
        assertEquals(1, batchDAO.findSummaryByManufacturer(xyz.getUserId(), 10).size());
    }

    // ------------------------------------------------------------------ handovers

    @Test
    @DisplayName("Full chain on H2: ship, receive, ship, receive, sell")
    void fullHandoverChain() throws Exception {
        Batch b = register("B2004", 6);
        HandoverService service = handoverService();

        Transaction toDistributor = service.ship(xyz, "B2004", abc.getUserId(), 4, "Invoice 1");
        assertEquals(4, db.queryLong("SELECT COUNT(*) FROM packs WHERE status = 'IN_TRANSIT' AND current_holder_id = "
                + abc.getUserId()));
        assertEquals(4, db.queryLong("SELECT COUNT(*) FROM transaction_packs WHERE tx_id = " + toDistributor.getTxId()));
        List<Consignment> incoming = transactionDAO.findIncoming(abc.getUserId(), 10);
        assertEquals(1, incoming.size());
        assertEquals("XYZ Pharma Pvt. Ltd., Baddi", incoming.get(0).getFromName());
        List<ActivityItem> activity = transactionDAO.findRecentActivity(abc.getUserId(), 10);
        assertTrue(activity.get(0).getHeadline().startsWith("Incoming from"));

        assertEquals(4, service.receive(abc, toDistributor.getTxId()));
        assertTrue(transactionDAO.findIncoming(abc.getUserId(), 10).isEmpty());
        assertTrue(transactionDAO.findRecentActivity(abc.getUserId(), 10).get(0).getHeadline()
                .startsWith("Received from"));
        assertEquals(4, packDAO.countInStock(b.getBatchId(), abc.getUserId()));

        Transaction toPharmacy = service.ship(abc, "B2004", sharma.getUserId(), 2, null);
        service.receive(sharma, toPharmacy.getTxId());
        List<String> onShelf = packDAO.findCodesByHolderAndStatus(sharma.getUserId(), PackStatus.IN_CHAIN, 10);
        assertEquals(2, onShelf.size());

        Pack sold = service.sell(sharma, onShelf.get(0), "Noida");
        assertEquals(PackStatus.SOLD, packDAO.findByCode(sold.getPackCode()).orElseThrow().getStatus());
        assertEquals("Noida", packDAO.findByCode(sold.getPackCode()).orElseThrow().getSoldCity());

        Map<Long, List<String>> byTx = transactionDAO.findPackCodesByBatch(b.getBatchId());
        assertEquals(4, byTx.get(toDistributor.getTxId()).size());
        assertTrue(byTx.get(toDistributor.getTxId()).containsAll(byTx.get(toPharmacy.getTxId())));
        assertEquals(2, transactionDAO.findPackCodesByTransaction(toPharmacy.getTxId()).size());
        assertEquals(1, transactionDAO.countHandoversTo(abc.getUserId()));
        assertEquals(1, transactionDAO.countHandoversFrom(abc.getUserId()));
    }

    @Test
    @DisplayName("Shipping more packs than held changes nothing (rollback)")
    void shipTooManyRollsBack() throws Exception {
        register("B2005", 3);
        MediTraceException e = assertThrows(MediTraceException.class,
                () -> handoverService().ship(xyz, "B2005", abc.getUserId(), 5, null));
        assertTrue(e.getMessage().contains("only 3 packs"));
        assertEquals(0, db.queryLong("SELECT COUNT(*) FROM transactions WHERE tx_type = 'HANDOVER'"));
        assertEquals(0, db.queryLong("SELECT COUNT(*) FROM packs WHERE status <> 'IN_CHAIN'"));
    }

    @Test
    @DisplayName("Receipt and sale guards only match the right holder and status")
    void guardedUpdates() throws Exception {
        Batch b = register("B2006", 2);
        Transaction tx = handoverService().ship(xyz, "B2006", abc.getUserId(), 2, null);
        try (Connection con = db.getConnection()) {
            assertFalse(transactionDAO.markReceived(con, tx.getTxId(), sharma.getUserId(),
                    java.time.LocalDateTime.now()));
            assertEquals(0, packDAO.markReceived(con, tx.getTxId(), sharma.getUserId()));
        }
        Pack p = packDAO.findByBatch(b.getBatchId()).get(0);
        assertFalse(packDAO.markSold(p.getPackId(), abc.getUserId(), "Delhi", java.time.LocalDateTime.now()),
                "a pack still in transit cannot be sold");
    }

    // ------------------------------------------------------------------ ledger

    @Test
    @DisplayName("BlockDAO stores blocks exactly and the table is append-only")
    void blocksAreAppendOnly() throws Exception {
        BlockDAO blockDAO = new BlockDAO(db);
        Block genesis = new Block(0, "0".repeat(64), 1_700_000_000_000L, "{\"type\":\"GENESIS\"}");
        genesis.mine(1);
        blockDAO.save(genesis);

        Block loaded = blockDAO.findById(0).orElseThrow();
        assertEquals(genesis.getHash(), loaded.getHash());
        assertTrue(loaded.verify());
        assertEquals(1, blockDAO.findAll().size());
        assertEquals(1, blockDAO.count());
        assertThrows(UnsupportedOperationException.class, () -> blockDAO.update(genesis));
        assertThrows(UnsupportedOperationException.class, () -> blockDAO.delete(0));

        Batch b = register("B2007", 1);
        long txId = transactionDAO.findByBatch(b.getBatchId()).get(0).getTxId();
        try (Connection con = db.getConnection()) {
            assertTrue(transactionDAO.linkToBlock(con, txId, 0));
            assertFalse(transactionDAO.linkToBlock(con, txId, 0), "a transaction is sealed only once");
        }
        assertTrue(transactionDAO.findUnanchoredIds().isEmpty());
    }

    // ------------------------------------------------------------------ scans, reports, recalls

    @Test
    @DisplayName("Scans, reports and recalls are counted per manufacturer and holder")
    void scansReportsRecalls() throws Exception {
        Batch b = register("B2008", 2);
        Pack pack = packDAO.findByBatch(b.getBatchId()).get(0);
        ScanDAO scanDAO = new ScanDAO(db);
        long scanId = scanDAO.save(new Scan(pack.getPackCode(), pack.getPackId(), VerificationStatus.POSSIBLE_FAKE,
                "127.0.0.1", "JUnit"));
        scanDAO.save(new Scan("MT-B9999-000000", null, VerificationStatus.NOT_FOUND, "127.0.0.1", "JUnit"));
        assertEquals(1, scanDAO.countByPackCode(pack.getPackCode()));
        assertEquals(1, scanDAO.countSuspiciousForManufacturer(xyz.getUserId()));
        assertEquals(1, scanDAO.countForManufacturer(xyz.getUserId()));
        assertEquals(1, scanDAO.findRecentForManufacturer(xyz.getUserId(), 5).size());
        assertEquals(1, scanDAO.countForHolder(xyz.getUserId()));
        assertEquals(2, scanDAO.count());

        ReportDAO reportDAO = new ReportDAO(db);
        Report report = new Report();
        report.setPackCode(pack.getPackCode());
        report.setScanId(scanId);
        report.setCity("Lucknow");
        report.setDescription("Foil print looks blurred");
        report.setStatus(Report.Status.OPEN);
        reportDAO.save(report);
        assertEquals(1, reportDAO.countOpenForManufacturer(xyz.getUserId()));
        report.setStatus(Report.Status.CLOSED);
        assertTrue(reportDAO.update(report));
        assertEquals(0, reportDAO.countOpenForManufacturer(xyz.getUserId()));
        assertEquals(1, reportDAO.findByPackCode(pack.getPackCode()).size());

        Recall recall = new Recall();
        recall.setBatchId(b.getBatchId());
        recall.setIssuedBy(xyz.getUserId());
        recall.setReason("NSQ alert");
        recall.setSeverity(Recall.Severity.CLASS_II);
        recall.setRecallDate(LocalDate.now());
        recall.setActive(true);
        recallDAO.save(recall);
        assertTrue(recallDAO.findActiveByBatch(b.getBatchId()).isPresent());
        assertEquals(1, recallDAO.countActiveForManufacturer(xyz.getUserId()));
        assertEquals(1, recallDAO.countActiveForHolder(xyz.getUserId()));
        assertTrue(batchDAO.findStockByHolder(xyz.getUserId(), 5).get(0).isRecalled());

        MediTraceException blocked = assertThrows(MediTraceException.class,
                () -> handoverService().ship(xyz, "B2008", abc.getUserId(), 1, null));
        assertTrue(blocked.getMessage().contains("recall"));
        assertInstanceOf(MediTraceException.class, blocked);
    }
}
