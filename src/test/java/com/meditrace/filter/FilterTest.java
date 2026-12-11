package com.meditrace.filter;

import com.meditrace.testsupport.MockWeb;
import com.meditrace.testsupport.TestData;
import com.meditrace.util.AppConstants;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests for the two filters: role-based access control ({@link AuthFilter}) and UTF-8 plus
 * security headers ({@link EncodingFilter}).
 */
class FilterTest {

    private final MockWeb web = new MockWeb();
    private final FilterChain chain = mock(FilterChain.class);
    private final AuthFilter auth = new AuthFilter();

    private void request(String servletPath, String query) {
        when(web.request.getServletPath()).thenReturn(servletPath);
        when(web.request.getRequestURI()).thenReturn(MockWeb.CTX + servletPath);
        when(web.request.getQueryString()).thenReturn(query);
    }

    @Test
    @DisplayName("not signed in: redirect to login, remembering the page asked for")
    void anonymousRedirectedToLogin() throws Exception {
        request("/manufacturer/labels", "batch=B1023");
        auth.doFilter(web.request, web.response, chain);
        verify(web.response).sendRedirect(MockWeb.CTX + "/login?next=%2Fmanufacturer%2Flabels%3Fbatch%3DB1023");
        verify(chain, never()).doFilter(web.request, web.response);
    }

    @Test
    @DisplayName("signed in with another role: HTTP 403")
    void wrongRoleForbidden() throws Exception {
        web.sessionAttributes.put(AppConstants.SESSION_USER, TestData.pharmacy());
        request("/distributor/dashboard", null);
        auth.doFilter(web.request, web.response, chain);
        verify(web.response).sendError(eq(403), anyString());
        assertTrue(String.valueOf(web.requestAttributes.get("errorMessage")).contains("Distributor"));
        verify(chain, never()).doFilter(web.request, web.response);
    }

    @Test
    @DisplayName("own area: continues to the servlet, never cached")
    void ownAreaAllowed() throws Exception {
        web.sessionAttributes.put(AppConstants.SESSION_USER, TestData.distributor());
        request("/distributor/handover", null);
        auth.doFilter(web.request, web.response, chain);
        verify(chain).doFilter(web.request, web.response);
        verify(web.response).setHeader("Cache-Control", "no-store");
    }

    @Test
    @DisplayName("every response is UTF-8 with anti-sniffing and anti-framing headers")
    void encodingAndSecurityHeaders() throws Exception {
        new EncodingFilter().doFilter(web.request, web.response, chain);
        verify(web.request).setCharacterEncoding("UTF-8");
        verify(web.response).setCharacterEncoding("UTF-8");
        verify(web.response).setHeader("X-Content-Type-Options", "nosniff");
        verify(web.response).setHeader("X-Frame-Options", "DENY");
        verify(chain).doFilter(web.request, web.response);
    }
}
