package com.meditrace.servlet;

import com.meditrace.exception.DataAccessException;
import com.meditrace.model.Batch;
import com.meditrace.model.PackLabel;
import com.meditrace.service.BatchService;
import com.meditrace.util.QrCodeUtil;
import com.meditrace.util.ValidationUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Printable QR labels for one batch: {@code GET /manufacturer/labels?batch=B1023}
 * (manufacturers only, via AuthFilter; only the batch's own manufacturer sees it).
 *
 * <p>Each label's QR code encodes the public verify URL of one pack, e.g.
 * {@code http://localhost:8080/meditrace/verify?code=MT-B1023-7F3A9C}, so scanning it with a
 * phone camera opens the verification result directly. The base URL comes from the
 * {@code meditrace.publicBaseUrl} context parameter in {@code web.xml} (set it to the
 * laptop's LAN address to scan with a real phone during a demo).
 */
@WebServlet(name = "LabelServlet", urlPatterns = "/manufacturer/labels")
public class LabelServlet extends BaseServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOG = Logger.getLogger(LabelServlet.class.getName());

    /** Name of the web.xml context parameter holding the public base URL. */
    static final String BASE_URL_PARAM = "meditrace.publicBaseUrl";
    /** Used when web.xml does not set the parameter. */
    static final String DEFAULT_BASE_URL = "http://localhost:8080/meditrace";

    /**
     * Shows the label sheet for a batch.
     *
     * @param req  request with parameter {@code batch}
     * @param resp response
     * @throws ServletException if forwarding fails
     * @throws IOException      if writing fails
     */
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (rejectIfNotStarted(req, resp)) {
            return;
        }
        String batchNo = ValidationUtil.normalisePackCode(req.getParameter("batch"));
        try {
            Optional<Batch> batch = createService().findOwnBatch(currentUser(req), batchNo);
            if (batch.isEmpty()) {
                showError(req, resp, HttpServletResponse.SC_NOT_FOUND, "Batch not found",
                        "You have no batch numbered " + batchNo + ".");
                return;
            }
            List<String> codes = new ArrayList<>(batch.get().getPackCodes());
            codes.sort(null);
            String base = baseUrl();
            List<PackLabel> labels = new ArrayList<>();
            for (String code : codes) {
                String url = base + "/verify?code=" + URLEncoder.encode(code, StandardCharsets.UTF_8);
                labels.add(new PackLabel(code, url, QrCodeUtil.toSvg(url, code)));
            }
            req.setAttribute("user", currentUser(req));
            req.setAttribute("batch", batch.get());
            req.setAttribute("labels", labels);
            req.setAttribute("baseUrl", base);
            forward(req, resp, "labels.jsp");
        } catch (DataAccessException e) {
            LOG.log(Level.SEVERE, "Could not load labels for " + batchNo, e);
            showError(req, resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Database error",
                    "The labels could not be loaded.");
        }
    }

    /**
     * The public address the QR codes point to, without a trailing slash.
     *
     * @return the configured base URL, or {@value #DEFAULT_BASE_URL}
     */
    String baseUrl() {
        String configured = getServletContext().getInitParameter(BASE_URL_PARAM);
        String base = ValidationUtil.isBlank(configured) ? DEFAULT_BASE_URL : configured.trim();
        return base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
    }

    /**
     * Creates the service for one request. Tests override this to supply a mock.
     *
     * @return a BatchService
     */
    protected BatchService createService() {
        return new BatchService(miner());
    }
}
