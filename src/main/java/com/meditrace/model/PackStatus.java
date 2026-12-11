package com.meditrace.model;

/**
 * Lifecycle of a single pack. Matches the {@code packs.status} ENUM column.
 */
public enum PackStatus {
    /** In stock with its current holder (manufacturer, distributor or pharmacy). */
    IN_CHAIN,
    /** Shipped to the current holder, who has not confirmed receipt yet. */
    IN_TRANSIT,
    /** Sold to a customer by a pharmacy. A later scan of the same code is suspicious. */
    SOLD
}
