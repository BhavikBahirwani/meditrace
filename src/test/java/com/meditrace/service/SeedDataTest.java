package com.meditrace.service;

import com.meditrace.blockchain.Blockchain;
import com.meditrace.blockchain.Miner;
import com.meditrace.blockchain.MiningTask;
import com.meditrace.dao.BatchDAO;
import com.meditrace.dao.BlockDAO;
import com.meditrace.dao.PackDAO;
import com.meditrace.dao.RecallDAO;
import com.meditrace.dao.ReportDAO;
import com.meditrace.dao.ScanDAO;
import com.meditrace.dao.TransactionDAO;
import com.meditrace.dao.UserDAO;
import com.meditrace.model.JourneyStep;
import com.meditrace.model.User;
import com.meditrace.model.VerificationResult;
import com.meditrace.model.VerificationStatus;
import com.meditrace.testsupport.H2Database;
import com.meditrace.testsupport.SeedLoader;
import com.meditrace.util.SignatureUtil;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the demo data itself: {@code sql/seed.sql} is loaded into H2, the Miner seals every seeded
 * record, and each demo code from the README must give its documented result, with every step
 * signed by the participant who performed it. Catches a seed edit that would break the live demo.
 */
class SeedDataTest {

    private static final String XYZ = "XYZ Pharma Pvt. Ltd.";
    private static final String ABC = "ABC Distributors";

    private static H2Database db;
    private static LedgerService ledger;
    private static Blockchain chain;
    private static Miner miner;

    @BeforeAll
    static void loadAndMine() throws Exception {
        db = H2Database.create();
        SeedLoader.run(db, SeedLoader.SEED);
        ledger = new LedgerService(db);
        chain = ledger.loadOrCreateChain(1);
        miner = new Miner(chain, ledger);
        miner.start();
        for (long id : ledger.findUnanchoredTransactionIds()) {     // what AppContextListener does
            miner.submit(MiningTask.of(id));
        }
        for (int i = 0; i < 400 && !ledger.findUnanchoredTransactionIds().isEmpty(); i++) {
            Thread.sleep(25);
        }
        assertTrue(ledger.findUnanchoredTransactionIds().isEmpty(), "miner did not seal the seed");
    }

    @AfterAll
    static void stop() {
        miner.shutdown();
    }

    private static VerificationResult verify(String code) throws Exception {
        return new VerificationService(chain, new PackDAO(db), new BatchDAO(db), new TransactionDAO(db),
                new BlockDAO(db), new UserDAO(db), new RecallDAO(db), new ScanDAO(db)).verify(code, "127.0.0.1", "JUnit");
    }

    @Test
    @DisplayName("MT-B1023-7F3A9C: Genuine, factory -> distributor -> pharmacy, every step signed")
    void genuineDemoCode() throws Exception {
        VerificationResult r = verify("MT-B1023-7F3A9C");
        assertEquals(VerificationStatus.GENUINE, r.getStatus(), r.getDetail());
        List<JourneyStep> steps = r.getJourney();
        assertEquals(3, steps.size());
        assertEquals("Received by pharmacy", steps.get(2).getLabel());
        assertEquals(XYZ, steps.get(0).getSignedBy());
        assertEquals(XYZ, steps.get(1).getSignedBy());
        assertEquals(ABC, steps.get(2).getSignedBy());                // the distributor shipped it on
        assertTrue(steps.stream().allMatch(JourneyStep::isVerified));
    }

    @Test
    @DisplayName("the other README demo codes: Possible fake, recall, Not found")
    void otherDemoCodes() throws Exception {
        assertEquals(VerificationStatus.POSSIBLE_FAKE, verify("MT-B1023-2D81E4").getStatus());
        VerificationResult recalled = verify("MT-B0991-A96F09");
        assertEquals(VerificationStatus.GENUINE, recalled.getStatus(), recalled.getDetail());
        assertNotNull(recalled.getRecall());
        assertEquals(VerificationStatus.NOT_FOUND, verify("MT-B9999-000000").getStatus());
        assertEquals(VerificationStatus.GENUINE, verify("MT-B1024-CEC213").getStatus());
    }

    @Test
    @DisplayName("the split B1025 consignment gives each pack its own journey")
    void packLevelJourneys() throws Exception {
        List<JourneyStep> inTransit = verify("MT-B1025-075FBB").getJourney();
        assertEquals(3, inTransit.size());
        assertEquals("In transit to pharmacy", inTransit.get(2).getLabel());
        assertEquals(2, verify("MT-B1025-1AF9F9").getJourney().size());   // stopped at the distributor
        assertEquals(1, verify("MT-B1025-C4D7EE").getJourney().size());   // still at the factory
    }

    @Test
    @DisplayName("demo logins unlock the seeded signing keys with the demo password")
    void seededKeysUnlock() throws Exception {
        for (String name : List.of("xyzpharma", "abcdist", "sharmamed")) {
            User u = new AuthService(new UserDAO(db)).login(name, "demo1234");
            assertNotNull(u.getSigningKey(), name);
            String sig = SignatureUtil.sign(u.getSigningKey(), "check");
            assertTrue(SignatureUtil.verify(SignatureUtil.decodePublicKey(u.getPublicKey()), "check", sig), name);
        }
    }

    @Test
    @DisplayName("the manufacturer sees both seeded customer reports; then demo_tamper.sql turns B1024 Tampered")
    void reportsThenTamperDemo() throws Exception {
        assertEquals(2, new ReportDAO(db).findOpenForManufacturer(1, 10).size());
        SeedLoader.run(db, Path.of("sql", "demo_tamper.sql"));
        try {
            VerificationResult r = verify("MT-B1024-CEC213");
            assertEquals(VerificationStatus.TAMPERED, r.getStatus());
            assertTrue(r.getDetail().contains("B1024"), r.getDetail());
        } finally {
            db.execute("UPDATE batches SET expiry_date = '2028-07-31' WHERE batch_no = 'B1024'");
        }
    }
}
