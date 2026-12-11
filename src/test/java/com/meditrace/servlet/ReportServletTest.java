package com.meditrace.servlet;

import com.meditrace.exception.DataAccessException;
import com.meditrace.exception.MediTraceException;
import com.meditrace.exception.UnauthorizedException;
import com.meditrace.model.Report;
import com.meditrace.model.Scan;
import com.meditrace.model.User;
import com.meditrace.model.VerificationStatus;
import com.meditrace.service.ReportService;
import com.meditrace.testsupport.MockWeb;
import com.meditrace.testsupport.TestData;
import com.meditrace.util.AppConstants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Tests for {@link ReportServlet}: the public "Report fake" form (PRG, validation, spam trap) and the
 * manufacturer's status buttons.
 */
class ReportServletTest {

    private final ReportService service = mock(ReportService.class);
    private MockWeb web;
    private ReportServlet servlet;

    @BeforeEach
    void setUp() {
        web = new MockWeb();
        servlet = web.init(new ReportServlet() {
            @Override
            protected ReportService createService() {
                return service;
            }
        });
        when(web.request.getServletPath()).thenReturn(ReportServlet.PUBLIC_PATH);
    }

    private void fillForm() {
        web.param("scanId", "42").param("packCode", "MT-B1023-2D81E4").param("name", "Priya")
                .param("phone", "9876543210").param("city", "Lucknow").param("description", "Foil print is blurred.");
    }

    @Test
    @DisplayName("a valid report is saved, kept in the session and the browser is redirected (PRG)")
    void submitRedirectsToThanks() throws Exception {
        fillForm();
        Report saved = new Report();
        saved.setReportId(9);
        when(service.submit(42, "Priya", "9876543210", "Lucknow", "Foil print is blurred.")).thenReturn(saved);

        servlet.doPost(web.request, web.response);

        assertSame(saved, web.sessionAttributes.get(AppConstants.SESSION_REPORT_THANKS));
        verify(web.response).sendRedirect(MockWeb.CTX + "/report");
    }

    @Test
    @DisplayName("the thank-you page is shown once, then the session entry is gone")
    void thanksShownOnce() throws Exception {
        Report saved = new Report();
        saved.setReportId(9);
        web.sessionAttributes.put(AppConstants.SESSION_REPORT_THANKS, saved);

        servlet.doGet(web.request, web.response);

        assertEquals("/WEB-INF/jsp/report.jsp", web.forwardedTo);
        assertSame(saved, web.requestAttributes.get("report"));
        assertFalse(web.sessionAttributes.containsKey(AppConstants.SESSION_REPORT_THANKS));
    }

    @Test
    @DisplayName("a validation problem shows the form again with the message and HTTP 400")
    void invalidInputShowsForm() throws Exception {
        fillForm();
        when(service.submit(anyLong(), any(), any(), any(), any()))
                .thenThrow(new MediTraceException("Please describe what looked wrong."));

        servlet.doPost(web.request, web.response);

        verify(web.response).setStatus(400);
        assertEquals("/WEB-INF/jsp/report.jsp", web.forwardedTo);
        assertEquals("Please describe what looked wrong.", web.requestAttributes.get("error"));
        assertEquals(42L, web.requestAttributes.get("scanId"));
        assertEquals("MT-B1023-2D81E4", web.requestAttributes.get("packCode"));
    }

    @Test
    @DisplayName("a filled-in spam-trap field is dropped without saving")
    void honeypot() throws Exception {
        fillForm();
        web.param(ReportServlet.HONEYPOT, "http://spam.example");

        servlet.doPost(web.request, web.response);

        verifyNoInteractions(service);
        verify(web.response).sendRedirect(MockWeb.CTX + "/report");
    }

    @Test
    @DisplayName("a database failure shows the 500 page")
    void databaseError() throws Exception {
        fillForm();
        when(service.submit(anyLong(), any(), any(), any(), any())).thenThrow(new DataAccessException("down", null));
        servlet.doPost(web.request, web.response);
        verify(web.response).setStatus(500);
    }

    @Test
    @DisplayName("GET ?scan= shows the form only for a reportable scan")
    void standaloneForm() throws Exception {
        Scan scan = new Scan("MT-B7777-ABCDEF", null, VerificationStatus.NOT_FOUND, "127.0.0.1", "JUnit");
        when(service.findReportableScan(5)).thenReturn(Optional.of(scan));
        web.param("scan", "5");
        servlet.doGet(web.request, web.response);
        assertEquals("/WEB-INF/jsp/report.jsp", web.forwardedTo);
        assertEquals("MT-B7777-ABCDEF", web.requestAttributes.get("packCode"));

        MockWeb other = new MockWeb();
        ReportServlet s2 = other.init(new ReportServlet() {
            @Override
            protected ReportService createService() {
                return service;
            }
        });
        when(other.request.getServletPath()).thenReturn(ReportServlet.PUBLIC_PATH);
        when(service.findReportableScan(6)).thenReturn(Optional.empty());
        other.param("scan", "6");
        s2.doGet(other.request, other.response);
        verify(other.response).setStatus(404);
    }

    @Test
    @DisplayName("no scan id: back to the home page")
    void noScanId() throws Exception {
        web.param("scanId", "abc");
        servlet.doPost(web.request, web.response);
        verify(web.response).sendRedirect(MockWeb.CTX + "/");
        verify(service, never()).submit(anyLong(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("manufacturer status update: flash and back to the dashboard; someone else's report: 403")
    void manufacturerStatus() throws Exception {
        User xyz = TestData.manufacturer();
        web.sessionAttributes.put(AppConstants.SESSION_USER, xyz);
        when(web.request.getServletPath()).thenReturn(ReportServlet.MANUFACTURER_PATH);
        Report r = new Report();
        r.setStatus(Report.Status.INVESTIGATING);
        when(service.updateStatus(xyz, 3, "INVESTIGATING")).thenReturn(r);
        web.param("reportId", "3").param("status", "INVESTIGATING");

        servlet.doPost(web.request, web.response);

        assertEquals(AppConstants.FLASH_OK, web.flashType());
        assertEquals("Report #3 is now being investigated.", web.flash());
        verify(web.response).sendRedirect(MockWeb.CTX + "/manufacturer/dashboard#reports");

        when(service.updateStatus(any(User.class), anyLong(), anyString()))
                .thenThrow(new UnauthorizedException("Report #4 is not about one of your batches."));
        web.param("reportId", "4");
        servlet.doPost(web.request, web.response);
        verify(web.response).setStatus(403);
        assertNull(web.requestAttributes.get("report"));
    }
}
