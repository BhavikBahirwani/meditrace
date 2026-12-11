package com.meditrace.servlet;

import com.meditrace.exception.DataAccessException;
import com.meditrace.exception.MediTraceException;
import com.meditrace.exception.UnauthorizedException;
import com.meditrace.model.Report;
import com.meditrace.model.Scan;
import com.meditrace.model.User;
import com.meditrace.service.ReportService;
import com.meditrace.util.AppConstants;
import com.meditrace.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * "Report fake" complaints.
 *
 * <p>Public side, no login ({@code /report}):
 * <ul>
 *   <li>{@code POST /report} - the form on a Tampered / Possible fake / Not found result page
 *       (fields {@code scanId}, {@code name}, {@code phone}, {@code city}, {@code description}).
 *       On success: Post/Redirect/Get to the thank-you page with the reference number. On a
 *       validation problem the form is shown again with the customer's input and the message.</li>
 *   <li>{@code GET /report} - the thank-you page once after a report, otherwise the form for
 *       {@code ?scan=<id>}.</li>
 * </ul>
 * A hidden "website" field traps spam bots: a filled-in value is silently dropped.
 *
 * <p>Manufacturer side ({@code POST /manufacturer/reports}, behind AuthFilter): fields
 * {@code reportId} and {@code status} (INVESTIGATING or CLOSED) move a report along its workflow.
 */
@WebServlet(name = "ReportServlet", urlPatterns = {ReportServlet.PUBLIC_PATH, ReportServlet.MANUFACTURER_PATH})
public class ReportServlet extends BaseServlet {

    /** Public form and thank-you page. */
    static final String PUBLIC_PATH = "/report";
    /** Manufacturer status updates. */
    static final String MANUFACTURER_PATH = "/manufacturer/reports";
    /** Spam-trap field name. */
    static final String HONEYPOT = "website";

    private static final long serialVersionUID = 1L;
    private static final Logger LOG = Logger.getLogger(ReportServlet.class.getName());

    /**
     * Shows the thank-you page or the standalone report form.
     *
     * @param req  the request
     * @param resp the response
     * @throws ServletException if forwarding fails
     * @throws IOException      if writing the response fails
     */
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (MANUFACTURER_PATH.equals(req.getServletPath())) {
            redirect(req, resp, "/manufacturer/dashboard#reports");
            return;
        }
        HttpSession session = req.getSession(false);
        Object thanks = session == null ? null : session.getAttribute(AppConstants.SESSION_REPORT_THANKS);
        if (thanks != null) {
            session.removeAttribute(AppConstants.SESSION_REPORT_THANKS);
            req.setAttribute("report", thanks);
            forward(req, resp, "report.jsp");
            return;
        }
        Long scanId = parseId(req.getParameter("scan"));
        if (scanId == null) {
            redirect(req, resp, "/");
            return;
        }
        if (rejectIfNotStarted(req, resp)) {
            return;
        }
        try {
            Optional<Scan> scan = createService().findReportableScan(scanId);
            if (scan.isEmpty()) {
                showError(req, resp, HttpServletResponse.SC_NOT_FOUND, "Nothing to report",
                        "This check was genuine, does not exist, or has already been reported.");
                return;
            }
            req.setAttribute("scanId", scanId);
            req.setAttribute("packCode", scan.get().getPackCode());
            forward(req, resp, "report.jsp");
        } catch (DataAccessException e) {
            LOG.log(Level.SEVERE, "Could not load scan " + scanId + " for a report", e);
            showError(req, resp, 500, "Database error", "The report form could not be loaded. Please try again.");
        }
    }

    /**
     * Saves a customer report, or updates a report's status for a manufacturer.
     *
     * @param req  the form post
     * @param resp the response
     * @throws ServletException if forwarding fails
     * @throws IOException      if writing the response fails
     */
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (rejectIfNotStarted(req, resp)) {
            return;
        }
        if (MANUFACTURER_PATH.equals(req.getServletPath())) {
            updateStatus(req, resp);
        } else {
            submit(req, resp);
        }
    }

    /** Public form post: validate, save, redirect to the thank-you page. */
    private void submit(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        Long scanId = parseId(req.getParameter("scanId"));
        if (scanId == null) {
            redirect(req, resp, "/");
            return;
        }
        if (!ValidationUtil.isBlank(req.getParameter(HONEYPOT))) {
            LOG.info("Dropped a report with the spam-trap field filled in (scan " + scanId + ")");
            Report ignored = new Report();
            ignored.setPackCode(ValidationUtil.normalisePackCode(req.getParameter("packCode")));
            req.getSession().setAttribute(AppConstants.SESSION_REPORT_THANKS, ignored);
            redirect(req, resp, PUBLIC_PATH);
            return;
        }
        try {
            Report report = createService().submit(scanId, req.getParameter("name"), req.getParameter("phone"),
                    req.getParameter("city"), req.getParameter("description"));
            LOG.info("Customer report #" + report.getReportId() + " filed for " + report.getPackCode());
            req.getSession().setAttribute(AppConstants.SESSION_REPORT_THANKS, report);
            redirect(req, resp, PUBLIC_PATH);
        } catch (DataAccessException e) {
            LOG.log(Level.SEVERE, "Could not save report for scan " + scanId, e);
            showError(req, resp, 500, "Report not saved",
                    "The database could not save your report. Please try again in a moment.");
        } catch (MediTraceException e) {          // validation: show the form again with the input
            req.setAttribute("error", e.getMessage());
            req.setAttribute("scanId", scanId);
            req.setAttribute("packCode", ValidationUtil.normalisePackCode(req.getParameter("packCode")));
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            forward(req, resp, "report.jsp");
        }
    }

    /** Manufacturer post: move a report to INVESTIGATING or CLOSED. */
    private void updateStatus(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User user = currentUser(req);
        Long reportId = parseId(req.getParameter("reportId"));
        try {
            if (reportId == null) {
                throw new MediTraceException("No report was chosen.");
            }
            Report report = createService().updateStatus(user, reportId, req.getParameter("status"));
            setFlash(req, "Report #" + reportId + " is now "
                    + (report.isOpen() ? "being investigated." : "closed."), AppConstants.FLASH_OK);
        } catch (UnauthorizedException e) {
            showError(req, resp, HttpServletResponse.SC_FORBIDDEN, "Not allowed", e.getMessage());
            return;
        } catch (DataAccessException e) {
            LOG.log(Level.SEVERE, "Could not update report " + reportId, e);
            setFlash(req, "The database could not save this change. Please try again.", AppConstants.FLASH_ERROR);
        } catch (MediTraceException e) {
            setFlash(req, e.getMessage(), AppConstants.FLASH_ERROR);
        }
        redirect(req, resp, "/manufacturer/dashboard#reports");
    }

    /**
     * Creates the service for one request. Tests override this to supply a mock.
     *
     * @return a ReportService on the application's database
     */
    protected ReportService createService() {
        return new ReportService();
    }

    /** Parses a positive id, or returns null. */
    private static Long parseId(String value) {
        if (value == null) {
            return null;
        }
        try {
            long id = Long.parseLong(value.trim());
            return id > 0 ? id : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
