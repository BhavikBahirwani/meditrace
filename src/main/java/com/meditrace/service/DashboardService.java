package com.meditrace.service;

import com.meditrace.blockchain.Blockchain;
import com.meditrace.blockchain.ChainValidator;
import com.meditrace.blockchain.Miner;
import com.meditrace.dao.BatchDAO;
import com.meditrace.dao.PackDAO;
import com.meditrace.dao.RecallDAO;
import com.meditrace.dao.ReportDAO;
import com.meditrace.dao.ScanDAO;
import com.meditrace.dao.TransactionDAO;
import com.meditrace.exception.DataAccessException;
import com.meditrace.model.ActivityItem;
import com.meditrace.model.DashboardView;
import com.meditrace.model.PackStatus;
import com.meditrace.model.Scan;
import com.meditrace.model.StatCard;
import com.meditrace.model.StockLine;
import com.meditrace.model.User;
import com.meditrace.util.ConnectionProvider;

import java.util.List;

/**
 * Collects the numbers and lists for each role's dashboard from the database.
 */
public class DashboardService {

    private static final int RECENT_LIMIT = 8;

    private final BatchDAO batchDAO;
    private final PackDAO packDAO;
    private final TransactionDAO transactionDAO;
    private final ScanDAO scanDAO;
    private final RecallDAO recallDAO;
    private final ReportDAO reportDAO;

    private final Blockchain blockchain;
    private final Miner miner;
    private final ChainValidator validator;

    /**
     * Production constructor: statistics come from MySQL.
     *
     * @param blockchain the in-memory chain (for its length), may be null
     * @param miner      the miner (for its queue length), may be null
     * @param validator  the periodic validator (for its last report), may be null
     */
    public DashboardService(Blockchain blockchain, Miner miner, ChainValidator validator) {
        this(blockchain, miner, validator, ConnectionProvider.mysql());
    }

    /**
     * Creates the service on a specific database (H2 in the integration tests).
     *
     * @param blockchain  the in-memory chain, may be null
     * @param miner       the miner, may be null
     * @param validator   the periodic validator, may be null
     * @param connections source of JDBC connections for the DAOs
     */
    public DashboardService(Blockchain blockchain, Miner miner, ChainValidator validator,
                            ConnectionProvider connections) {
        this.blockchain = blockchain;
        this.miner = miner;
        this.validator = validator;
        this.batchDAO = new BatchDAO(connections);
        this.packDAO = new PackDAO(connections);
        this.transactionDAO = new TransactionDAO(connections);
        this.scanDAO = new ScanDAO(connections);
        this.recallDAO = new RecallDAO(connections);
        this.reportDAO = new ReportDAO(connections);
    }

    /**
     * Builds the dashboard for one user; the numbers depend on the role.
     *
     * @param user the logged-in user
     * @return stats, activity, stock, scans and chain status
     * @throws DataAccessException on database errors
     */
    public DashboardView build(User user) throws DataAccessException {
        long id = user.getUserId();
        List<StatCard> stats;
        List<StockLine> stock;
        List<Scan> scans;

        // Switch on the role enum: each participant sees the numbers that matter to them.
        switch (user.getRole()) {
            case MANUFACTURER -> {
                long suspicious = scanDAO.countSuspiciousForManufacturer(id);
                stats = List.of(
                        new StatCard("Batches registered", batchDAO.countByManufacturer(id), "sealed on the chain"),
                        new StatCard("Packs produced", packDAO.countByManufacturer(id), "unique codes issued"),
                        new StatCard("Packs sold", packDAO.countByManufacturerAndStatus(id, PackStatus.SOLD),
                                "reached a customer"),
                        new StatCard("Suspicious scans", suspicious, "tampered or copied codes",
                                suspicious > 0 ? "alert" : ""),
                        new StatCard("Open reports", reportDAO.countOpenForManufacturer(id), "from customers"),
                        new StatCard("Active recalls", recallDAO.countActiveForManufacturer(id), "batches withdrawn"));
                stock = batchDAO.findSummaryByManufacturer(id, RECENT_LIMIT);
                scans = scanDAO.findRecentForManufacturer(id, RECENT_LIMIT);
            }
            case DISTRIBUTOR -> {
                long recalled = recallDAO.countActiveForHolder(id);
                stats = List.of(
                        new StatCard("Packs in stock", packDAO.countByHolderAndStatus(id, PackStatus.IN_CHAIN),
                                "in your warehouse"),
                        new StatCard("Consignments received", transactionDAO.countHandoversTo(id),
                                "from manufacturers"),
                        new StatCard("Consignments dispatched", transactionDAO.countHandoversFrom(id), "to pharmacies"),
                        new StatCard("Recalled batches held", recalled, "must be returned",
                                recalled > 0 ? "alert" : ""));
                stock = batchDAO.findStockByHolder(id, RECENT_LIMIT);
                scans = List.of();
            }
            case PHARMACY -> {
                long recalled = recallDAO.countActiveForHolder(id);
                stats = List.of(
                        new StatCard("Packs in stock", packDAO.countByHolderAndStatus(id, PackStatus.IN_CHAIN),
                                "on your shelves"),
                        new StatCard("Packs sold", packDAO.countByHolderAndStatus(id, PackStatus.SOLD), "to customers"),
                        new StatCard("Customer scans", scanDAO.countForHolder(id), "of packs from your store"),
                        new StatCard("Recalled batches held", recalled, "remove from shelf",
                                recalled > 0 ? "alert" : ""));
                stock = batchDAO.findStockByHolder(id, RECENT_LIMIT);
                scans = scanDAO.findRecentForHolder(id, RECENT_LIMIT);
            }
            default -> throw new IllegalStateException("Unknown role " + user.getRole());
        }

        List<ActivityItem> activity = transactionDAO.findRecentActivity(id, RECENT_LIMIT);
        return new DashboardView(stats, activity, stock, scans,
                validator == null ? null : validator.getLastReport(),
                blockchain == null ? 0 : blockchain.size(),
                miner == null ? 0 : miner.getPendingCount());
    }
}
