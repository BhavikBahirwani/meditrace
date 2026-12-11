package com.meditrace.dao;

import com.meditrace.exception.DataAccessException;
import com.meditrace.model.Pack;
import com.meditrace.model.PackStatus;
import com.meditrace.util.ConnectionProvider;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * JDBC access to the {@code packs} table (one row per physical pack).
 */
public class PackDAO extends AbstractDAO implements GenericDAO<Pack, Long> {

    /** Creates a DAO that uses the application's MySQL database. */
    public PackDAO() {
        super();
    }

    /**
     * Creates a DAO on a specific connection source.
     *
     * @param connections where to get JDBC connections (H2 in tests)
     */
    public PackDAO(ConnectionProvider connections) {
        super(connections);
    }

    private static final String COLUMNS =
            "pack_id, pack_code, batch_id, status, current_holder_id, sold_city, sold_at, created_at";

    private static final String INSERT_SQL =
            "INSERT INTO packs (pack_code, batch_id, status, current_holder_id) VALUES (?, ?, ?, ?)";

    private static final RowMapper<Pack> MAPPER = rs -> {
        Pack p = new Pack();
        p.setPackId(rs.getLong("pack_id"));
        p.setPackCode(rs.getString("pack_code"));
        p.setBatchId(rs.getLong("batch_id"));
        p.setStatus(PackStatus.valueOf(rs.getString("status")));
        p.setCurrentHolderId(getNullableLong(rs, "current_holder_id"));
        p.setSoldCity(rs.getString("sold_city"));
        p.setSoldAt(rs.getObject("sold_at", LocalDateTime.class));
        p.setCreatedAt(rs.getObject("created_at", LocalDateTime.class));
        return p;
    };

    @Override
    public Optional<Pack> findById(Long id) throws DataAccessException {
        return queryOne("SELECT " + COLUMNS + " FROM packs WHERE pack_id = ?", MAPPER, id);
    }

    @Override
    public List<Pack> findAll() throws DataAccessException {
        return queryList("SELECT " + COLUMNS + " FROM packs ORDER BY pack_id", MAPPER);
    }

    @Override
    public Long save(Pack p) throws DataAccessException {
        long id = insertAndGetKey(INSERT_SQL, p.getPackCode(), p.getBatchId(), p.getStatus(), p.getCurrentHolderId());
        p.setPackId(id);
        return id;
    }

    /**
     * Inserts many packs in one round-trip using JDBC <b>batch</b> updates
     * ({@code addBatch} / {@code executeBatch}). Runs on the caller's connection so it joins
     * the surrounding transaction.
     */
    public void insertAll(Connection con, List<Pack> packs) throws DataAccessException {
        try (PreparedStatement ps = con.prepareStatement(INSERT_SQL)) {
            for (Pack p : packs) {
                bind(ps, p.getPackCode(), p.getBatchId(), p.getStatus(), p.getCurrentHolderId());
                ps.addBatch();
            }
            ps.executeBatch();
        } catch (SQLException e) {
            throw new DataAccessException("Could not insert packs: " + e.getMessage(), e);
        }
    }

    @Override
    public long count() throws DataAccessException {
        return queryLong("SELECT COUNT(*) FROM packs");
    }

    // ---------------------------------------------------------------- extra finders

    /** The lookup behind every customer scan. pack_code has a UNIQUE index, so this is fast. */
    public Optional<Pack> findByCode(String packCode) throws DataAccessException {
        return queryOne("SELECT " + COLUMNS + " FROM packs WHERE pack_code = ?", MAPPER, packCode);
    }

    /**
     * All packs of one batch, in creation order.
     *
     * @param batchId the batch
     * @return packs
     * @throws DataAccessException on SQL errors
     */
    public List<Pack> findByBatch(long batchId) throws DataAccessException {
        return queryList("SELECT " + COLUMNS + " FROM packs WHERE batch_id = ? ORDER BY pack_id", MAPPER, batchId);
    }

    /** Just the codes of a batch - input to the batch fingerprint. */
    public List<String> findCodesByBatch(long batchId) throws DataAccessException {
        return queryList("SELECT pack_code FROM packs WHERE batch_id = ?", rs -> rs.getString(1), batchId);
    }

    /**
     * Counts the packs a participant holds with a given status.
     *
     * @param holderId the participant
     * @param status   IN_CHAIN, IN_TRANSIT or SOLD
     * @return number of packs
     * @throws DataAccessException on SQL errors
     */
    public long countByHolderAndStatus(long holderId, PackStatus status) throws DataAccessException {
        return queryLong("SELECT COUNT(*) FROM packs WHERE current_holder_id = ? AND status = ?", holderId, status);
    }

    /**
     * Counts every pack a manufacturer has produced.
     *
     * @param manufacturerId the manufacturer
     * @return number of packs
     * @throws DataAccessException on SQL errors
     */
    public long countByManufacturer(long manufacturerId) throws DataAccessException {
        return queryLong("SELECT COUNT(*) FROM packs p JOIN batches b ON b.batch_id = p.batch_id "
                + "WHERE b.manufacturer_id = ?", manufacturerId);
    }

    /**
     * Counts a manufacturer's packs with a given status, wherever they are now.
     *
     * @param manufacturerId the manufacturer
     * @param status         pack status
     * @return number of packs
     * @throws DataAccessException on SQL errors
     */
    public long countByManufacturerAndStatus(long manufacturerId, PackStatus status) throws DataAccessException {
        return queryLong("SELECT COUNT(*) FROM packs p JOIN batches b ON b.batch_id = p.batch_id "
                + "WHERE b.manufacturer_id = ? AND p.status = ?", manufacturerId, status);
    }

    // ---------------------------------------------------------------- handover support

    /**
     * Number of packs of one batch that a participant holds in stock (not in transit, not sold).
     *
     * @param batchId  the batch
     * @param holderId the participant
     * @return packs available to ship or sell
     * @throws DataAccessException on SQL errors
     */
    public long countInStock(long batchId, long holderId) throws DataAccessException {
        return queryLong("SELECT COUNT(*) FROM packs WHERE batch_id = ? AND current_holder_id = ? AND status = ?",
                batchId, holderId, PackStatus.IN_CHAIN);
    }

    /**
     * Picks and <b>locks</b> ({@code SELECT ... FOR UPDATE}) up to {@code limit} in-stock packs
     * of a batch held by a participant, oldest first. The row locks last until the caller's
     * transaction commits, so two simultaneous shipments cannot take the same packs.
     *
     * @param con      connection of the surrounding JDBC transaction
     * @param batchId  the batch to ship from
     * @param holderId the current holder (the sender)
     * @param limit    how many packs are wanted
     * @return the locked packs (may be fewer than {@code limit})
     * @throws DataAccessException on SQL errors
     */
    public List<Pack> lockInStock(Connection con, long batchId, long holderId, int limit)
            throws DataAccessException {
        return queryList(con, "SELECT " + COLUMNS + " FROM packs WHERE batch_id = ? AND current_holder_id = ? "
                + "AND status = ? ORDER BY pack_id LIMIT ? FOR UPDATE", MAPPER, batchId, holderId,
                PackStatus.IN_CHAIN, limit);
    }

    /**
     * Moves packs to a new holder with a new status, as one JDBC batch update.
     *
     * @param con       connection of the surrounding JDBC transaction
     * @param packIds   packs to move
     * @param newHolder user id of the new holder
     * @param status    new status (IN_TRANSIT when shipped)
     * @return number of rows changed
     * @throws DataAccessException on SQL errors
     */
    public int moveToHolder(Connection con, List<Long> packIds, long newHolder, PackStatus status)
            throws DataAccessException {
        try (PreparedStatement ps = con.prepareStatement(
                "UPDATE packs SET current_holder_id = ?, status = ? WHERE pack_id = ?")) {
            for (Long id : packIds) {
                bind(ps, newHolder, status, id);
                ps.addBatch();
            }
            int changed = 0;
            for (int n : ps.executeBatch()) {
                changed += Math.max(n, 0);
            }
            return changed;
        } catch (SQLException e) {
            throw new DataAccessException("Could not move packs: " + e.getMessage(), e);
        }
    }

    /**
     * Confirms receipt of a consignment: its packs go from IN_TRANSIT to IN_CHAIN, but only
     * those still in transit to this receiver.
     *
     * @param con        connection of the surrounding JDBC transaction
     * @param txId       the HANDOVER transaction
     * @param receiverId the receiving user
     * @return number of packs received
     * @throws DataAccessException on SQL errors
     */
    public int markReceived(Connection con, long txId, long receiverId) throws DataAccessException {
        return executeUpdate(con, "UPDATE packs SET status = ? WHERE status = ? AND current_holder_id = ? "
                        + "AND pack_id IN (SELECT pack_id FROM transaction_packs WHERE tx_id = ?)",
                PackStatus.IN_CHAIN, PackStatus.IN_TRANSIT, receiverId, txId);
    }

    /**
     * Records a retail sale. The WHERE clause re-checks holder and status, so a pack can be
     * sold only once and only by the pharmacy that has it on the shelf.
     *
     * @param packId   the pack
     * @param holderId the selling pharmacy
     * @param city     where it was sold
     * @param soldAt   time of sale (IST, whole seconds)
     * @return true if exactly one pack was marked sold
     * @throws DataAccessException on SQL errors
     */
    public boolean markSold(long packId, long holderId, String city, LocalDateTime soldAt)
            throws DataAccessException {
        return executeUpdate("UPDATE packs SET status = ?, sold_city = ?, sold_at = ? "
                        + "WHERE pack_id = ? AND current_holder_id = ? AND status = ?",
                PackStatus.SOLD, city, soldAt, packId, holderId, PackStatus.IN_CHAIN) == 1;
    }

    /**
     * Codes of packs a participant holds with a given status, for pick lists.
     *
     * @param holderId the participant
     * @param status   pack status to match
     * @param limit    maximum codes returned
     * @return pack codes ordered by batch and code
     * @throws DataAccessException on SQL errors
     */
    public List<String> findCodesByHolderAndStatus(long holderId, PackStatus status, int limit)
            throws DataAccessException {
        return queryList("SELECT pack_code FROM packs WHERE current_holder_id = ? AND status = ? "
                + "ORDER BY batch_id, pack_code LIMIT ?", rs -> rs.getString(1), holderId, status, limit);
    }
}
