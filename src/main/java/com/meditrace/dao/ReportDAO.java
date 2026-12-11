package com.meditrace.dao;

import com.meditrace.exception.DataAccessException;
import com.meditrace.model.Report;
import com.meditrace.util.ConnectionProvider;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * JDBC access to the {@code reports} table (customer fake-medicine complaints).
 */
public class ReportDAO extends AbstractDAO implements GenericDAO<Report, Long> {

    /** Creates a DAO that uses the application's MySQL database. */
    public ReportDAO() {
        super();
    }

    /**
     * Creates a DAO on a specific connection source.
     *
     * @param connections where to get JDBC connections (H2 in tests)
     */
    public ReportDAO(ConnectionProvider connections) {
        super(connections);
    }

    private static final String COLUMNS = "report_id, pack_code, scan_id, reporter_name, reporter_phone, city, "
            + "description, status, created_at";

    private static final RowMapper<Report> MAPPER = rs -> {
        Report r = new Report();
        r.setReportId(rs.getLong("report_id"));
        r.setPackCode(rs.getString("pack_code"));
        r.setScanId(getNullableLong(rs, "scan_id"));
        r.setReporterName(rs.getString("reporter_name"));
        r.setReporterPhone(rs.getString("reporter_phone"));
        r.setCity(rs.getString("city"));
        r.setDescription(rs.getString("description"));
        r.setStatus(Report.Status.valueOf(rs.getString("status")));
        r.setCreatedAt(rs.getObject("created_at", LocalDateTime.class));
        return r;
    };

    @Override
    public Optional<Report> findById(Long id) throws DataAccessException {
        return queryOne("SELECT " + COLUMNS + " FROM reports WHERE report_id = ?", MAPPER, id);
    }

    @Override
    public List<Report> findAll() throws DataAccessException {
        return queryList("SELECT " + COLUMNS + " FROM reports ORDER BY created_at DESC", MAPPER);
    }

    @Override
    public Long save(Report r) throws DataAccessException {
        long id = insertAndGetKey("INSERT INTO reports (pack_code, scan_id, reporter_name, reporter_phone, city, "
                        + "description, status) VALUES (?, ?, ?, ?, ?, ?, ?)",
                r.getPackCode(), r.getScanId(), r.getReporterName(), r.getReporterPhone(), r.getCity(),
                r.getDescription(), r.getStatus());
        r.setReportId(id);
        return id;
    }

    /** Only the workflow status of a report may change. */
    @Override
    public boolean update(Report r) throws DataAccessException {
        return executeUpdate("UPDATE reports SET status = ? WHERE report_id = ?", r.getStatus(), r.getReportId()) == 1;
    }

    @Override
    public long count() throws DataAccessException {
        return queryLong("SELECT COUNT(*) FROM reports");
    }

    /**
     * Joins a report to the batch its code claims to come from. Pack codes are printed as
     * {@code MT-<batch no>-<6 hex>}, so the prefix identifies the batch even when the code itself
     * is a forgery that matches no pack (a "Not found" report). Batch numbers are alphanumeric,
     * so they can never contain the LIKE wildcards % or _.
     */
    private static final String JOIN_CLAIMED_BATCH =
            " FROM reports r JOIN batches b ON r.pack_code LIKE CONCAT('MT-', b.batch_no, '-%') ";

    private static final String R_COLUMNS = "r.report_id, r.pack_code, r.scan_id, r.reporter_name, "
            + "r.reporter_phone, r.city, r.description, r.status, r.created_at";

    private static final RowMapper<Report> MANUFACTURER_MAPPER = rs -> {
        Report r = MAPPER.map(rs);
        r.setBatchNo(rs.getString("batch_no"));
        r.setProductName(rs.getString("medicine_name") + " " + rs.getString("strength"));
        return r;
    };

    /**
     * Counts OPEN and INVESTIGATING reports about codes that claim one of this manufacturer's batches.
     *
     * @param manufacturerId the manufacturer's user id
     * @return number of reports that still need attention
     * @throws DataAccessException on SQL errors
     */
    public long countOpenForManufacturer(long manufacturerId) throws DataAccessException {
        return queryLong("SELECT COUNT(*)" + JOIN_CLAIMED_BATCH
                + "WHERE b.manufacturer_id = ? AND r.status <> 'CLOSED'", manufacturerId);
    }

    /**
     * Lists OPEN and INVESTIGATING reports about this manufacturer's batches, newest first.
     *
     * @param manufacturerId the manufacturer's user id
     * @param limit          maximum rows
     * @return reports with batch number and medicine filled in
     * @throws DataAccessException on SQL errors
     */
    public List<Report> findOpenForManufacturer(long manufacturerId, int limit) throws DataAccessException {
        return queryList("SELECT " + R_COLUMNS + ", b.batch_no, b.medicine_name, b.strength" + JOIN_CLAIMED_BATCH
                + "WHERE b.manufacturer_id = ? AND r.status <> 'CLOSED' "
                + "ORDER BY r.created_at DESC, r.report_id DESC LIMIT ?", MANUFACTURER_MAPPER, manufacturerId, limit);
    }

    /**
     * Loads one report only if it is about one of this manufacturer's batches (ownership check).
     *
     * @param reportId       the report
     * @param manufacturerId the manufacturer's user id
     * @return the report, or empty if it does not exist or belongs to another manufacturer
     * @throws DataAccessException on SQL errors
     */
    public Optional<Report> findForManufacturer(long reportId, long manufacturerId) throws DataAccessException {
        return queryOne("SELECT " + R_COLUMNS + ", b.batch_no, b.medicine_name, b.strength" + JOIN_CLAIMED_BATCH
                + "WHERE r.report_id = ? AND b.manufacturer_id = ?", MANUFACTURER_MAPPER, reportId, manufacturerId);
    }

    /**
     * Counts reports already filed for one scan (a scan may be reported only once).
     *
     * @param scanId the scan
     * @return number of reports linked to it
     * @throws DataAccessException on SQL errors
     */
    public long countByScan(long scanId) throws DataAccessException {
        return queryLong("SELECT COUNT(*) FROM reports WHERE scan_id = ?", scanId);
    }

    /**
     * All customer reports about one pack code, newest first.
     *
     * @param packCode the pack code
     * @return reports
     * @throws DataAccessException on SQL errors
     */
    public List<Report> findByPackCode(String packCode) throws DataAccessException {
        return queryList("SELECT " + COLUMNS + " FROM reports WHERE pack_code = ? ORDER BY created_at DESC",
                MAPPER, packCode);
    }
}
