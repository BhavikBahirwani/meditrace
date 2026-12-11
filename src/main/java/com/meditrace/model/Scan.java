package com.meditrace.model;

import com.meditrace.util.DateUtil;

import java.time.LocalDateTime;

/**
 * Audit log of one customer verification (one row of {@code scans}).
 * Unknown codes are logged too (packId null) - repeated scans of unknown codes from one
 * area are an early counterfeit signal.
 */
public class Scan {

    private long scanId;
    private String packCode;
    private Long packId;
    private VerificationStatus result;
    private String city;
    private String ipAddress;
    private String userAgent;
    private LocalDateTime scannedAt;

    /**
     * Creates an empty scan (filled in by the DAO row mapper).
     */
    public Scan() {
    }

    /**
     * Creates a scan log entry.
     *
     * @param packCode  code as entered
     * @param packId    matching pack, or null if unknown
     * @param result    verification outcome
     * @param ipAddress client address
     * @param userAgent browser string
     */
    public Scan(String packCode, Long packId, VerificationStatus result, String ipAddress, String userAgent) {
        this.packCode = packCode;
        this.packId = packId;
        this.result = result;
        this.ipAddress = ipAddress;
        this.userAgent = userAgent;
    }

    /** Returns the scanned at text. */
    public String getScannedAtText() {
        return DateUtil.formatDateTime(scannedAt);
    }

    // ---------------------------------------------------------------- getters / setters

    /** Returns the scan id. */
    public long getScanId() {
        return scanId;
    }

    /**
     * Sets the scan id.
     *
     * @param scanId the new scan id
     */
    public void setScanId(long scanId) {
        this.scanId = scanId;
    }

    /** Returns the pack code. */
    public String getPackCode() {
        return packCode;
    }

    /**
     * Sets the pack code.
     *
     * @param packCode the new pack code
     */
    public void setPackCode(String packCode) {
        this.packCode = packCode;
    }

    /** Returns the pack id. */
    public Long getPackId() {
        return packId;
    }

    /**
     * Sets the pack id.
     *
     * @param packId the new pack id
     */
    public void setPackId(Long packId) {
        this.packId = packId;
    }

    /** Returns the result. */
    public VerificationStatus getResult() {
        return result;
    }

    /**
     * Sets the result.
     *
     * @param result the new result
     */
    public void setResult(VerificationStatus result) {
        this.result = result;
    }

    /** Returns the city. */
    public String getCity() {
        return city;
    }

    /**
     * Sets the city.
     *
     * @param city the new city
     */
    public void setCity(String city) {
        this.city = city;
    }

    /** Returns the ip address. */
    public String getIpAddress() {
        return ipAddress;
    }

    /**
     * Sets the ip address.
     *
     * @param ipAddress the new ip address
     */
    public void setIpAddress(String ipAddress) {
        this.ipAddress = ipAddress;
    }

    /** Returns the user agent. */
    public String getUserAgent() {
        return userAgent;
    }

    /**
     * Sets the user agent.
     *
     * @param userAgent the new user agent
     */
    public void setUserAgent(String userAgent) {
        this.userAgent = userAgent;
    }

    /** Returns the scanned at. */
    public LocalDateTime getScannedAt() {
        return scannedAt;
    }

    /**
     * Sets the scanned at.
     *
     * @param scannedAt the new scanned at
     */
    public void setScannedAt(LocalDateTime scannedAt) {
        this.scannedAt = scannedAt;
    }
}
