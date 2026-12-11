package com.meditrace.model;

import com.meditrace.util.DateUtil;

import java.time.LocalDateTime;

/**
 * A handover seen from the receiving side: "12 packs of B1023 Paracetamol 500 mg from
 * XYZ Pharma, Baddi - waiting for you to confirm receipt". Built by
 * {@code TransactionDAO.findIncoming} from a JOIN query and listed on the distributor and
 * pharmacy dashboards.
 */
public class Consignment {

    private final long txId;
    private final String batchNo;
    private final String productName;
    private final String fromName;
    private final int quantity;
    private final LocalDateTime shippedAt;
    private final LocalDateTime receivedAt;
    private final Integer blockIndex;
    private final String remarks;

    /**
     * Creates a consignment view.
     *
     * @param txId        the HANDOVER transaction id
     * @param batchNo     printed batch number
     * @param productName medicine name and strength
     * @param fromName    sender's display name
     * @param quantity    number of packs shipped
     * @param shippedAt   when the sender dispatched it
     * @param receivedAt  when the receiver confirmed it, or null
     * @param blockIndex  block that sealed the handover, or null while mining
     * @param remarks     optional note from the sender (invoice, transport)
     */
    public Consignment(long txId, String batchNo, String productName, String fromName, int quantity,
                       LocalDateTime shippedAt, LocalDateTime receivedAt, Integer blockIndex, String remarks) {
        this.txId = txId;
        this.batchNo = batchNo;
        this.productName = productName;
        this.fromName = fromName;
        this.quantity = quantity;
        this.shippedAt = shippedAt;
        this.receivedAt = receivedAt;
        this.blockIndex = blockIndex;
        this.remarks = remarks;
    }

    /** @return true once the receiver has confirmed this consignment */
    public boolean isReceived() {
        return receivedAt != null;
    }

    /** @return true once the Miner has sealed the handover into a block */
    public boolean isSealed() {
        return blockIndex != null;
    }

    /** @return dispatch time formatted for the UI */
    public String getShippedAtText() {
        return DateUtil.formatDateTime(shippedAt);
    }

    /** @return receipt time formatted for the UI, or "" */
    public String getReceivedAtText() {
        return DateUtil.formatDateTime(receivedAt);
    }

    /** @return the HANDOVER transaction id */
    public long getTxId() {
        return txId;
    }

    /** @return printed batch number */
    public String getBatchNo() {
        return batchNo;
    }

    /** @return medicine name and strength */
    public String getProductName() {
        return productName;
    }

    /** @return sender's display name */
    public String getFromName() {
        return fromName;
    }

    /** @return number of packs in the consignment */
    public int getQuantity() {
        return quantity;
    }

    /** @return dispatch time */
    public LocalDateTime getShippedAt() {
        return shippedAt;
    }

    /** @return receipt time, or null */
    public LocalDateTime getReceivedAt() {
        return receivedAt;
    }

    /** @return sealing block index, or null */
    public Integer getBlockIndex() {
        return blockIndex;
    }

    /** @return sender's remarks, may be null */
    public String getRemarks() {
        return remarks;
    }
}
