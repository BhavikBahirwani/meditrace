package com.meditrace.model;

/**
 * One stop on the pack's journey timeline shown to the customer
 * (e.g. "Received by distributor - ABC Distributors, Delhi - 18 Jul 2026 - block #5").
 */
public class JourneyStep {

    private final String label;
    private final String actor;
    private final String city;
    private final String timeText;
    private final String roleSlug;      // drives the dot colour: manufacturer / distributor / pharmacy / customer
    private final Integer blockIndex;   // null when not yet sealed (or for the "sold" step)
    private final String shortHash;
    private final boolean verified;
    private String signedBy;            // company whose RSA signature on this record checked out, or null

    /**
     * Creates a timeline step.
     *
     * @param label      what happened, e.g. "Received by distributor"
     * @param actor      company name
     * @param city       city
     * @param timeText   formatted time
     * @param roleSlug   manufacturer / distributor / pharmacy / customer (dot colour)
     * @param blockIndex sealing block, or null
     * @param shortHash  first characters of the block hash
     * @param verified   true if the step's records checked out
     */
    public JourneyStep(String label, String actor, String city, String timeText, String roleSlug,
                       Integer blockIndex, String shortHash, boolean verified) {
        this.label = label;
        this.actor = actor;
        this.city = city;
        this.timeText = timeText;
        this.roleSlug = roleSlug;
        this.blockIndex = blockIndex;
        this.shortHash = shortHash;
        this.verified = verified;
    }

    /** Returns the label. */
    public String getLabel() {
        return label;
    }

    /** Returns the actor. */
    public String getActor() {
        return actor;
    }

    /** Returns the city. */
    public String getCity() {
        return city;
    }

    /** Returns the time text. */
    public String getTimeText() {
        return timeText;
    }

    /** Returns the role slug. */
    public String getRoleSlug() {
        return roleSlug;
    }

    /** Returns the block index. */
    public Integer getBlockIndex() {
        return blockIndex;
    }

    /** Returns the short hash. */
    public String getShortHash() {
        return shortHash;
    }

    /** True when the step's block and record fingerprints checked out. */
    public boolean isVerified() {
        return verified;
    }

    /** Company whose digital signature on this record was verified, or null if it is unsigned. */
    public String getSignedBy() {
        return signedBy;
    }

    /**
     * Records who signed this step's record (only after the signature was verified).
     *
     * @param signedBy the signer's company name
     */
    public void setSignedBy(String signedBy) {
        this.signedBy = signedBy;
    }
}
