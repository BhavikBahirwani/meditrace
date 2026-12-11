package com.meditrace.service;

import com.meditrace.blockchain.Blockchain;
import com.meditrace.blockchain.ChainValidator;
import com.meditrace.blockchain.Miner;
import com.meditrace.blockchain.ValidationReport;
import com.meditrace.dao.BatchDAO;
import com.meditrace.dao.PackDAO;
import com.meditrace.dao.RecallDAO;
import com.meditrace.dao.TransactionDAO;
import com.meditrace.dao.UserDAO;
import com.meditrace.model.DashboardView;
import com.meditrace.model.Transaction;
import com.meditrace.model.User;
import com.meditrace.model.VerificationResult;
import com.meditrace.model.VerificationStatus;
import com.meditrace.testsupport.H2Database;
import com.meditrace.testsupport.TestData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end on H2: real services, real Miner thread and real ledger persistence. A batch is
 * registered and handed over, the Miner seals every record into blocks, the customer scan says
 * Genuine, and direct SQL edits (a corrupt insider) turn it into Tampered.
 */
class LedgerIntegrationTest {

    private H2Database db;
    private LedgerService ledger;
    private Blockchain chain;
    private Miner miner;
    private User xyz;
    private User abc;

    @BeforeEach
    void setUp() throws Exception {
        db = H2Database.create();
        UserDAO users = new UserDAO(db);
        xyz = TestData.manufacturer();
        abc = TestData.distributor();
        users.save(xyz);
        users.save(abc);
        ledger = new LedgerService(db);
        chain = ledger.loadOrCreateChain(1);
        miner = new Miner(chain, ledger);
        miner.start();
    }

    @AfterEach
    void tearDown() {
        miner.shutdown();
    }

    /** Waits until the Miner has sealed every queued transaction. */
    private void awaitMining() throws Exception {
        for (int i = 0; i < 200 && !ledger.findUnanchoredTransactionIds().isEmpty(); i++) {
            Thread.sleep(25);
        }
        assertTrue(ledger.findUnanchoredTransactionIds().isEmpty(), "miner did not finish");
    }

    private String registerAndShip() throws Exception {
        BatchDAO batchDAO = new BatchDAO(db);
        PackDAO packDAO = new PackDAO(db);
        TransactionDAO txDAO = new TransactionDAO(db);
        new BatchService(miner, batchDAO, packDAO, txDAO, db).registerBatch(xyz, TestData.batch("B5001", 3));
        HandoverService handovers = new HandoverService(miner, packDAO, batchDAO, txDAO, new UserDAO(db),
                new RecallDAO(db), db);
        Transaction tx = handovers.ship(xyz, "B5001", abc.getUserId(), 2, "Invoice 77");
        handovers.receive(abc, tx.getTxId());
        awaitMining();
        return txDAO.findPackCodesByTransaction(tx.getTxId()).get(0);
    }

    @Test
    @DisplayName("genesis is created once and the chain reloads from the database")
    void genesisAndReload() throws Exception {
        assertEquals(1, chain.size());
        Blockchain reloaded = new LedgerService(db).loadOrCreateChain(1);
        assertEquals(chain.getLatestBlock().getHash(), reloaded.getLatestBlock().getHash());
    }

    @Test
    @DisplayName("sealed records verify as Genuine; the validator agrees with the database")
    void genuineThenValidated() throws Exception {
        String code = registerAndShip();
        assertEquals(3, chain.size());                       // genesis + REGISTER + HANDOVER
        assertTrue(ledger.loadAllBlocks().get(2).getDataJson().contains("packsHash"));

        VerificationResult r = verifier().verify(code, "127.0.0.1", "JUnit");
        assertEquals(VerificationStatus.GENUINE, r.getStatus(), r.getDetail());
        assertEquals(2, r.getJourney().size());
        assertTrue(r.getJourney().get(1).isVerified());

        ChainValidator validator = new ChainValidator(chain, ledger, 60);
        assertNull(validator.getLastReport());
        ValidationReport report = validator.validateNow();
        assertTrue(report.isValid(), report.getMessage());
        validator.run();
        assertTrue(validator.getLastReport().isValid());
    }

    @Test
    @DisplayName("editing a sealed handover or batch row in SQL is detected as Tampered")
    void sqlTamperingDetected() throws Exception {
        String code = registerAndShip();

        db.execute("UPDATE transactions SET quantity = 200 WHERE tx_type = 'HANDOVER'");
        VerificationResult r = verifier().verify(code, "127.0.0.1", "JUnit");
        assertEquals(VerificationStatus.TAMPERED, r.getStatus());
        db.execute("UPDATE transactions SET quantity = 2 WHERE tx_type = 'HANDOVER'");
        assertEquals(VerificationStatus.GENUINE, verifier().verify(code, "1", "J").getStatus());

        db.execute("UPDATE batches SET expiry_date = '2035-12-31' WHERE batch_no = 'B5001'");
        r = verifier().verify(code, "127.0.0.1", "JUnit");
        assertEquals(VerificationStatus.TAMPERED, r.getStatus());
        assertTrue(r.getDetail().contains("B5001"), r.getDetail());
    }

    @Test
    @DisplayName("deleting blocks under a running app is reported by the validator")
    void validatorSeesDeletedBlocks() throws Exception {
        registerAndShip();
        db.execute("UPDATE transactions SET block_index = NULL");
        db.execute("DELETE FROM blocks WHERE block_index > 0");
        ValidationReport report = new ChainValidator(chain, ledger, 60).validateNow();
        assertFalse(report.isValid());
        assertTrue(report.getMessage().contains("deleted"), report.getMessage());
    }

    @Test
    @DisplayName("dashboards show role-specific numbers from the database")
    void dashboards() throws Exception {
        registerAndShip();
        ChainValidator validator = new ChainValidator(chain, ledger, 60);
        DashboardService dashboards = new DashboardService(chain, miner, validator, db);

        DashboardView mfr = dashboards.build(xyz);
        assertEquals(6, mfr.getStats().size());
        assertEquals(1L, mfr.getStats().get(0).getValue());   // batches registered
        assertEquals(3, mfr.getChainLength());
        assertEquals(2, mfr.getActivity().size());

        DashboardView dist = dashboards.build(abc);
        assertEquals(4, dist.getStats().size());
        assertEquals(2L, dist.getStats().get(0).getValue());  // packs in stock
        assertEquals(List.of(), dist.getRecentScans());

        User sharma = TestData.pharmacy();
        new UserDAO(db).save(sharma);
        assertEquals(0L, dashboards.build(sharma).getStats().get(0).getValue());
    }

    private VerificationService verifier() {
        return new VerificationService(chain, new PackDAO(db), new BatchDAO(db), new TransactionDAO(db),
                new com.meditrace.dao.BlockDAO(db), new UserDAO(db), new RecallDAO(db),
                new com.meditrace.dao.ScanDAO(db));
    }
}
