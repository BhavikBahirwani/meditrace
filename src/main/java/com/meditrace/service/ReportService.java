package com.meditrace.service;

import com.meditrace.dao.ReportDAO;
import com.meditrace.dao.ScanDAO;
import com.meditrace.exception.DataAccessException;
import com.meditrace.exception.MediTraceException;
import com.meditrace.exception.UnauthorizedException;
import com.meditrace.model.Report;
import com.meditrace.model.Role;
import com.meditrace.model.Scan;
import com.meditrace.model.User;
import com.meditrace.util.ValidationUtil;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * "Report fake" complaints from customers, and the manufacturer's follow-up.
 *
 * <p>A report is always tied to the scan that showed the customer a warning: the verify page
 * passes the id of the logged scan, and this service only accepts it if that scan really ended
 * in Tampered, Possible fake or Not found. So nobody can file a complaint about a genuine pack
 * by posting the form directly, and each scan can be reported once.
 *
 * <p>The manufacturer whose batch the code claims (the {@code MT-<batch>-} prefix) sees open
 * reports on their dashboard and moves each one OPEN, then INVESTIGATING, then CLOSED.
 */
public class ReportService {

    /** Shortest useful description: "Seal was broken" is 15 characters. */
    static final int MIN_DESCRIPTION = 10;
    static final int MAX_DESCRIPTION = 1000;
    static final int MAX_NAME = 100;
    static final int MAX_CITY = 60;
    /** How many open reports the dashboard lists. */
    static final int DASHBOARD_LIMIT = 20;

    /** Optional phone: 10 digits, optionally with a +91 / 0 prefix, spaces or dashes allowed. */
    private static final Pattern PHONE = Pattern.compile("(\\+91|0)?[6-9]\\d{9}");

    private final ReportDAO reportDAO;
    private final ScanDAO scanDAO;

    /** Creates a service on the application's database. */
    public ReportService() {
        this(new ReportDAO(), new ScanDAO());
    }

    /**
     * Creates a service with explicit DAOs (unit tests pass mocks).
     *
     * @param reportDAO reports table
     * @param scanDAO   scans table
     */
    public ReportService(ReportDAO reportDAO, ScanDAO scanDAO) {
        this.reportDAO = reportDAO;
        this.scanDAO = scanDAO;
    }

    /**
     * Loads the scan a customer wants to report, if it may still be reported.
     *
     * @param scanId id from the verify page
     * @return the scan, or empty if it does not exist, was Genuine, or was already reported
     * @throws DataAccessException on database errors
     */
    public Optional<Scan> findReportableScan(long scanId) throws DataAccessException {
        Optional<Scan> scan = scanDAO.findById(scanId);
        if (scan.isEmpty() || !scan.get().getResult().isReportable() || reportDAO.countByScan(scanId) > 0) {
            return Optional.empty();
        }
        return scan;
    }

    /**
     * Validates and saves a customer's report.
     *
     * @param scanId      the scan that showed the warning
     * @param name        reporter's name (optional)
     * @param phone       reporter's phone (optional)
     * @param city        where the pack was bought (optional)
     * @param description what looked wrong (required)
     * @return the saved report with its reference number
     * @throws MediTraceException  with a customer-friendly message if a field is invalid, the scan
     *                             cannot be reported, or it was already reported
     * @throws DataAccessException on database errors
     */
    public Report submit(long scanId, String name, String phone, String city, String description)
            throws MediTraceException {
        String cleanDescription = ValidationUtil.clean(description);
        if (cleanDescription == null || cleanDescription.length() < MIN_DESCRIPTION) {
            throw new MediTraceException("Please describe what looked wrong (at least " + MIN_DESCRIPTION
                    + " characters).");
        }
        if (cleanDescription.length() > MAX_DESCRIPTION) {
            throw new MediTraceException("The description is too long (maximum " + MAX_DESCRIPTION
                    + " characters).");
        }
        String cleanName = ValidationUtil.clean(name);
        if (cleanName != null && cleanName.length() > MAX_NAME) {
            throw new MediTraceException("The name is too long (maximum " + MAX_NAME + " characters).");
        }
        String cleanCity = ValidationUtil.clean(city);
        if (cleanCity != null && cleanCity.length() > MAX_CITY) {
            throw new MediTraceException("The city is too long (maximum " + MAX_CITY + " characters).");
        }
        final String cleanPhone = normalisePhone(phone);

        Scan scan = scanDAO.findById(scanId)
                .orElseThrow(() -> new MediTraceException("This check could not be found. Please verify the "
                        + "pack again and use the form on the result page."));
        if (!scan.getResult().isReportable()) {
            throw new MediTraceException("This pack was verified as genuine, so there is nothing to report.");
        }
        if (reportDAO.countByScan(scanId) > 0) {
            throw new MediTraceException("This check has already been reported. Thank you!");
        }

        Report report = new Report();
        report.setPackCode(scan.getPackCode());
        report.setScanId(scanId);
        report.setReporterName(cleanName);
        report.setReporterPhone(cleanPhone);
        report.setCity(cleanCity);
        report.setDescription(cleanDescription);
        report.setStatus(Report.Status.OPEN);
        reportDAO.save(report);
        return report;
    }

    /**
     * Open and investigating reports about a manufacturer's batches, for the dashboard.
     *
     * @param user the signed-in user
     * @return newest first; empty for distributors and pharmacies
     * @throws DataAccessException on database errors
     */
    public List<Report> openReportsFor(User user) throws DataAccessException {
        if (user.getRole() != Role.MANUFACTURER) {
            return List.of();
        }
        return reportDAO.findOpenForManufacturer(user.getUserId(), DASHBOARD_LIMIT);
    }

    /**
     * Moves a report along its workflow. Only the manufacturer of the batch the code claims may do it.
     *
     * @param user     the signed-in manufacturer
     * @param reportId the report
     * @param status   new status name: INVESTIGATING or CLOSED
     * @return the updated report
     * @throws UnauthorizedException if the user is not a manufacturer or the report is not theirs
     * @throws MediTraceException    if the status is unknown or the report is already closed
     * @throws DataAccessException   on database errors
     */
    public Report updateStatus(User user, long reportId, String status) throws MediTraceException {
        if (user.getRole() != Role.MANUFACTURER) {
            throw new UnauthorizedException("Only manufacturers handle customer reports.");
        }
        Report.Status next = parseStatus(status);
        Report report = reportDAO.findForManufacturer(reportId, user.getUserId())
                .orElseThrow(() -> new UnauthorizedException("Report #" + reportId
                        + " is not about one of your batches."));
        if (!report.isOpen()) {
            throw new MediTraceException("Report #" + reportId + " is already closed.");
        }
        if (report.getStatus() == next) {
            throw new MediTraceException("Report #" + reportId + " is already " + next.name().toLowerCase()
                    + ".");
        }
        report.setStatus(next);
        reportDAO.update(report);
        return report;
    }

    /** Accepts only the two statuses a manufacturer can set. */
    private static Report.Status parseStatus(String status) throws MediTraceException {
        if ("INVESTIGATING".equals(status)) {
            return Report.Status.INVESTIGATING;
        }
        if ("CLOSED".equals(status)) {
            return Report.Status.CLOSED;
        }
        throw new MediTraceException("Unknown report status.");
    }

    /**
     * Normalises an optional Indian phone number to its last 10 digits.
     *
     * @param phone what the customer typed, may be blank
     * @return 10 digits, or null if blank
     * @throws MediTraceException if something was typed but it is not a valid mobile number
     */
    static String normalisePhone(String phone) throws MediTraceException {
        String clean = ValidationUtil.clean(phone);
        if (clean == null) {
            return null;
        }
        String compact = clean.replaceAll("[\\s-]", "");
        if (!PHONE.matcher(compact).matches()) {
            throw new MediTraceException("Please enter a 10-digit mobile number, or leave the phone empty.");
        }
        return compact.substring(compact.length() - 10);
    }
}
