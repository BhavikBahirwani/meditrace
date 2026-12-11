package com.meditrace.util;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.util.EnumMap;
import java.util.Map;

/**
 * Turns text (a pack's verify URL) into a QR code using ZXing.
 *
 * <p>The code is returned as an inline <b>SVG</b>: one {@code <path>} with a 1x1 square per
 * dark module. SVG stays sharp at any print size, needs no image files or extra servlet,
 * and can be embedded directly in the labels page.
 */
public final class QrCodeUtil {

    /** Quiet zone (white border) in modules; the QR standard asks for at least 4. */
    static final int QUIET_ZONE = 4;

    private QrCodeUtil() {
        // no instances
    }

    /**
     * Encodes text as a QR matrix with medium (15%) error correction, which survives small
     * scratches on a printed label.
     *
     * @param text the content, e.g. {@code http://localhost:8080/meditrace/verify?code=MT-B1023-7F3A9C}
     * @return the module matrix including the quiet zone
     * @throws IllegalArgumentException if the text is empty or too long for a QR code
     */
    public static BitMatrix encode(String text) {
        if (text == null || text.isEmpty()) {
            throw new IllegalArgumentException("QR text must not be empty");
        }
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
        hints.put(EncodeHintType.MARGIN, QUIET_ZONE);
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        try {
            // Size 0 = "natural" size: one matrix cell per QR module.
            return new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, hints);
        } catch (WriterException e) {
            throw new IllegalArgumentException("Cannot encode as QR: " + e.getMessage(), e);
        }
    }

    /**
     * Renders text as a self-contained, scalable SVG QR code.
     *
     * @param text  the content to encode
     * @param title accessible label (e.g. the pack code), XML-escaped here
     * @return SVG markup: one {@code svg} element with a single path
     */
    public static String toSvg(String text, String title) {
        BitMatrix m = encode(text);
        StringBuilder path = new StringBuilder();
        for (int y = 0; y < m.getHeight(); y++) {
            for (int x = 0; x < m.getWidth(); x++) {
                if (m.get(x, y)) {
                    path.append('M').append(x).append(' ').append(y).append("h1v1h-1z");
                }
            }
        }
        return "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 " + m.getWidth() + " " + m.getHeight()
                + "\" shape-rendering=\"crispEdges\" role=\"img\" aria-label=\"QR code " + escapeXml(title) + "\">"
                + "<rect width=\"100%\" height=\"100%\" fill=\"#fff\"/>"
                + "<path fill=\"#000\" d=\"" + path + "\"/></svg>";
    }

    /** Minimal XML escaping for attribute values. */
    static String escapeXml(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
