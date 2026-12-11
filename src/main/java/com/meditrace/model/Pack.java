package com.meditrace.model;

import com.meditrace.util.DateUtil;

import java.time.LocalDateTime;

/**
 * One physical strip / bottle / box carrying a unique printed code (one row of {@code packs}).
 */
public class Pack {

    private long packId;
    private String packCode;          // e.g. MT-B1023-7F3A9C
    private long batchId;
    private PackStatus status = PackStatus.IN_CHAIN;
    private Long currentHolderId;     // wrapper type: may be NULL in the database
    private String soldCity;
    private LocalDateTime soldAt;
    private LocalDateTime createdAt;

    /**
     * Creates an empty pack (filled in by the DAO row mapper).
     */
    public Pack() {
    }

    /**
     * Creates a new pack, IN_CHAIN with its first holder.
     *
     * @param packCode        unique printed code
     * @param batchId         the batch it belongs to
     * @param currentHolderId who holds it (the manufacturer at registration)
     */
    public Pack(String packCode, long batchId, Long currentHolderId) {
        this.packCode = packCode;
        this.batchId = batchId;
        this.currentHolderId = currentHolderId;
    }

    /** Returns whether sold. */
    public boolean isSold() {
        return status == PackStatus.SOLD;
    }

    /** Returns the sold at text. */
    public String getSoldAtText() {
        return DateUtil.formatDateTime(soldAt);
    }

    // ---------------------------------------------------------------- getters / setters

    /** Returns the pack id. */
    public long getPackId() {
        return packId;
    }

    /**
     * Sets the pack id.
     *
     * @param packId the new pack id
     */
    public void setPackId(long packId) {
        this.packId = packId;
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

    /** Returns the status. */
    public PackStatus getStatus() {
        return status;
    }

    /**
     * Sets the status.
     *
     * @param status the new status
     */
    public void setStatus(PackStatus status) {
        this.status = status;
    }

    /** Returns the current holder id. */
    public Long getCurrentHolderId() {
        return currentHolderId;
    }

    /**
     * Sets the current holder id.
     *
     * @param currentHolderId the new current holder id
     */
    public void setCurrentHolderId(Long currentHolderId) {
        this.currentHolderId = currentHolderId;
    }

    /** Returns the sold city. */
    public String getSoldCity() {
        return soldCity;
    }

    /**
     * Sets the sold city.
     *
     * @param soldCity the new sold city
     */
    public void setSoldCity(String soldCity) {
        this.soldCity = soldCity;
    }

    /** Returns the sold at. */
    public LocalDateTime getSoldAt() {
        return soldAt;
    }

    /**
     * Sets the sold at.
     *
     * @param soldAt the new sold at
     */
    public void setSoldAt(LocalDateTime soldAt) {
        this.soldAt = soldAt;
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

    @Override
    public String toString() {
        return "Pack{" + packCode + ", " + status + "}";
    }
}
