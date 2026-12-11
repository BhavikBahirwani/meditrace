package com.meditrace.dao;

import com.meditrace.exception.MediTraceException;
import com.meditrace.exception.UnauthorizedException;
import com.meditrace.model.Batch;
import com.meditrace.model.Report;
import com.meditrace.model.Role;
import com.meditrace.model.Scan;
import com.meditrace.model.User;
import com.meditrace.model.VerificationStatus;
import com.meditrace.service.BatchService;
import com.meditrace.service.ReportService;
import com.meditrace.testsupport.H2Database;
import com.meditrace.testsupport.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * "Report fake" end to end on H2: real ReportDAO SQL (including the batch-prefix join that finds the
 * manufacturer of a forged code) behind the real ReportService.
 */
class ReportIntegrationTest {

    private H2Database db;
    private ScanDAO scanDAO;
    private ReportDAO reportDAO;
    private ReportService service;
    private User xyz;
    private User other;
    private Batch batch;

    @BeforeEach
    void setUp() throws Exception {
        db = H2Database.create();
        UserDAO users = new UserDAO(db);
        xyz = TestData.manufacturer();
        xyz.setUserId(0);
        users.save(xyz);
        other = TestData.user(Role.MANUFACTURER, 0, "otherpharma");
        users.save(other);
        scanDAO = new ScanDAO(db);
        reportDAO = new ReportDAO(db);
        service = new ReportService(reportDAO, scanDAO);
        batch = new BatchService(null, new BatchDAO(db), new PackDAO(db), new TransactionDAO(db), db)
                .registerBatch(xyz, TestData.batch("B2010", 2));
    }

    private long scan(String code, VerificationStatus status) throws Exception {
        return scanDAO.save(new Scan(code, null, status, "127.0.0.1", "JUnit"));
    }

    @Test
    @DisplayName("reports on a cloned code and on a forged code of the batch both reach its manufacturer")
    void manufacturerSeesReportsAboutItsBatches() throws Exception {
        String realCode = batch.getPackCodes().get(0);
        long cloned = scan(realCode, VerificationStatus.POSSIBLE_FAKE);
        long forged = scan("MT-B2010-000000", VerificationStatus.NOT_FOUND);
        long unknownBatch = scan("MT-B9999-000000", VerificationStatus.NOT_FOUND);

        Report first = service.submit(cloned, "Priya", "+91 98765-43210", "Lucknow", "The foil print is blurred.");
        service.submit(forged, null, null, null, "Code is not registered at all.");
        service.submit(unknownBatch, null, null, null, "Strip from a roadside stall.");

        assertTrue(first.getReportId() > 0);
        assertEquals("9876543210", first.getReporterPhone());
        List<Report> open = service.openReportsFor(xyz);
        assertEquals(2, open.size());
        assertEquals("B2010", open.get(0).getBatchNo());
        assertEquals("Paracetamol 500 mg", open.get(0).getProductName());
        assertEquals(2, reportDAO.countOpenForManufacturer(xyz.getUserId()));
        assertTrue(service.openReportsFor(other).isEmpty(), "another manufacturer sees nothing");
        assertEquals(3, reportDAO.count());
    }

    @Test
    @DisplayName("a scan can be reported once, and a genuine scan never")
    void oneReportPerSuspiciousScan() throws Exception {
        long suspicious = scan(batch.getPackCodes().get(0), VerificationStatus.TAMPERED);
        long genuine = scan(batch.getPackCodes().get(1), VerificationStatus.GENUINE);

        assertTrue(service.findReportableScan(suspicious).isPresent());
        service.submit(suspicious, null, null, null, "Seal was broken.");
        assertFalse(service.findReportableScan(suspicious).isPresent());
        MediTraceException twice = assertThrows(MediTraceException.class,
                () -> service.submit(suspicious, null, null, null, "Seal was broken again."));
        assertTrue(twice.getMessage().contains("already been reported"));

        assertFalse(service.findReportableScan(genuine).isPresent());
        assertThrows(MediTraceException.class, () -> service.submit(genuine, null, null, null, "Looks fine?"));
        assertEquals(1, reportDAO.count());
    }

    @Test
    @DisplayName("the owning manufacturer moves a report OPEN -> INVESTIGATING -> CLOSED; others get 403")
    void statusWorkflow() throws Exception {
        long scanId = scan("MT-B2010-ABCDEF", VerificationStatus.NOT_FOUND);
        long id = service.submit(scanId, null, null, "Pune", "Box looks different.").getReportId();

        assertThrows(UnauthorizedException.class, () -> service.updateStatus(other, id, "INVESTIGATING"));
        assertEquals(Report.Status.INVESTIGATING, service.updateStatus(xyz, id, "INVESTIGATING").getStatus());
        assertEquals(Report.Status.INVESTIGATING, reportDAO.findById(id).orElseThrow().getStatus());
        service.updateStatus(xyz, id, "CLOSED");
        assertTrue(service.openReportsFor(xyz).isEmpty());
        assertThrows(MediTraceException.class, () -> service.updateStatus(xyz, id, "CLOSED"));
    }
}
