package com.meditrace.model;

import com.meditrace.util.DateUtil;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * A customer's "I think this is fake" complaint (one row of {@code reports}).
 * Customers file one from the "Report fake" form on a suspicious verify result; the
 * manufacturer whose batch the code claims to belong to sees it on their dashboard and
 * moves it from OPEN to INVESTIGATING to CLOSED. Serializable because the report just filed
 * is kept in the session for the thank-you page.
 */
public class Report implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Workflow state of a report. Matches the {@code reports.status} ENUM. */
    public enum Status { OPEN, INVESTIGATING, CLOSED }

    private long reportId;
    private String packCode;
    private Long scanId;
    private String reporterName;
    private String reporterPhone;
    private String city;
    private String description;
    private Status status = Status.OPEN;
    private LocalDateTime createdAt;
    /** Batch the code claims to belong to (filled by manufacturer queries only). */
    private String batchNo;
    /** Medicine of that batch (filled by manufacturer queries only). */
    private String productName;

    /** Returns the created at text. */
    public String getCreatedAtText() {
        return DateUtil.formatDateTime(createdAt);
    }

    // ---------------------------------------------------------------- getters / setters

    /** Returns the report id. */
    public long getReportId() {
        return reportId;
    }

    /**
     * Sets the report id.
     *
     * @param reportId the new report id
     */
    public void setReportId(long reportId) {
        this.reportId = reportId;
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

    /** Returns the scan id. */
    public Long getScanId() {
        return scanId;
    }

    /**
     * Sets the scan id.
     *
     * @param scanId the new scan id
     */
    public void setScanId(Long scanId) {
        this.scanId = scanId;
    }

    /** Returns the reporter name. */
    public String getReporterName() {
        return reporterName;
    }

    /**
     * Sets the reporter name.
     *
     * @param reporterName the new reporter name
     */
    public void setReporterName(String reporterName) {
        this.reporterName = reporterName;
    }

    /** Returns the reporter phone. */
    public String getReporterPhone() {
        return reporterPhone;
    }

    /**
     * Sets the reporter phone.
     *
     * @param reporterPhone the new reporter phone
     */
    public void setReporterPhone(String reporterPhone) {
        this.reporterPhone = reporterPhone;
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

    /** Returns the description. */
    public String getDescription() {
        return description;
    }

    /**
     * Sets the description.
     *
     * @param description the new description
     */
    public void setDescription(String description) {
        this.description = description;
    }

    /** Returns the status. */
    public Status getStatus() {
        return status;
    }

    /**
     * Sets the status.
     *
     * @param status the new status
     */
    public void setStatus(Status status) {
        this.status = status;
    }

    /** Returns the created at. */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * Sets the created at.
     *
     * @param createdAt the new created at
     */
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    /** Returns the batch number the reported code claims, if loaded. */
    public String getBatchNo() {
        return batchNo;
    }

    /**
     * Sets the batch number.
     *
     * @param batchNo the batch number
     */
    public void setBatchNo(String batchNo) {
        this.batchNo = batchNo;
    }

    /** Returns the medicine name of that batch, if loaded. */
    public String getProductName() {
        return productName;
    }

    /**
     * Sets the medicine name.
     *
     * @param productName the medicine name
     */
    public void setProductName(String productName) {
        this.productName = productName;
    }

    /** Whether the report still needs attention (OPEN or INVESTIGATING). */
    public boolean isOpen() {
        return status != Status.CLOSED;
    }
}
