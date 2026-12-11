package com.meditrace.model;

import com.meditrace.util.DateUtil;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One row of a dashboard stock table: a batch plus how many of its packs are still in the
 * chain / sold, and whether it is under an active recall. Built by an aggregate
 * {@code GROUP BY} query in {@code BatchDAO}.
 */
public class StockLine {

    private final String batchNo;
    private final String productName;
    private final LocalDate expiryDate;
    private final BigDecimal mrp;
    private final long inChain;
    private final long sold;
    private final boolean recalled;

    /**
     * Creates a stock row.
     *
     * @param batchNo     printed batch number
     * @param productName medicine name and strength
     * @param expiryDate  expiry date
     * @param mrp         maximum retail price
     * @param inChain     packs not yet sold
     * @param sold        packs sold
     * @param recalled    whether the batch has an active recall
     */
    public StockLine(String batchNo, String productName, LocalDate expiryDate, BigDecimal mrp,
                     long inChain, long sold, boolean recalled) {
        this.batchNo = batchNo;
        this.productName = productName;
        this.expiryDate = expiryDate;
        this.mrp = mrp;
        this.inChain = inChain;
        this.sold = sold;
        this.recalled = recalled;
    }

    /** Returns the batch no. */
    public String getBatchNo() {
        return batchNo;
    }

    /** Returns the product name. */
    public String getProductName() {
        return productName;
    }

    /** Returns the expiry text. */
    public String getExpiryText() {
        return DateUtil.formatMonthYear(expiryDate);
    }

    /** Returns the mrp text. */
    public String getMrpText() {
        return mrp == null ? "" : "₹" + mrp.setScale(2).toPlainString();
    }

    /** Returns the in chain. */
    public long getInChain() {
        return inChain;
    }

    /** Returns the sold. */
    public long getSold() {
        return sold;
    }

    /** Returns the total. */
    public long getTotal() {
        return inChain + sold;
    }

    /** Returns whether recalled. */
    public boolean isRecalled() {
        return recalled;
    }
}
