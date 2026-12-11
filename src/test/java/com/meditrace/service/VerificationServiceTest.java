package com.meditrace.service;

import com.meditrace.blockchain.Block;
import com.meditrace.blockchain.Blockchain;
import com.meditrace.dao.BatchDAO;
import com.meditrace.dao.BlockDAO;
import com.meditrace.dao.PackDAO;
import com.meditrace.dao.RecallDAO;
import com.meditrace.dao.ScanDAO;
import com.meditrace.dao.TransactionDAO;
import com.meditrace.dao.UserDAO;
import com.meditrace.exception.DataAccessException;
import com.meditrace.model.Batch;
import com.meditrace.model.JourneyStep;
import com.meditrace.model.Pack;
import com.meditrace.model.PackStatus;
import com.meditrace.model.Scan;
import com.meditrace.model.Transaction;
import com.meditrace.model.TxType;
import com.meditrace.model.VerificationResult;
import com.meditrace.model.VerificationStatus;
import com.meditrace.testsupport.TestData;
import com.meditrace.util.HashUtil;
import com.meditrace.util.JsonUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link VerificationService}: a real (small) blockchain seals a REGISTER and
 * a HANDOVER record, the DAOs are mocks returning the "database rows", and each test changes
 * one row to check the four outcomes - Genuine, Tampered, Possible fake and Not found.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class VerificationServiceTest {

    private static final String CODE = "MT-B1023-7F3A9C";
    private static final String OTHER = "MT-B1023-2D81E4";

    @Mock
    private PackDAO packDAO;
    @Mock
    private BatchDAO batchDAO;
    @Mock
    private TransactionDAO transactionDAO;
    @Mock
    private BlockDAO blockDAO;
    @Mock
    private UserDAO userDAO;
    @Mock
    private RecallDAO recallDAO;
    @Mock
    private ScanDAO scanDAO;

    private Blockchain chain;
    private VerificationService service;
    private Batch batch;
    private Pack pack;
    private Transaction register;
    private Transaction handover;
    private Map<Long, List<String>> packsByTx;

    @BeforeEach
    void setUp() throws Exception {
        chain = new Blockchain(1);
        service = new VerificationService(chain, packDAO, batchDAO, transactionDAO, blockDAO, userDAO, recallDAO,
                scanDAO);

        batch = TestData.batch("B1023", 2);
        batch.setBatchId(10);
        batch.setManufacturerId(1);
        batch.setPackCodes(List.of(CODE, OTHER));
        pack = pack(CODE, 1, 2L);

        register = tx(100, TxType.REGISTER, 1, null, 2);
        handover = tx(101, TxType.HANDOVER, 1, 2L, 1);
        handover.setReceivedAt(LocalDateTime.of(2026, 7, 20, 9, 30));
        packsByTx = new HashMap<>(Map.of(101L, List.of(CODE)));

        // Seal both records exactly as LedgerService would.
        seal(register, JsonUtil.object().put("type", "REGISTER").put("txHash", register.computeHash())
                .put("batchHash", batch.computeHash()).toJson());
        seal(handover, JsonUtil.object().put("type", "HANDOVER").put("txHash", handover.computeHash())
                .put("packsHash", HashUtil.fingerprintCodes(List.of(CODE))).toJson());

        when(packDAO.findByCode(CODE)).thenReturn(Optional.of(pack));
        when(packDAO.findCodesByBatch(10)).thenReturn(List.of(CODE, OTHER));
        when(batchDAO.findById(10L)).thenReturn(Optional.of(batch));
        when(transactionDAO.findByBatch(10)).thenReturn(List.of(register, handover));
        when(transactionDAO.findPackCodesByBatch(10)).thenReturn(packsByTx);
        when(userDAO.findById(1L)).thenReturn(Optional.of(TestData.manufacturer()));
        when(userDAO.findById(2L)).thenReturn(Optional.of(TestData.distributor()));
        when(recallDAO.findActiveByBatch(10)).thenReturn(Optional.empty());
        when(scanDAO.countByPackCode(anyString())).thenReturn(0L);
    }

    private static Pack pack(String code, long id, Long holder) {
        Pack p = new Pack(code, 10, holder);
        p.setPackId(id);
        return p;
    }

    private static Transaction tx(long id, TxType type, long from, Long to, int quantity) {
        Transaction t = new Transaction();
        t.setTxId(id);
        t.setBatchId(10);
        t.setTxType(type);
        t.setFromUserId(from);
        t.setToUserId(to);
        t.setQuantity(quantity);
        t.setTxTime(LocalDateTime.of(2026, 7, 2, 9, 0).plusDays(id - 100));
        return t;
    }

    private void seal(Transaction t, String json) throws Exception {
        Block block = chain.prepareNextBlock(json);
        chain.addBlock(block);
        t.setBlockIndex(block.getIndex());
        when(blockDAO.findById(block.getIndex())).thenReturn(Optional.of(block));
    }

    private VerificationResult check(String code) throws DataAccessException {
        return service.verify(code, "127.0.0.1", "JUnit");
    }

    @Test
    @DisplayName("Genuine: every sealed record matches; the journey shows this pack's route")
    void genuine() throws Exception {
        VerificationResult r = check(" mt-b1023-7f3a9c ");

        assertEquals(VerificationStatus.GENUINE, r.getStatus());
        List<JourneyStep> steps = r.getJourney();
        assertEquals(2, steps.size());
        assertEquals("Manufactured & sealed", steps.get(0).getLabel());
        assertEquals("Received by distributor", steps.get(1).getLabel());
        assertTrue(steps.get(1).isVerified());
        assertEquals("ABC Distributors, Delhi", r.getCurrentHolder().getDisplayName());
        ArgumentCaptor<Scan> scan = ArgumentCaptor.forClass(Scan.class);
        verify(scanDAO).save(scan.capture());
        assertEquals(VerificationStatus.GENUINE, scan.getValue().getResult());
    }

    @Test
    @DisplayName("a pack that was not in a handover does not show that handover")
    void journeyIsPerPack() throws Exception {
        when(packDAO.findByCode(OTHER)).thenReturn(Optional.of(pack(OTHER, 2, 1L)));
        VerificationResult r = check(OTHER);
        assertEquals(VerificationStatus.GENUINE, r.getStatus());
        assertEquals(1, r.getJourney().size());
    }

    @Test
    @DisplayName("Tampered: batch details changed after sealing")
    void tamperedBatch() throws Exception {
        batch.setMrp(new BigDecimal("99.00"));
        VerificationResult r = check(CODE);
        assertEquals(VerificationStatus.TAMPERED, r.getStatus());
        assertTrue(r.getDetail().contains("no longer match block #1"), r.getDetail());
        assertFalse(r.getJourney().get(0).isVerified());
    }

    @Test
    @DisplayName("Tampered: a handover row changed after sealing")
    void tamperedTransaction() throws Exception {
        handover.setQuantity(500);
        VerificationResult r = check(CODE);
        assertEquals(VerificationStatus.TAMPERED, r.getStatus());
        assertTrue(r.getDetail().contains("handover record"), r.getDetail());
    }

    @Test
    @DisplayName("Tampered: a pack was added to a sealed handover's pack list")
    void tamperedPackList() throws Exception {
        packsByTx.put(101L, List.of(CODE, OTHER));
        VerificationResult r = check(CODE);
        assertEquals(VerificationStatus.TAMPERED, r.getStatus());
        assertTrue(r.getDetail().contains("list of packs"), r.getDetail());
    }

    @Test
    @DisplayName("Tampered: a block row was deleted or replaced by a re-mined forgery")
    void tamperedBlock() throws Exception {
        when(blockDAO.findById(2)).thenReturn(Optional.empty());
        assertTrue(check(CODE).getDetail().contains("missing"));

        Block forged = new Block(2, chain.getBlock(1).orElseThrow().getHash(), 1L, "{\"txHash\":\"x\"}");
        forged.mine(1);
        when(blockDAO.findById(2)).thenReturn(Optional.of(forged));
        VerificationResult r = check(CODE);
        assertEquals(VerificationStatus.TAMPERED, r.getStatus());
        assertTrue(r.getDetail().contains("altered"), r.getDetail());
    }

    @Test
    @DisplayName("Tampered: a batch with no registration record")
    void missingRegister() throws Exception {
        when(transactionDAO.findByBatch(10)).thenReturn(List.of(handover));
        assertEquals(VerificationStatus.TAMPERED, check(CODE).getStatus());
    }

    @Test
    @DisplayName("Possible fake: the code was already sold")
    void possibleFake() throws Exception {
        pack.setStatus(PackStatus.SOLD);
        pack.setSoldCity("Ghaziabad");
        pack.setSoldAt(LocalDateTime.of(2026, 10, 2, 18, 40));
        VerificationResult r = check(CODE);
        assertEquals(VerificationStatus.POSSIBLE_FAKE, r.getStatus());
        assertTrue(r.getDetail().contains("Ghaziabad"));
        assertEquals("Sold to a customer", r.getJourney().get(r.getJourney().size() - 1).getLabel());
    }

    @Test
    @DisplayName("Not found: unknown and malformed codes, both still logged")
    void notFound() throws Exception {
        when(packDAO.findByCode("MT-B9999-000000")).thenReturn(Optional.empty());
        VerificationResult unknown = check("MT-B9999-000000");
        assertEquals(VerificationStatus.NOT_FOUND, unknown.getStatus());
        assertNull(unknown.getPack());

        VerificationResult malformed = check("hello world");
        assertEquals(VerificationStatus.NOT_FOUND, malformed.getStatus());
        verify(packDAO, never()).findByCode("HELLOWORLD");
        verify(scanDAO, org.mockito.Mockito.times(2)).save(any(Scan.class));
    }

    @Test
    @DisplayName("unsealed and not-yet-received handovers are shown as such, not as tampering")
    void pendingStates() throws Exception {
        Transaction pending = tx(102, TxType.HANDOVER, 2, 3L, 1);
        when(userDAO.findById(3L)).thenReturn(Optional.of(TestData.pharmacy()));
        when(transactionDAO.findByBatch(10)).thenReturn(List.of(register, handover, pending));
        VerificationResult r = check(CODE);
        assertEquals(VerificationStatus.GENUINE, r.getStatus());
        JourneyStep last = r.getJourney().get(2);
        assertEquals("In transit to pharmacy", last.getLabel());
        assertNull(last.getBlockIndex());
        assertFalse(last.isVerified());
    }

    @Test
    @DisplayName("a failure while logging the scan never breaks verification")
    void scanLogFailureIgnored() throws Exception {
        when(scanDAO.save(any(Scan.class))).thenThrow(new DataAccessException("scans table locked"));
        assertEquals(VerificationStatus.GENUINE, check(CODE).getStatus());
    }
}
