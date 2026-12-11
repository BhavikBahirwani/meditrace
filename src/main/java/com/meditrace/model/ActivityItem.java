package com.meditrace.model;

import com.meditrace.util.DateUtil;

import java.time.LocalDateTime;

/**
 * Read-only view of one supply-chain transaction as seen by a particular user
 * ("Received from ABC Distributors, Delhi"). Built by {@code TransactionDAO} from a JOIN
 * query and shown in the dashboard's "Recent activity" list.
 */
public class ActivityItem {

    private final TxType type;
    private final String headline;
    private final String batchNo;
    private final String productName;
    private final int quantity;
    private final LocalDateTime time;
    private final Integer blockIndex;

    /**
     * Creates an activity row.
     *
     * @param type        REGISTER or HANDOVER
     * @param headline    text from the viewer's point of view
     * @param batchNo     printed batch number
     * @param productName medicine name and strength
     * @param quantity    number of packs
     * @param time        when it happened
     * @param blockIndex  sealing block, or null while mining
     */
    public ActivityItem(TxType type, String headline, String batchNo, String productName,
                        int quantity, LocalDateTime time, Integer blockIndex) {
        this.type = type;
        this.headline = headline;
        this.batchNo = batchNo;
        this.productName = productName;
        this.quantity = quantity;
        this.time = time;
        this.blockIndex = blockIndex;
    }

    /** Returns the type. */
    public TxType getType() {
        return type;
    }

    /** Returns the headline. */
    public String getHeadline() {
        return headline;
    }

    /** Returns the batch no. */
    public String getBatchNo() {
        return batchNo;
    }

    /** Returns the product name. */
    public String getProductName() {
        return productName;
    }

    /** Returns the quantity. */
    public int getQuantity() {
        return quantity;
    }

    /** Returns the time text. */
    public String getTimeText() {
        return DateUtil.formatDateTime(time);
    }

    /** Block number, or null while the Miner has not sealed it yet. */
    public Integer getBlockIndex() {
        return blockIndex;
    }

    /** Returns whether sealed. */
    public boolean isSealed() {
        return blockIndex != null;
    }
}
