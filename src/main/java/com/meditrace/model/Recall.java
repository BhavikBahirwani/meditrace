package com.meditrace.model;

import com.meditrace.util.DateUtil;

import java.time.LocalDate;

/**
 * A batch withdrawn from the market (one row of {@code recalls}). Classes follow the usual
 * regulator convention: Class I = serious health risk, Class III = unlikely to cause harm.
 */
public class Recall {

    /** Matches the {@code recalls.severity} ENUM. */
    public enum Severity { CLASS_I, CLASS_II, CLASS_III }

    private long recallId;
    private long batchId;
    private long issuedBy;
    private String reason;
    private Severity severity;
    private LocalDate recallDate;
    private boolean active = true;

    /** Returns the recall date text. */
    public String getRecallDateText() {
        return DateUtil.formatDate(recallDate);
    }

    /** e.g. "Class II" */
    public String getSeverityText() {
        return severity == null ? "" : "Class " + severity.name().substring("CLASS_".length());
    }

    // ---------------------------------------------------------------- getters / setters

    /** Returns the recall id. */
    public long getRecallId() {
        return recallId;
    }

    /**
     * Sets the recall id.
     *
     * @param recallId the new recall id
     */
    public void setRecallId(long recallId) {
        this.recallId = recallId;
    }

    /** Returns the batch id. */
    public long getBatchId() {
        return batchId;
    }

    /**
     * Sets the batch id.
     *
     * @param batchId the new batch id
     */
    public void setBatchId(long batchId) {
        this.batchId = batchId;
    }

    /** Returns the issued by. */
    public long getIssuedBy() {
        return issuedBy;
    }

    /**
     * Sets the issued by.
     *
     * @param issuedBy the new issued by
     */
    public void setIssuedBy(long issuedBy) {
        this.issuedBy = issuedBy;
    }

    /** Returns the reason. */
    public String getReason() {
        return reason;
    }

    /**
     * Sets the reason.
     *
     * @param reason the new reason
     */
    public void setReason(String reason) {
        this.reason = reason;
    }

    /** Returns the severity. */
    public Severity getSeverity() {
        return severity;
    }

    /**
     * Sets the severity.
     *
     * @param severity the new severity
     */
    public void setSeverity(Severity severity) {
        this.severity = severity;
    }

    /** Returns the recall date. */
    public LocalDate getRecallDate() {
        return recallDate;
    }

    /**
     * Sets the recall date.
     *
     * @param recallDate the new recall date
     */
    public void setRecallDate(LocalDate recallDate) {
        this.recallDate = recallDate;
    }

    /** Returns whether active. */
    public boolean isActive() {
        return active;
    }

    /**
     * Sets the active.
     *
     * @param active the new active
     */
    public void setActive(boolean active) {
        this.active = active;
    }
}
