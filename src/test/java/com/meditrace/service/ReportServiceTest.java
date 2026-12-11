package com.meditrace.service;

import com.meditrace.dao.ReportDAO;
import com.meditrace.dao.ScanDAO;
import com.meditrace.exception.MediTraceException;
import com.meditrace.exception.UnauthorizedException;
import com.meditrace.model.Report;
import com.meditrace.model.Scan;
import com.meditrace.model.VerificationStatus;
import com.meditrace.testsupport.TestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link ReportService} with mocked DAOs: field validation and the rules that tie a
 * report to a suspicious scan.
 */
class ReportServiceTest {

    private final ReportDAO reportDAO = mock(ReportDAO.class);
    private final ScanDAO scanDAO = mock(ScanDAO.class);
    private final ReportService service = new ReportService(reportDAO, scanDAO);

    private void scanOf(long id, VerificationStatus status) throws Exception {
        Scan s = new Scan("MT-B1023-2D81E4", 7L, status, "127.0.0.1", "JUnit");
        s.setScanId(id);
        when(scanDAO.findById(id)).thenReturn(Optional.of(s));
    }

    @Test
    @DisplayName("a valid report is saved as OPEN with the scan's pack code and trimmed fields")
    void savesValidReport() throws Exception {
        scanOf(5, VerificationStatus.POSSIBLE_FAKE);
        Report r = service.submit(5, "  Priya ", "", " Lucknow ", "  Print on the foil is blurred.  ");
        verify(reportDAO).save(r);
        assertEquals("MT-B1023-2D81E4", r.getPackCode());
        assertEquals(5L, r.getScanId());
        assertEquals("Priya", r.getReporterName());
        assertNull(r.getReporterPhone());
        assertEquals("Lucknow", r.getCity());
        assertEquals("Print on the foil is blurred.", r.getDescription());
        assertEquals(Report.Status.OPEN, r.getStatus());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "too short"})
    @DisplayName("a missing or very short description is rejected before touching the database")
    void descriptionRequired(String description) {
        MediTraceException e = assertThrows(MediTraceException.class,
                () -> service.submit(5, null, null, null, description));
        assertTrue(e.getMessage().contains("describe"));
        verifyNoInteractions(scanDAO, reportDAO);
    }

    @Test
    @DisplayName("over-long fields are rejected")
    void tooLong() {
        String ok = "Seal was broken.";
        assertThrows(MediTraceException.class, () -> service.submit(5, null, null, null, "x".repeat(1001)));
        assertThrows(MediTraceException.class, () -> service.submit(5, "n".repeat(101), null, null, ok));
        assertThrows(MediTraceException.class, () -> service.submit(5, null, null, "c".repeat(61), ok));
    }

    @Test
    @DisplayName("Indian mobile numbers are normalised to 10 digits; anything else is rejected")
    void phoneNumbers() throws Exception {
        assertEquals("9876543210", ReportService.normalisePhone("+91 98765-43210"));
        assertEquals("9876543210", ReportService.normalisePhone("09876543210"));
        assertNull(ReportService.normalisePhone("   "));
        assertThrows(MediTraceException.class, () -> ReportService.normalisePhone("12345"));
        assertThrows(MediTraceException.class, () -> ReportService.normalisePhone("5876543210"));
    }

    @Test
    @DisplayName("an unknown scan, a genuine scan or an already reported scan cannot be reported")
    void scanRules() throws Exception {
        String ok = "Seal was broken.";
        when(scanDAO.findById(anyLong())).thenReturn(Optional.empty());
        assertThrows(MediTraceException.class, () -> service.submit(99, null, null, null, ok));

        scanOf(6, VerificationStatus.GENUINE);
        assertTrue(assertThrows(MediTraceException.class, () -> service.submit(6, null, null, null, ok))
                .getMessage().contains("genuine"));
        assertTrue(service.findReportableScan(6).isEmpty());

        scanOf(7, VerificationStatus.NOT_FOUND);
        when(reportDAO.countByScan(7)).thenReturn(1L);
        assertThrows(MediTraceException.class, () -> service.submit(7, null, null, null, ok));
        assertTrue(service.findReportableScan(7).isEmpty());
        verify(reportDAO, never()).save(any());
    }

    @Test
    @DisplayName("only manufacturers see and handle reports")
    void manufacturerOnly() throws Exception {
        assertTrue(service.openReportsFor(TestData.pharmacy()).isEmpty());
        verify(reportDAO, never()).findOpenForManufacturer(anyLong(), anyInt());
        assertThrows(UnauthorizedException.class,
                () -> service.updateStatus(TestData.distributor(), 1, "CLOSED"));
        when(reportDAO.findForManufacturer(1, 1)).thenReturn(Optional.empty());
        assertThrows(UnauthorizedException.class,
                () -> service.updateStatus(TestData.manufacturer(), 1, "CLOSED"));
    }

    @Test
    @DisplayName("status must be INVESTIGATING or CLOSED and must change")
    void statusRules() throws Exception {
        Report r = new Report();
        r.setReportId(1);
        r.setStatus(Report.Status.INVESTIGATING);
        when(reportDAO.findForManufacturer(1, 1)).thenReturn(Optional.of(r));
        assertThrows(MediTraceException.class, () -> service.updateStatus(TestData.manufacturer(), 1, "OPEN"));
        assertThrows(MediTraceException.class,
                () -> service.updateStatus(TestData.manufacturer(), 1, "INVESTIGATING"));
        assertEquals(Report.Status.CLOSED, service.updateStatus(TestData.manufacturer(), 1, "CLOSED").getStatus());
        verify(reportDAO).update(r);
    }
}
