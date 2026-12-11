package com.meditrace.model;

import com.meditrace.blockchain.ValidationReport;

import java.util.List;

/**
 * Everything one role dashboard shows, assembled by {@code DashboardService}.
 */
public class DashboardView {

    private final List<StatCard> stats;
    private final List<ActivityItem> activity;
    private final List<StockLine> stock;
    private final List<Scan> recentScans;
    private final ValidationReport chainReport;
    private final int chainLength;
    private final int pendingBlocks;

    /**
     * Creates the dashboard data.
     *
     * @param stats         stat tiles
     * @param activity      recent transactions
     * @param stock         stock lines
     * @param recentScans   recent customer scans
     * @param chainReport   latest validator report, or null
     * @param chainLength   number of blocks
     * @param pendingBlocks transactions waiting for the Miner
     */
    public DashboardView(List<StatCard> stats, List<ActivityItem> activity, List<StockLine> stock,
                         List<Scan> recentScans, ValidationReport chainReport, int chainLength, int pendingBlocks) {
        this.stats = stats;
        this.activity = activity;
        this.stock = stock;
        this.recentScans = recentScans;
        this.chainReport = chainReport;
        this.chainLength = chainLength;
        this.pendingBlocks = pendingBlocks;
    }

    /** Returns the stats. */
    public List<StatCard> getStats() {
        return stats;
    }

    /** Returns the activity. */
    public List<ActivityItem> getActivity() {
        return activity;
    }

    /** Returns the stock. */
    public List<StockLine> getStock() {
        return stock;
    }

    /** Returns the recent scans. */
    public List<Scan> getRecentScans() {
        return recentScans;
    }

    /** Latest periodic validation result, or null if the first check has not finished. */
    public ValidationReport getChainReport() {
        return chainReport;
    }

    /** Returns the chain length. */
    public int getChainLength() {
        return chainLength;
    }

    /** Transactions still waiting in the Miner's queue. */
    public int getPendingBlocks() {
        return pendingBlocks;
    }
}
