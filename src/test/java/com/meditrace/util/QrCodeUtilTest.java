package com.meditrace.util;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link QrCodeUtil}: the generated QR code really decodes back to the verify URL.
 */
class QrCodeUtilTest {

    private static final String URL = "http://localhost:8080/meditrace/verify?code=MT-B1023-7F3A9C";

    @Test
    @DisplayName("an encoded verify URL decodes back to exactly the same URL (ZXing reader)")
    void roundTrip() throws Exception {
        BitMatrix m = QrCodeUtil.encode(URL);
        int scale = 4;
        int w = m.getWidth() * scale;
        int h = m.getHeight() * scale;
        int[] pixels = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                pixels[y * w + x] = m.get(x / scale, y / scale) ? 0xFF000000 : 0xFFFFFFFF;
            }
        }
        BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(w, h, pixels)));
        assertEquals(URL, new QRCodeReader().decode(bitmap).getText());
    }

    @Test
    @DisplayName("the matrix has the 4-module quiet zone around it")
    void quietZone() {
        BitMatrix m = QrCodeUtil.encode(URL);
        for (int i = 0; i < m.getWidth(); i++) {
            assertFalse(m.get(i, 0));
            assertFalse(m.get(0, i));
        }
        assertTrue(m.get(QrCodeUtil.QUIET_ZONE, QrCodeUtil.QUIET_ZONE), "finder pattern corner is dark");
    }

    @Test
    @DisplayName("SVG output is scalable, accessible and escapes its label")
    void svg() {
        String svg = QrCodeUtil.toSvg(URL, "MT-B1023-7F3A9C\"<x>");
        assertTrue(svg.startsWith("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 "));
        assertTrue(svg.contains("aria-label=\"QR code MT-B1023-7F3A9C&quot;&lt;x&gt;\""));
        assertTrue(svg.contains("h1v1h-1z"));
        assertEquals("", QrCodeUtil.escapeXml(null));
    }

    @Test
    @DisplayName("empty text is rejected")
    void empty() {
        assertThrows(IllegalArgumentException.class, () -> QrCodeUtil.encode(""));
        assertThrows(IllegalArgumentException.class, () -> QrCodeUtil.encode(null));
    }
}
