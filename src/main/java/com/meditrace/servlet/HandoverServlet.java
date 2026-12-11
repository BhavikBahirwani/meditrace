package com.meditrace.servlet;

import com.meditrace.exception.DataAccessException;
import com.meditrace.exception.MediTraceException;
import com.meditrace.exception.UnauthorizedException;
import com.meditrace.model.Pack;
import com.meditrace.model.Transaction;
import com.meditrace.model.User;
import com.meditrace.service.HandoverService;
import com.meditrace.util.AppConstants;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Custody actions posted from the dashboards (protected by AuthFilter: each URL lives inside
 * its own role's area). The form field {@code action} selects what happens:
 * <ul>
 *   <li>{@code ship} - manufacturer or distributor sends packs of a batch to the next role
 *       (fields {@code batchNo}, {@code receiverId}, {@code quantity}, {@code remarks});</li>
 *   <li>{@code receive} - distributor or pharmacy confirms a consignment ({@code txId});</li>
 *   <li>{@code sell} - pharmacy marks one pack sold ({@code packCode}, {@code city}).</li>
 * </ul>
 * Post/Redirect/Get: every outcome ends in a redirect back to the dashboard with a green
 * (done) or red (rejected) flash message, so refreshing the page never repeats a handover.
 * A request that breaks the role / ownership rules gets HTTP 403.
 */
@WebServlet(name = "HandoverServlet",
        urlPatterns = {"/manufacturer/handover", "/distributor/handover", "/pharmacy/handover"})
public class HandoverServlet extends BaseServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOG = Logger.getLogger(HandoverServlet.class.getName());

    /**
     * There is no page at this URL; a GET simply returns to the dashboard.
     *
     * @param req  the request
     * @param resp the response
     * @throws IOException if the redirect fails
     */
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User user = currentUser(req);
        redirect(req, resp, user == null ? "/login" : user.getDashboardPath());
    }

    /**
     * Performs one custody action and redirects back to the dashboard.
     *
     * @param req  the form post
     * @param resp the response
     * @throws ServletException if forwarding to the error page fails
     * @throws IOException      if writing the response fails
     */
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (rejectIfNotStarted(req, resp)) {
            return;
        }
        User user = currentUser(req);
        String action = req.getParameter("action");
        String anchor = "";
        try {
            HandoverService service = createService();
            switch (action == null ? "" : action) {
                case "ship" -> {
                    anchor = "#ship";
                    int quantity = parseInt(req.getParameter("quantity"), "Quantity");
                    long receiverId = parseLong(req.getParameter("receiverId"), "Receiver");
                    Transaction tx = service.ship(user, req.getParameter("batchNo"), receiverId, quantity,
                            req.getParameter("remarks"));
                    setFlash(req, "Shipped " + tx.getQuantity() + " pack" + (tx.getQuantity() == 1 ? "" : "s")
                            + " (consignment #" + tx.getTxId() + "). The handover is being sealed on the blockchain "
                            + "and waits for the receiver to confirm.", AppConstants.FLASH_OK);
                }
                case "receive" -> {
                    anchor = "#incoming";
                    long txId = parseLong(req.getParameter("txId"), "Consignment");
                    int packs = service.receive(user, txId);
                    setFlash(req, "Consignment #" + txId + " received: " + packs + " pack"
                            + (packs == 1 ? "" : "s") + " added to your stock.", AppConstants.FLASH_OK);
                }
                case "sell" -> {
                    anchor = "#sell";
                    Pack pack = service.sell(user, req.getParameter("packCode"), req.getParameter("city"));
                    setFlash(req, "Pack " + pack.getPackCode() + " marked sold in " + pack.getSoldCity()
                            + ". Any later scan of this code will warn the customer.", AppConstants.FLASH_OK);
                }
                default -> setFlash(req, "Unknown action.", AppConstants.FLASH_ERROR);
            }
        } catch (UnauthorizedException e) {
            showError(req, resp, HttpServletResponse.SC_FORBIDDEN, "Not allowed", e.getMessage());
            return;
        } catch (DataAccessException e) {
            LOG.log(Level.SEVERE, "Handover action '" + action + "' failed for " + user, e);
            setFlash(req, "The database could not save this change - nothing was stored. Please try again.",
                    AppConstants.FLASH_ERROR);
        } catch (MediTraceException e) {          // validation problem: the message is user-friendly
            setFlash(req, e.getMessage(), AppConstants.FLASH_ERROR);
        }
        redirect(req, resp, user.getDashboardPath() + anchor);
    }

    /**
     * Creates the service for one request. Tests override this to supply a mock.
     *
     * @return a HandoverService wired to the application's Miner
     */
    protected HandoverService createService() {
        return new HandoverService(miner());
    }

    /** Parses a whole number from a form field, with a friendly message. */
    private static int parseInt(String value, String field) throws MediTraceException {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException | NullPointerException e) {
            throw new MediTraceException(field + " must be a whole number.");
        }
    }

    /** Parses an id from a form field (select / hidden input), with a friendly message. */
    private static long parseLong(String value, String field) throws MediTraceException {
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException | NullPointerException e) {
            throw new MediTraceException(field + " was not chosen.");
        }
    }
}
