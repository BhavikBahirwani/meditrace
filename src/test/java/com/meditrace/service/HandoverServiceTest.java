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
import com.meditrace.model.HandoverPanel;
import com.meditrace.model.Pack;
import com.meditrace.model.PackStatus;
import com.meditrace.model.Recall;
import com.meditrace.model.Role;
import com.meditrace.model.StockLine;
import com.meditrace.model.Transaction;
import com.meditrace.model.TxType;
import com.meditrace.model.User;
import com.meditrace.testsupport.TestData;
import com.meditrace.util.SignatureUtil;
import com.meditrace.util.HashUtil;
import com.meditrace.util.ConnectionProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link HandoverService}: every DAO, the JDBC connection and the Miner are
 * Mockito mocks, so each rule (role, holder, quantity, status, recall, expiry) and the
 * commit / rollback behaviour can be checked in isolation.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class HandoverServiceTest {

    @Mock
    private Miner miner;
    @Mock
    private PackDAO packDAO;
    @Mock
    private BatchDAO batchDAO;
    @Mock
    private TransactionDAO transactionDAO;
    @Mock
    private UserDAO userDAO;
    @Mock
    private RecallDAO recallDAO;
    @Mock
    private ConnectionProvider connections;
    @Mock
    private Connection connection;

    private HandoverService service;
    private final User xyz = TestData.manufacturer();
    private final User abc = TestData.distributor();
    private final User sharma = TestData.pharmacy();
    private Batch batch;

    @BeforeEach
    void setUp() throws Exception {
        service = new HandoverService(miner, packDAO, batchDAO, transactionDAO, userDAO, recallDAO, connections);
        when(connections.getConnection()).thenReturn(connection);
        batch = TestData.batch("B1023", 12);
        batch.setBatchId(10);
        when(batchDAO.findByBatchNo("B1023")).thenReturn(Optional.of(batch));
        when(batchDAO.findById(10L)).thenReturn(Optional.of(batch));
        when(userDAO.findById(2L)).thenReturn(Optional.of(abc));
        when(userDAO.findById(3L)).thenReturn(Optional.of(sharma));
        when(recallDAO.findActiveByBatch(anyLong())).thenReturn(Optional.empty());
    }

    private static List<Pack> packs(int n) {
        List<Pack> list = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            Pack p = new Pack("MT-B1023-00000" + i, 10, 1L);
            p.setPackId(i);
            list.add(p);
        }
        return list;
    }

    @Nested
    @DisplayName("ship")
    class Ship {

        @Test
        @DisplayName("moves packs in one transaction, commits, then queues the HANDOVER for mining")
        void shipsAndCommits() throws Exception {
            when(packDAO.lockInStock(connection, 10, 1, 4)).thenReturn(packs(4));
            when(packDAO.moveToHolder(eq(connection), any(), eq(2L), eq(PackStatus.IN_TRANSIT))).thenReturn(4);
            doAnswer(inv -> {
                inv.<Transaction>getArgument(1).setTxId(77);
                return 77L;
            }).when(transactionDAO).insert(eq(connection), any(Transaction.class));

            Transaction tx = service.ship(xyz, "b1023", 2, 4, "  Invoice XYZ/1  ");

            assertEquals(TxType.HANDOVER, tx.getTxType());
            assertEquals(2L, tx.getToUserId());
            assertEquals("Invoice XYZ/1", tx.getRemarks());
            verify(transactionDAO).insertPackLinks(connection, 77, List.of(1L, 2L, 3L, 4L));
            verify(connection).commit();
            verify(connection, never()).rollback();
            ArgumentCaptor<MiningTask> task = ArgumentCaptor.forClass(MiningTask.class);
            verify(miner).submit(task.capture());
            assertEquals(77, task.getValue().txId());
        }

        @Test
        @DisplayName("the sender signs the record and the exact pack list inside the transaction")
        void signsTheHandover() throws Exception {
            when(packDAO.lockInStock(connection, 10, 1, 2)).thenReturn(packs(2));
            when(packDAO.moveToHolder(eq(connection), any(), eq(2L), eq(PackStatus.IN_TRANSIT))).thenReturn(2);

            Transaction tx = service.ship(xyz, "B1023", 2, 2, null);

            String expected = SignatureUtil.message(tx.computeHash(),
                    HashUtil.fingerprintCodes(List.of("MT-B1023-000002", "MT-B1023-000001")));
            assertTrue(SignatureUtil.verify(TestData.KEYS.getPublic(), expected, tx.getSignature()));
            verify(transactionDAO).saveSignature(connection, tx.getTxId(), tx.getSignature());
        }

        @Test
        @DisplayName("a session without an unlocked signing key cannot ship, and nothing is written")
        void lockedKeyRejected() throws Exception {
            User locked = TestData.manufacturer();
            locked.setSigningKey(null);
            MediTraceException e = assertThrows(MediTraceException.class,
                    () -> service.ship(locked, "B1023", 2, 1, null));
            assertTrue(e.getMessage().contains("sign in again"), e.getMessage());
            verify(connections, never()).getConnection();
        }

        @Test
        @DisplayName("a pharmacy cannot ship stock onward")
        void pharmacyCannotShip() {
            assertThrows(UnauthorizedException.class, () -> service.ship(sharma, "B1023", 2, 1, null));
            verifyNoInteractions(connections);
        }

        @Test
        @DisplayName("a manufacturer cannot ship directly to a pharmacy")
        void wrongReceiverRole() {
            UnauthorizedException e = assertThrows(UnauthorizedException.class,
                    () -> service.ship(xyz, "B1023", 3, 1, null));
            assertTrue(e.getMessage().contains("distributor"));
        }

        @Test
        @DisplayName("quantity must be at least 1")
        void zeroQuantity() {
            assertThrows(MediTraceException.class, () -> service.ship(xyz, "B1023", 2, 0, null));
        }

        @Test
        @DisplayName("unknown batch and unknown receiver are rejected")
        void unknownBatchOrReceiver() throws Exception {
            when(batchDAO.findByBatchNo("B0000")).thenReturn(Optional.empty());
            assertThrows(MediTraceException.class, () -> service.ship(xyz, "B0000", 2, 1, null));
            assertThrows(MediTraceException.class, () -> service.ship(xyz, "B1023", 99, 1, null));
        }

        @Test
        @DisplayName("recalled or expired batches cannot be shipped")
        void recalledOrExpired() throws Exception {
            when(recallDAO.findActiveByBatch(10)).thenReturn(Optional.of(new Recall()));
            assertTrue(assertThrows(MediTraceException.class, () -> service.ship(xyz, "B1023", 2, 1, null))
                    .getMessage().contains("recall"));

            when(recallDAO.findActiveByBatch(10)).thenReturn(Optional.empty());
            batch.setMfgDate(LocalDate.now().minusYears(3));
            batch.setExpiryDate(LocalDate.now().minusDays(1));
            assertTrue(assertThrows(MediTraceException.class, () -> service.ship(xyz, "B1023", 2, 1, null))
                    .getMessage().contains("expired"));
        }

        @Test
        @DisplayName("a sender holding no packs of the batch is not the holder (403) and nothing is written")
        void wrongHolder() throws Exception {
            when(packDAO.lockInStock(connection, 10, 2, 1)).thenReturn(List.of());
            User otherDistributor = TestData.user(Role.DISTRIBUTOR, 2, "abcdist");
            when(userDAO.findById(3L)).thenReturn(Optional.of(sharma));

            assertThrows(UnauthorizedException.class, () -> service.ship(otherDistributor, "B1023", 3, 1, null));
            verify(connection).rollback();
            verify(transactionDAO, never()).insert(any(), any());
            verifyNoInteractions(miner);
        }

        @Test
        @DisplayName("asking for more packs than held rolls back")
        void tooFewPacks() throws Exception {
            when(packDAO.lockInStock(connection, 10, 1, 5)).thenReturn(packs(3));
            MediTraceException e = assertThrows(MediTraceException.class,
                    () -> service.ship(xyz, "B1023", 2, 5, null));
            assertEquals("You hold only 3 packs of batch B1023 in stock.", e.getMessage());
            verify(connection).rollback();
            verify(connection, never()).commit();
        }

        @Test
        @DisplayName("a database failure inside the transaction rolls back and is not mined")
        void rollbackOnFailure() throws Exception {
            when(packDAO.lockInStock(connection, 10, 1, 2)).thenReturn(packs(2));
            when(packDAO.moveToHolder(eq(connection), any(), anyLong(), any())).thenReturn(1);

            assertThrows(DataAccessException.class, () -> service.ship(xyz, "B1023", 2, 2, null));
            verify(connection).rollback();
            verify(connection, never()).commit();
            verify(connection).setAutoCommit(true);
            verifyNoInteractions(miner);
        }
    }

    @Nested
    @DisplayName("receive")
    class Receive {

        private Transaction handover(long toUser, LocalDateTime receivedAt) {
            Transaction tx = new Transaction();
            tx.setTxId(77);
            tx.setTxType(TxType.HANDOVER);
            tx.setFromUserId(1);
            tx.setToUserId(toUser);
            tx.setReceivedAt(receivedAt);
            return tx;
        }

        @Test
        @DisplayName("the receiver confirms: transaction stamped, packs back in stock, committed")
        void receives() throws Exception {
            when(transactionDAO.findById(77L)).thenReturn(Optional.of(handover(2, null)));
            when(transactionDAO.markReceived(eq(connection), eq(77L), eq(2L), any())).thenReturn(true);
            when(packDAO.markReceived(connection, 77, 2)).thenReturn(4);

            assertEquals(4, service.receive(abc, 77));
            verify(connection).commit();
        }

        @Test
        @DisplayName("someone else's consignment is forbidden")
        void notMine() throws Exception {
            when(transactionDAO.findById(77L)).thenReturn(Optional.of(handover(3, null)));
            assertThrows(UnauthorizedException.class, () -> service.receive(abc, 77));
            verifyNoInteractions(connections);
        }

        @Test
        @DisplayName("unknown or already received consignments are rejected")
        void unknownOrDone() throws Exception {
            when(transactionDAO.findById(1L)).thenReturn(Optional.empty());
            assertThrows(MediTraceException.class, () -> service.receive(abc, 1));

            when(transactionDAO.findById(77L)).thenReturn(Optional.of(handover(2, LocalDateTime.now())));
            assertTrue(assertThrows(MediTraceException.class, () -> service.receive(abc, 77))
                    .getMessage().contains("already received"));
        }

        @Test
        @DisplayName("losing a race to a second click rolls back")
        void concurrentReceipt() throws Exception {
            when(transactionDAO.findById(77L)).thenReturn(Optional.of(handover(2, null)));
            when(transactionDAO.markReceived(eq(connection), eq(77L), eq(2L), any())).thenReturn(false);
            assertThrows(MediTraceException.class, () -> service.receive(abc, 77));
            verify(connection).rollback();
            verify(packDAO, never()).markReceived(any(), anyLong(), anyLong());
        }
    }

    @Nested
    @DisplayName("sell")
    class Sell {

        private Pack onShelf(PackStatus status, long holder) throws Exception {
            Pack p = new Pack("MT-B1023-7F3A9C", 10, holder);
            p.setPackId(5);
            p.setStatus(status);
            when(packDAO.findByCode("MT-B1023-7F3A9C")).thenReturn(Optional.of(p));
            return p;
        }

        @Test
        @DisplayName("marks the pack sold in the given city")
        void sells() throws Exception {
            onShelf(PackStatus.IN_CHAIN, 3);
            when(packDAO.markSold(eq(5L), eq(3L), eq("Noida"), any())).thenReturn(true);

            Pack sold = service.sell(sharma, " mt-b1023-7f3a9c ", "Noida");
            assertEquals(PackStatus.SOLD, sold.getStatus());
            assertEquals("Noida", sold.getSoldCity());
        }

        @Test
        @DisplayName("a blank city defaults to the pharmacy's own city")
        void defaultCity() throws Exception {
            onShelf(PackStatus.IN_CHAIN, 3);
            when(packDAO.markSold(eq(5L), eq(3L), anyString(), any())).thenReturn(true);
            assertEquals("Ghaziabad", service.sell(sharma, "MT-B1023-7F3A9C", " ").getSoldCity());
        }

        @Test
        @DisplayName("only pharmacies sell, and only packs they hold")
        void roleAndHolder() throws Exception {
            assertThrows(UnauthorizedException.class, () -> service.sell(abc, "MT-B1023-7F3A9C", null));
            onShelf(PackStatus.IN_CHAIN, 2);
            assertThrows(UnauthorizedException.class, () -> service.sell(sharma, "MT-B1023-7F3A9C", null));
        }

        @Test
        @DisplayName("malformed and unknown codes are rejected")
        void badCodes() throws Exception {
            assertThrows(MediTraceException.class, () -> service.sell(sharma, "hello", null));
            when(packDAO.findByCode(anyString())).thenReturn(Optional.empty());
            assertThrows(MediTraceException.class, () -> service.sell(sharma, "MT-B1023-ABCDEF", null));
        }

        @Test
        @DisplayName("sold and in-transit packs cannot be sold")
        void wrongStatus() throws Exception {
            onShelf(PackStatus.SOLD, 3);
            assertTrue(assertThrows(MediTraceException.class, () -> service.sell(sharma, "MT-B1023-7F3A9C", null))
                    .getMessage().contains("already sold"));
            onShelf(PackStatus.IN_TRANSIT, 3);
            assertTrue(assertThrows(MediTraceException.class, () -> service.sell(sharma, "MT-B1023-7F3A9C", null))
                    .getMessage().contains("in transit"));
        }

        @Test
        @DisplayName("recalled stock cannot be sold, and a lost race is reported")
        void recalledOrRace() throws Exception {
            onShelf(PackStatus.IN_CHAIN, 3);
            when(recallDAO.findActiveByBatch(10)).thenReturn(Optional.of(new Recall()));
            assertThrows(MediTraceException.class, () -> service.sell(sharma, "MT-B1023-7F3A9C", null));

            when(recallDAO.findActiveByBatch(10)).thenReturn(Optional.empty());
            when(packDAO.markSold(anyLong(), anyLong(), any(), any())).thenReturn(false);
            assertThrows(MediTraceException.class, () -> service.sell(sharma, "MT-B1023-7F3A9C", null));
        }
    }

    @Test
    @DisplayName("dashboard panel: recipients and stock for shippers, incoming and shelf for pharmacies")
    void buildPanel() throws Exception {
        StockLine inStock = new StockLine("B1023", "Paracetamol 500 mg", LocalDate.now().plusYears(1),
                BigDecimal.TEN, 4, 0, false);
        StockLine empty = new StockLine("B1024", "Amoxicillin 250 mg", LocalDate.now().plusYears(1),
                BigDecimal.TEN, 0, 8, false);
        StockLine recalled = new StockLine("B0991", "Pantoprazole 40 mg", LocalDate.now().plusYears(1),
                BigDecimal.TEN, 6, 0, true);
        when(batchDAO.findStockByHolder(1, HandoverService.LIST_LIMIT)).thenReturn(List.of(inStock, empty, recalled));
        when(userDAO.findByRole(Role.DISTRIBUTOR)).thenReturn(List.of(abc));

        HandoverPanel manufacturerPanel = service.buildPanel(xyz);
        assertEquals(List.of(abc), manufacturerPanel.getRecipients());
        assertEquals(1, manufacturerPanel.getShippable().size());
        assertSame(inStock, manufacturerPanel.getShippable().get(0));
        assertTrue(manufacturerPanel.getIncoming().isEmpty());
        verify(transactionDAO, never()).findIncoming(anyLong(), anyInt());

        when(packDAO.findCodesByHolderAndStatus(3, PackStatus.IN_CHAIN, HandoverService.SELLABLE_LIMIT))
                .thenReturn(List.of("MT-B1023-7F3A9C"));
        HandoverPanel pharmacyPanel = service.buildPanel(sharma);
        assertTrue(pharmacyPanel.getRecipients().isEmpty());
        assertTrue(pharmacyPanel.getShippable().isEmpty());
        assertEquals(List.of("MT-B1023-7F3A9C"), pharmacyPanel.getSellableCodes());
        verify(transactionDAO).findIncoming(3, HandoverService.LIST_LIMIT);
    }
}
