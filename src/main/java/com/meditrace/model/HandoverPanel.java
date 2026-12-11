package com.meditrace.model;

import java.util.List;

/**
 * Data behind the handover forms on a dashboard, built by {@code HandoverService.buildPanel}:
 * <ul>
 *   <li>{@link #getRecipients()} - who this user may ship to (next role in the chain);</li>
 *   <li>{@link #getShippable()} - batches this user holds in stock, with counts;</li>
 *   <li>{@link #getIncoming()} - consignments shipped to this user and not yet received;</li>
 *   <li>{@link #getSellableCodes()} - (pharmacy) pack codes on the shelf that may be sold.</li>
 * </ul>
 */
public class HandoverPanel {

    private final List<User> recipients;
    private final List<StockLine> shippable;
    private final List<Consignment> incoming;
    private final List<String> sellableCodes;

    /**
     * Creates the panel.
     *
     * @param recipients    accounts of the next role in the chain (empty for pharmacies)
     * @param shippable     batches in stock that can be shipped
     * @param incoming      consignments awaiting receipt
     * @param sellableCodes in-stock pack codes (pharmacies only)
     */
    public HandoverPanel(List<User> recipients, List<StockLine> shippable, List<Consignment> incoming,
                         List<String> sellableCodes) {
        this.recipients = List.copyOf(recipients);
        this.shippable = List.copyOf(shippable);
        this.incoming = List.copyOf(incoming);
        this.sellableCodes = List.copyOf(sellableCodes);
    }

    /** @return accounts this user may ship to */
    public List<User> getRecipients() {
        return recipients;
    }

    /** @return batches with stock that can be shipped */
    public List<StockLine> getShippable() {
        return shippable;
    }

    /** @return consignments waiting for this user's confirmation */
    public List<Consignment> getIncoming() {
        return incoming;
    }

    /** @return pack codes that can be marked sold */
    public List<String> getSellableCodes() {
        return sellableCodes;
    }
}
