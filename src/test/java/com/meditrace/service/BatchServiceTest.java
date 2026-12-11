package com.meditrace.service;

import com.meditrace.blockchain.Miner;
import com.meditrace.blockchain.MiningTask;
import com.meditrace.dao.BatchDAO;
import com.meditrace.dao.PackDAO;
import com.meditrace.dao.TransactionDAO;
import com.meditrace.exception.DataAccessException;
import com.meditrace.exception.MediTraceException;
import com.meditrace.exception.UnauthorizedException;
import com.meditrace.model.Batch;
import com.meditrace.model.Pack;
import com.meditrace.model.Transaction;
import com.meditrace.model.TxType;
import com.meditrace.model.User;
import com.meditrace.testsupport.TestData;
import com.meditrace.util.ConnectionProvider;
import com.meditrace.util.SignatureUtil;
import com.meditrace.util.ValidationUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link BatchService}: validation rules, the role check and the
 * commit / rollback of the registration transaction, with every collaborator mocked.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BatchServiceTest {

    @Mock
    private Miner miner;
    @Mock
    private BatchDAO batchDAO;
    @Mock
    private PackDAO packDAO;
    @Mock
    private TransactionDAO transactionDAO;
    @Mock
    private ConnectionProvider connections;
    @Mock
    private Connection connection;

    private BatchService service;

    @BeforeEach
    void setUp() throws Exception {
        service = new BatchService(miner, batchDAO, packDAO, transactionDAO, connections);
        when(connections.getConnection()).thenReturn(connection);
        when(batchDAO.insert(eq(connection), any(Batch.class))).thenReturn(41L);
        doAnswer(inv -> {
            inv.<Transaction>getArgument(1).setTxId(500);
            return 500L;
        }).when(transactionDAO).insert(eq(connection), any(Transaction.class));
    }

    @Test
    @DisplayName("registers batch + packs + REGISTER record, commits and queues mining")
    @SuppressWarnings("unchecked")
    void registersBatch() throws Exception {
        Batch saved = service.registerBatch(TestData.manufacturer(), TestData.batch("B3001", 5));

        assertEquals(5, saved.getPackCodes().size());
        assertTrue(saved.getPackCodes().stream().allMatch(ValidationUtil::isValidPackCode));
        ArgumentCaptor<List<Pack>> packs = ArgumentCaptor.forClass(List.class);
        verify(packDAO).insertAll(eq(connection), packs.capture());
        assertTrue(packs.getValue().stream().allMatch(p -> p.getBatchId() == 41L));
        ArgumentCaptor<Transaction> tx = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionDAO).insert(eq(connection), tx.capture());
        assertEquals(TxType.REGISTER, tx.getValue().getTxType());
        assertEquals(5, tx.getValue().getQuantity());
        verify(connection).commit();
        ArgumentCaptor<MiningTask> task = ArgumentCaptor.forClass(MiningTask.class);
        verify(miner).submit(task.capture());
        assertEquals(500, task.getValue().txId());
    }

    @Test
    @DisplayName("the manufacturer signs the REGISTER record together with the batch fingerprint")
    void signsRegistration() throws Exception {
        Batch saved = service.registerBatch(TestData.manufacturer(), TestData.batch("B3005", 3));
        ArgumentCaptor<Transaction> tx = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionDAO).insert(eq(connection), tx.capture());
        String signature = tx.getValue().getSignature();
        verify(transactionDAO).saveSignature(connection, tx.getValue().getTxId(), signature);
        assertTrue(SignatureUtil.verify(TestData.KEYS.getPublic(),
                SignatureUtil.message(tx.getValue().computeHash(), saved.computeHash()), signature));
    }

    @Test
    @DisplayName("without an unlocked signing key nothing is registered")
    void lockedKey() throws Exception {
        User locked = TestData.manufacturer();
        locked.setSigningKey(null);
        assertThrows(MediTraceException.class, () -> service.registerBatch(locked, TestData.batch("B3006", 1)));
        verify(connections, never()).getConnection();
    }

    @Test
    @DisplayName("only manufacturers may register batches")
    void wrongRole() {
        assertThrows(UnauthorizedException.class,
                () -> service.registerBatch(TestData.pharmacy(), TestData.batch("B3002", 1)));
        verifyNoInteractions(connections, miner);
    }

    @Test
    @DisplayName("an existing batch number is rejected")
    void duplicateBatchNo() throws Exception {
        when(batchDAO.existsByBatchNo("B3003")).thenReturn(true);
        assertThrows(MediTraceException.class,
                () -> service.registerBatch(TestData.manufacturer(), TestData.batch("B3003", 1)));
        verifyNoInteractions(connections);
    }

    @ParameterizedTest(name = "invalid: {0}")
    @ValueSource(strings = {"batchNo", "medicine", "dates", "future", "mrp", "mrpScale", "count"})
    @DisplayName("each validation rule rejects bad input before touching the database")
    void validationRules(String broken) {
        Batch b = TestData.batch("B3004", 3);
        switch (broken) {
            case "batchNo" -> b.setBatchNo("b-1");
            case "medicine" -> b.setMedicineName(" ");
            case "dates" -> b.setExpiryDate(b.getMfgDate().minusDays(1));
            case "future" -> {
                b.setMfgDate(LocalDate.now().plusDays(10));
                b.setExpiryDate(LocalDate.now().plusYears(2));
            }
            case "mrp" -> b.setMrp(BigDecimal.ZERO);
            case "mrpScale" -> b.setMrp(new BigDecimal("1.005"));
            case "count" -> b.setPackCount(501);
            default -> throw new IllegalArgumentException(broken);
        }
        assertThrows(MediTraceException.class, () -> service.registerBatch(TestData.manufacturer(), b));
        verifyNoInteractions(connections);
    }

    @Test
    @DisplayName("a failure while inserting packs rolls back and nothing is mined")
    void rollbackOnFailure() throws Exception {
        doThrow(new DataAccessException("duplicate pack code")).when(packDAO).insertAll(eq(connection), anyList());

        assertThrows(DataAccessException.class,
                () -> service.registerBatch(TestData.manufacturer(), TestData.batch("B3005", 2)));
        verify(connection).rollback();
        verify(connection, never()).commit();
        verify(connection).setAutoCommit(true);
        verifyNoInteractions(miner);
    }

    @Test
    @DisplayName("a batch is shown only to the manufacturer that owns it")
    void findOwnBatch() throws Exception {
        Batch b = TestData.batch("B3006", 2);
        b.setBatchId(9);
        b.setManufacturerId(1);
        when(batchDAO.findByBatchNo("B3006")).thenReturn(Optional.of(b));
        when(packDAO.findCodesByBatch(9)).thenReturn(List.of("MT-B3006-AAAAAA", "MT-B3006-BBBBBB"));

        assertEquals(2, service.findOwnBatch(TestData.manufacturer(), "B3006").orElseThrow().getPackCodes().size());
        com.meditrace.model.User rival = TestData.user(com.meditrace.model.Role.MANUFACTURER, 8, "rival");
        assertTrue(service.findOwnBatch(rival, "B3006").isEmpty());
        assertTrue(service.findOwnBatch(TestData.manufacturer(), "B0000").isEmpty());
    }
}
