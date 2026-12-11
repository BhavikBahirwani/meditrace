package com.meditrace.servlet;

import com.meditrace.exception.DataAccessException;
import com.meditrace.model.Batch;
import com.meditrace.model.PackLabel;
import com.meditrace.model.User;
import com.meditrace.service.BatchService;
import com.meditrace.testsupport.MockWeb;
import com.meditrace.testsupport.TestData;
import com.meditrace.util.AppConstants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests for {@link LabelServlet}: one QR label per pack, pointing at the configured verify URL.
 */
class LabelServletTest {

    private final BatchService service = mock(BatchService.class);
    private MockWeb web;
    private LabelServlet servlet;
    private final User xyz = TestData.manufacturer();

    @BeforeEach
    void setUp() {
        web = new MockWeb();
        servlet = web.init(new LabelServlet() {
            @Override
            protected BatchService createService() {
                return service;
            }
        });
        web.sessionAttributes.put(AppConstants.SESSION_USER, xyz);
    }

    @Test
    @DisplayName("one label per pack, sorted, each QR pointing at /verify?code=...")
    @SuppressWarnings("unchecked")
    void labelsForOwnBatch() throws Exception {
        Batch b = TestData.batch("B1023", 2);
        b.setPackCodes(List.of("MT-B1023-F14E87", "MT-B1023-7F3A9C"));
        when(service.findOwnBatch(xyz, "B1023")).thenReturn(Optional.of(b));
        web.param("batch", "b1023");

        servlet.doGet(web.request, web.response);

        assertEquals("/WEB-INF/jsp/labels.jsp", web.forwardedTo);
        List<PackLabel> labels = (List<PackLabel>) web.requestAttributes.get("labels");
        assertEquals(2, labels.size());
        assertEquals("MT-B1023-7F3A9C", labels.get(0).getPackCode());
        assertEquals("http://localhost:8080/meditrace/verify?code=MT-B1023-7F3A9C", labels.get(0).getVerifyUrl());
        assertTrue(labels.get(0).getQrSvg().startsWith("<svg"));
    }

    @Test
    @DisplayName("the QR base URL can be set in web.xml (e.g. a LAN address for phone demos)")
    void configuredBaseUrl() {
        when(web.context.getInitParameter(LabelServlet.BASE_URL_PARAM)).thenReturn("http://192.168.1.20:8080/meditrace/");
        assertEquals("http://192.168.1.20:8080/meditrace", servlet.baseUrl());
    }

    @Test
    @DisplayName("someone else's or an unknown batch: 404")
    void notFound() throws Exception {
        when(service.findOwnBatch(any(), anyString())).thenReturn(Optional.empty());
        web.param("batch", "B9999");
        servlet.doGet(web.request, web.response);
        verify(web.response).setStatus(404);
        assertEquals("/WEB-INF/jsp/error.jsp", web.forwardedTo);
    }

    @Test
    @DisplayName("database error: 500")
    void dbError() throws Exception {
        when(service.findOwnBatch(any(), anyString())).thenThrow(new DataAccessException("down"));
        web.param("batch", "B1023");
        servlet.doGet(web.request, web.response);
        verify(web.response).setStatus(500);
    }
}
