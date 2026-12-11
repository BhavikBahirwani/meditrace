package com.meditrace.testsupport;

import com.meditrace.blockchain.Blockchain;
import com.meditrace.util.AppConstants;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletConfig;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.util.HashMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;

/**
 * Mockito-backed servlet environment for servlet unit tests. Request, session and context
 * attributes are stored in real maps, so a servlet's {@code setAttribute} can be read back
 * with {@code getAttribute} exactly as in Tomcat.
 */
public final class MockWeb {

    /** Context path used in every test, e.g. redirects go to "/meditrace/...". */
    public static final String CTX = "/meditrace";

    public final HttpServletRequest request = mock(HttpServletRequest.class);
    public final HttpServletResponse response = mock(HttpServletResponse.class);
    public final HttpSession session = mock(HttpSession.class);
    public final ServletContext context = mock(ServletContext.class);
    public final ServletConfig config = mock(ServletConfig.class);
    public final RequestDispatcher dispatcher = mock(RequestDispatcher.class);

    public final Map<String, Object> requestAttributes = new HashMap<>();
    public final Map<String, Object> sessionAttributes = new HashMap<>();
    private final Map<String, Object> contextAttributes = new HashMap<>();
    private final Map<String, String> parameters = new HashMap<>();
    /** The JSP path the servlet forwarded to, or null. */
    public String forwardedTo;

    /** Builds the mocks; the application counts as started (a blockchain is present). */
    public MockWeb() {
        lenient().when(config.getServletContext()).thenReturn(context);
        lenient().when(request.getContextPath()).thenReturn(CTX);
        lenient().when(request.getSession()).thenReturn(session);
        lenient().when(request.getSession(false)).thenAnswer(inv -> session);
        lenient().when(request.getParameter(anyString())).thenAnswer(inv -> parameters.get(inv.<String>getArgument(0)));
        lenient().when(request.getAttribute(anyString()))
                .thenAnswer(inv -> requestAttributes.get(inv.<String>getArgument(0)));
        lenient().doAnswer(inv -> requestAttributes.put(inv.getArgument(0), inv.getArgument(1)))
                .when(request).setAttribute(anyString(), org.mockito.ArgumentMatchers.any());
        lenient().when(request.getRequestDispatcher(anyString())).thenAnswer(inv -> {
            forwardedTo = inv.getArgument(0);
            return dispatcher;
        });
        lenient().when(session.getAttribute(anyString()))
                .thenAnswer(inv -> sessionAttributes.get(inv.<String>getArgument(0)));
        lenient().doAnswer(inv -> sessionAttributes.put(inv.getArgument(0), inv.getArgument(1)))
                .when(session).setAttribute(anyString(), org.mockito.ArgumentMatchers.any());
        lenient().doAnswer(inv -> sessionAttributes.remove(inv.<String>getArgument(0)))
                .when(session).removeAttribute(anyString());
        lenient().when(context.getAttribute(anyString()))
                .thenAnswer(inv -> contextAttributes.get(inv.<String>getArgument(0)));
        contextAttributes.put(AppConstants.CTX_BLOCKCHAIN, new Blockchain(1));
        doAnswer(inv -> null).when(session).invalidate();
    }

    /**
     * Sets a request parameter.
     *
     * @param name  parameter name
     * @param value parameter value
     * @return this, for chaining
     */
    public MockWeb param(String name, String value) {
        parameters.put(name, value);
        return this;
    }

    /** Simulates a failed start-up (e.g. MySQL down): no blockchain, an error message. */
    public void notStarted() {
        contextAttributes.remove(AppConstants.CTX_BLOCKCHAIN);
        contextAttributes.put(AppConstants.CTX_STARTUP_ERROR, "Cannot connect to MySQL");
    }

    /**
     * Initialises a servlet with the mocked config / context.
     *
     * @param servlet the servlet under test
     * @param <T>     servlet type
     * @return the same servlet
     */
    public <T extends HttpServlet> T init(T servlet) {
        try {
            servlet.init(config);
        } catch (ServletException e) {
            throw new IllegalStateException(e);
        }
        return servlet;
    }

    /** @return the flash message stored in the session, or null */
    public Object flash() {
        return sessionAttributes.get(AppConstants.SESSION_FLASH);
    }

    /** @return the flash style stored in the session, or null */
    public Object flashType() {
        return sessionAttributes.get(AppConstants.SESSION_FLASH_TYPE);
    }
}
