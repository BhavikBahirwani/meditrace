package com.meditrace.servlet;

import com.meditrace.exception.AuthenticationException;
import com.meditrace.exception.DataAccessException;
import com.meditrace.exception.MediTraceException;
import com.meditrace.exception.UnauthorizedException;
import com.meditrace.model.Pack;
import com.meditrace.model.Transaction;
import com.meditrace.model.User;
import com.meditrace.model.VerificationResult;
import com.meditrace.model.VerificationStatus;
import com.meditrace.service.AuthService;
import com.meditrace.service.HandoverService;
import com.meditrace.service.VerificationService;
import com.meditrace.testsupport.MockWeb;
import com.meditrace.testsupport.TestData;
import com.meditrace.util.AppConstants;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Servlet tests with mocked {@code HttpServletRequest} / {@code HttpServletResponse}: they
 * check redirects (Post/Redirect/Get), HTTP status codes, forwarded JSPs and flash messages,
 * with the services replaced by Mockito mocks.
 */
class ServletTest {

    private MockWeb web;

    @BeforeEach
    void setUp() {
        web = new MockWeb();
    }

    // ================================================================== login

    @Nested
    @DisplayName("LoginServlet")
    class Login {

        private final AuthService auth = mock(AuthService.class);
        private LoginServlet servlet;

        @BeforeEach
        void setUp() {
            servlet = web.init(new LoginServlet(auth));
            web.param("username", "sharmamed").param("password", "demo1234");
        }

        @Test
        @DisplayName("GET shows the form, keeping only a safe local 'next'")
        void getShowsForm() throws Exception {
            web.param("next", "https://evil.example/phish");
            servlet.doGet(web.request, web.response);
            assertEquals("/WEB-INF/jsp/login.jsp", web.forwardedTo);
            assertNull(web.requestAttributes.get("next"));
        }

        @Test
        @DisplayName("GET when already signed in goes straight to the dashboard")
        void getWhenLoggedIn() throws Exception {
            web.sessionAttributes.put(AppConstants.SESSION_USER, TestData.pharmacy());
            servlet.doGet(web.request, web.response);
            verify(web.response).sendRedirect("/meditrace/pharmacy/dashboard");
        }

        @Test
        @DisplayName("valid login: new session id, user in session, redirect to the role dashboard")
        void loginSuccess() throws Exception {
            User sharma = TestData.pharmacy();
            when(auth.login("sharmamed", "demo1234")).thenReturn(sharma);
            servlet.doPost(web.request, web.response);
            verify(web.request).changeSessionId();
            assertSame(sharma, web.sessionAttributes.get(AppConstants.SESSION_USER));
            verify(web.response).sendRedirect("/meditrace/pharmacy/dashboard");
        }

        @Test
        @DisplayName("'next' is honoured only inside the user's own area")
        void nextRedirect() throws Exception {
            when(auth.login(anyString(), anyString())).thenReturn(TestData.pharmacy());
            web.param("next", "/pharmacy/dashboard#sell");
            servlet.doPost(web.request, web.response);
            verify(web.response).sendRedirect("/meditrace/pharmacy/dashboard#sell");

            MockWeb other = new MockWeb();
            LoginServlet second = other.init(new LoginServlet(auth));
            other.param("username", "x").param("password", "y").param("next", "/manufacturer/dashboard");
            second.doPost(other.request, other.response);
            verify(other.response).sendRedirect("/meditrace/pharmacy/dashboard");
        }

        @Test
        @DisplayName("wrong password: 401, form shown again with the error")
        void loginFailure() throws Exception {
            when(auth.login(anyString(), anyString()))
                    .thenThrow(new AuthenticationException("Incorrect username or password."));
            servlet.doPost(web.request, web.response);
            verify(web.response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            assertEquals("/WEB-INF/jsp/login.jsp", web.forwardedTo);
            assertEquals("Incorrect username or password.", web.requestAttributes.get("error"));
            assertEquals("sharmamed", web.requestAttributes.get("username"));
            verify(web.request, never()).changeSessionId();
        }

        @Test
        @DisplayName("database down: 500 error page; app not started: 503")
        void errors() throws Exception {
            when(auth.login(anyString(), anyString())).thenThrow(new DataAccessException("down"));
            servlet.doPost(web.request, web.response);
            verify(web.response).setStatus(500);
            assertEquals("/WEB-INF/jsp/error.jsp", web.forwardedTo);

            MockWeb down = new MockWeb();
            down.notStarted();
            down.init(new LoginServlet(auth)).doPost(down.request, down.response);
            verify(down.response).setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        }
    }

    // ================================================================== verify

    @Nested
    @DisplayName("VerifyServlet")
    class Verify {

        private final VerificationService service = mock(VerificationService.class);
        private VerifyServlet servlet;

        @BeforeEach
        void setUp() {
            servlet = web.init(new VerifyServlet() {
                @Override
                protected VerificationService createService() {
                    return service;
                }
            });
        }

        @Test
        @DisplayName("no code: back to the home page")
        void blankCode() throws Exception {
            web.param("code", "  ");
            servlet.doGet(web.request, web.response);
            verify(web.response).sendRedirect("/meditrace/");
        }

        @Test
        @DisplayName("a code: result forwarded to verify.jsp and never cached")
        void showsResult() throws Exception {
            VerificationResult result = new VerificationResult("MT-B1023-7F3A9C", VerificationStatus.GENUINE);
            when(web.request.getRemoteAddr()).thenReturn("10.0.0.7");
            when(service.verify(eq("MT-B1023-7F3A9C"), eq("10.0.0.7"), any())).thenReturn(result);
            web.param("code", "MT-B1023-7F3A9C");

            servlet.doGet(web.request, web.response);
            assertSame(result, web.requestAttributes.get("result"));
            verify(web.response).setHeader("Cache-Control", "no-store");
            assertEquals("/WEB-INF/jsp/verify.jsp", web.forwardedTo);
        }

        @Test
        @DisplayName("database error: 500; not started: 503")
        void errors() throws Exception {
            web.param("code", "MT-B1023-7F3A9C");
            when(service.verify(anyString(), any(), any())).thenThrow(new DataAccessException("down"));
            servlet.doGet(web.request, web.response);
            verify(web.response).setStatus(500);

            MockWeb down = new MockWeb();
            down.notStarted();
            down.param("code", "MT-B1023-7F3A9C");
            down.init(new VerifyServlet()).doGet(down.request, down.response);
            verify(down.response).setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        }
    }

    // ================================================================== handover

    @Nested
    @DisplayName("HandoverServlet")
    class Handover {

        private final HandoverService service = mock(HandoverService.class);
        private HandoverServlet servlet;
        private final User abc = TestData.distributor();

        @BeforeEach
        void setUp() {
            servlet = web.init(new HandoverServlet() {
                @Override
                protected HandoverService createService() {
                    return service;
                }
            });
            web.sessionAttributes.put(AppConstants.SESSION_USER, abc);
        }

        @Test
        @DisplayName("ship: green flash and redirect back to the form (PRG)")
        void ship() throws Exception {
            Transaction tx = new Transaction();
            tx.setTxId(42);
            tx.setQuantity(3);
            when(service.ship(abc, "B1023", 3L, 3, "Van 7")).thenReturn(tx);
            web.param("action", "ship").param("batchNo", "B1023").param("receiverId", "3")
                    .param("quantity", "3").param("remarks", "Van 7");

            servlet.doPost(web.request, web.response);
            verify(web.response).sendRedirect("/meditrace/distributor/dashboard#ship");
            assertEquals(AppConstants.FLASH_OK, web.flashType());
            assertTrue(web.flash().toString().startsWith("Shipped 3 packs (consignment #42)"));
        }

        @Test
        @DisplayName("ship with a bad quantity: red flash, service not called")
        void badNumber() throws Exception {
            web.param("action", "ship").param("batchNo", "B1023").param("receiverId", "3").param("quantity", "lots");
            servlet.doPost(web.request, web.response);
            assertEquals("Quantity must be a whole number.", web.flash());
            assertEquals(AppConstants.FLASH_ERROR, web.flashType());
            verify(service, never()).ship(any(), any(), anyLong(), anyInt(), any());
        }

        @Test
        @DisplayName("business rule broken: red flash with the service's message")
        void validationError() throws Exception {
            when(service.ship(any(), any(), anyLong(), anyInt(), any()))
                    .thenThrow(new MediTraceException("You hold only 2 packs of batch B1023 in stock."));
            web.param("action", "ship").param("batchNo", "B1023").param("receiverId", "3").param("quantity", "9");
            servlet.doPost(web.request, web.response);
            assertEquals("You hold only 2 packs of batch B1023 in stock.", web.flash());
            verify(web.response).sendRedirect("/meditrace/distributor/dashboard#ship");
        }

        @Test
        @DisplayName("role or holder violation: HTTP 403 error page, no redirect")
        void forbidden() throws Exception {
            when(service.receive(abc, 9L)).thenThrow(new UnauthorizedException("Consignment #9 was not shipped to you."));
            web.param("action", "receive").param("txId", "9");
            servlet.doPost(web.request, web.response);
            verify(web.response).setStatus(HttpServletResponse.SC_FORBIDDEN);
            assertEquals("/WEB-INF/jsp/error.jsp", web.forwardedTo);
            verify(web.response, never()).sendRedirect(anyString());
        }

        @Test
        @DisplayName("receive and sell report what happened")
        void receiveAndSell() throws Exception {
            when(service.receive(abc, 9L)).thenReturn(4);
            web.param("action", "receive").param("txId", "9");
            servlet.doPost(web.request, web.response);
            assertEquals("Consignment #9 received: 4 packs added to your stock.", web.flash());

            Pack sold = new Pack("MT-B1023-7F3A9C", 1, 3L);
            sold.setSoldCity("Noida");
            when(service.sell(abc, "MT-B1023-7F3A9C", "Noida")).thenReturn(sold);
            web.param("action", "sell").param("packCode", "MT-B1023-7F3A9C").param("city", "Noida");
            servlet.doPost(web.request, web.response);
            assertTrue(web.flash().toString().contains("marked sold in Noida"));
            verify(web.response).sendRedirect("/meditrace/distributor/dashboard#sell");
        }

        @Test
        @DisplayName("database failure and unknown actions give a red flash")
        void failures() throws Exception {
            when(service.receive(any(), anyLong())).thenThrow(new DataAccessException("deadlock"));
            web.param("action", "receive").param("txId", "9");
            servlet.doPost(web.request, web.response);
            assertTrue(web.flash().toString().contains("nothing was stored"));

            web.param("action", "teleport");
            servlet.doPost(web.request, web.response);
            assertEquals("Unknown action.", web.flash());
            assertEquals(AppConstants.FLASH_ERROR, web.flashType());
        }

        @Test
        @DisplayName("GET has no page: redirect to the dashboard")
        void get() throws Exception {
            servlet.doGet(web.request, web.response);
            verify(web.response).sendRedirect("/meditrace/distributor/dashboard");
        }
    }
}
