package com.meditrace.model;

import com.meditrace.blockchain.Hashable;
import com.meditrace.util.DateUtil;
import com.meditrace.util.HashUtil;

import java.time.LocalDateTime;

/**
 * A supply-chain event (one row of {@code transactions}): a batch being registered, or
 * custody of a batch moving from one participant to another.
 *
 * <p>Every transaction is sealed into exactly one block; {@link #getBlockIndex()} is
 * {@code null} until the Miner thread has done so. Implements {@link Hashable} so the
 * row can later be checked against the fingerprint stored in its block.
 */
public class Transaction implements Hashable {

    private long txId;
    private long batchId;
    private TxType txType;
    private long fromUserId;
    private Long toUserId;            // null for REGISTER
    private int quantity;
    private LocalDateTime txTime;     // stored as DATETIME (whole seconds)
    private Integer blockIndex;       // null until mined
    private String remarks;
    private LocalDateTime receivedAt; // HANDOVER only: when the receiver confirmed; not part of the hash
    private String signature;         // RSA signature of the acting user (Base64); sealed in the block

    /** {@inheritDoc} Fingerprint of the fields that must never change after sealing. */
    @Override
    public String computeHash() {
        return HashUtil.sha256Hex(String.join("|",
                String.valueOf(txId), String.valueOf(batchId), String.valueOf(txType),
                String.valueOf(fromUserId), String.valueOf(toUserId),
                String.valueOf(quantity), String.valueOf(txTime)));
    }

    /** Returns whether anchored. */
    public boolean isAnchored() {
        return blockIndex != null;
    }

    /**
     * Whether the receiver has confirmed this handover. REGISTER records count as received.
     *
     * @return true once the consignment was accepted
     */
    public boolean isReceived() {
        return txType != TxType.HANDOVER || receivedAt != null;
    }

    /**
     * Receipt time formatted for the UI.
     *
     * @return e.g. "05 Aug 2026, 10:40 AM", or "" if not received yet
     */
    public String getReceivedAtText() {
        return DateUtil.formatDateTime(receivedAt);
    }

    /** Returns the received at. */
    public LocalDateTime getReceivedAt() {
        return receivedAt;
    }

    /**
     * Sets the received at.
     *
     * @param receivedAt the new received at
     */
    public void setReceivedAt(LocalDateTime receivedAt) {
        this.receivedAt = receivedAt;
    }

    /** Returns the tx time text. */
    public String getTxTimeText() {
        return DateUtil.formatDateTime(txTime);
    }

    // ---------------------------------------------------------------- getters / setters

    /** Returns the tx id. */
    public long getTxId() {
        return txId;
    }

    /**
     * Sets the tx id.
     *
     * @param txId the new tx id
     */
    public void setTxId(long txId) {
        this.txId = txId;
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

    /** Returns the tx type. */
    public TxType getTxType() {
        return txType;
    }

    /**
     * Sets the tx type.
     *
     * @param txType the new tx type
     */
    public void setTxType(TxType txType) {
        this.txType = txType;
    }

    /** Returns the from user id. */
    public long getFromUserId() {
        return fromUserId;
    }

    /**
     * Sets the from user id.
     *
     * @param fromUserId the new from user id
     */
    public void setFromUserId(long fromUserId) {
        this.fromUserId = fromUserId;
    }

    /** Returns the to user id. */
    public Long getToUserId() {
        return toUserId;
    }

    /**
     * Sets the to user id.
     *
     * @param toUserId the new to user id
     */
    public void setToUserId(Long toUserId) {
        this.toUserId = toUserId;
    }

    /** Returns the quantity. */
    public int getQuantity() {
        return quantity;
    }

    /**
     * Sets the quantity.
     *
     * @param quantity the new quantity
     */
    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    /** Returns the tx time. */
    public LocalDateTime getTxTime() {
        return txTime;
    }

    /**
     * Sets the tx time.
     *
     * @param txTime the new tx time
     */
    public void setTxTime(LocalDateTime txTime) {
        this.txTime = txTime;
    }

    /** Returns the block index. */
    public Integer getBlockIndex() {
        return blockIndex;
    }

    /**
     * Sets the block index.
     *
     * @param blockIndex the new block index
     */
    public void setBlockIndex(Integer blockIndex) {
        this.blockIndex = blockIndex;
    }

    /** Returns the remarks. */
    public String getRemarks() {
        return remarks;
    }

    /**
     * Sets the remarks.
     *
     * @param remarks the new remarks
     */
    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    @Override
    public String toString() {
        return "Transaction{" + txId + ", " + txType + ", batch=" + batchId + ", block=" + blockIndex + "}";
    }

    /** Returns the acting user's Base64 RSA signature, or null for records made before signatures. */
    public String getSignature() {
        return signature;
    }

    /**
     * Sets the signature.
     *
     * @param signature Base64 RSA signature
     */
    public void setSignature(String signature) {
        this.signature = signature;
    }
}
