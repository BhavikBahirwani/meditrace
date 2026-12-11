package com.meditrace.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Everything the verify page needs to render one scan result. Built by
 * {@code VerificationService}; read by {@code verify.jsp} through its getters.
 */
public class VerificationResult {

    private final String packCode;
    private VerificationStatus status;
    private String detail;
    private Pack pack;
    private Batch batch;
    private User manufacturer;
    private User currentHolder;
    private Recall recall;
    private long previousScans;
    private Long scanId;
    private final List<JourneyStep> journey = new ArrayList<>();

    /**
     * Creates a result with the status's default message.
     *
     * @param packCode normalised code that was checked
     * @param status   initial status
     */
    public VerificationResult(String packCode, VerificationStatus status) {
        this.packCode = packCode;
        this.status = status;
        this.detail = status.getDefaultMessage();
    }

    /**
     * Appends one step to the journey timeline.
     *
     * @param step the step
     */
    public void addStep(JourneyStep step) {
        journey.add(step);
    }

    // ---------------------------------------------------------------- getters / setters

    /** Returns the pack code. */
    public String getPackCode() {
        return packCode;
    }

    /** Returns the status. */
    public VerificationStatus getStatus() {
        return status;
    }

    /**
     * Sets the status.
     *
     * @param status the new status
     */
    public void setStatus(VerificationStatus status) {
        this.status = status;
    }

    /** Human explanation of the status (e.g. which record failed the tamper check). */
    public String getDetail() {
        return detail;
    }

    /**
     * Sets the detail.
     *
     * @param detail the new detail
     */
    public void setDetail(String detail) {
        this.detail = detail;
    }

    /** Returns the pack. */
    public Pack getPack() {
        return pack;
    }

    /**
     * Sets the pack.
     *
     * @param pack the new pack
     */
    public void setPack(Pack pack) {
        this.pack = pack;
    }

    /** Returns the batch. */
    public Batch getBatch() {
        return batch;
    }

    /**
     * Sets the batch.
     *
     * @param batch the new batch
     */
    public void setBatch(Batch batch) {
        this.batch = batch;
    }

    /** Returns the manufacturer. */
    public User getManufacturer() {
        return manufacturer;
    }

    /**
     * Sets the manufacturer.
     *
     * @param manufacturer the new manufacturer
     */
    public void setManufacturer(User manufacturer) {
        this.manufacturer = manufacturer;
    }

    /** Returns the current holder. */
    public User getCurrentHolder() {
        return currentHolder;
    }

    /**
     * Sets the current holder.
     *
     * @param currentHolder the new current holder
     */
    public void setCurrentHolder(User currentHolder) {
        this.currentHolder = currentHolder;
    }

    /** Returns the recall. */
    public Recall getRecall() {
        return recall;
    }

    /**
     * Sets the recall.
     *
     * @param recall the new recall
     */
    public void setRecall(Recall recall) {
        this.recall = recall;
    }

    /** Returns the previous scans. */
    public long getPreviousScans() {
        return previousScans;
    }

    /**
     * Sets the previous scans.
     *
     * @param previousScans the new previous scans
     */
    public void setPreviousScans(long previousScans) {
        this.previousScans = previousScans;
    }

    /** Returns the journey. */
    public List<JourneyStep> getJourney() {
        return Collections.unmodifiableList(journey);
    }

    /** Returns whether found. */
    public boolean isFound() {
        return status != VerificationStatus.NOT_FOUND;
    }

    /** Id of the {@code scans} row logged for this check, or null if logging failed. */
    public Long getScanId() {
        return scanId;
    }

    /**
     * Sets the scan id.
     *
     * @param scanId id of the logged scan
     */
    public void setScanId(Long scanId) {
        this.scanId = scanId;
    }

    /**
     * Whether the verify page should offer the "Report fake" form: the result is suspicious and the
     * scan was logged (a report is tied to the scan that showed the warning).
     *
     * @return true if the form should be shown
     */
    public boolean isReportable() {
        return status.isReportable() && scanId != null;
    }
}
