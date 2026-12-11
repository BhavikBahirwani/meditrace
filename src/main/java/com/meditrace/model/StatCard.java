package com.meditrace.model;

/**
 * One number tile on a dashboard ("Packs in stock: 10").
 */
public class StatCard {

    private final String label;
    private final long value;
    private final String hint;
    /** "alert" highlights the tile (e.g. suspicious scans > 0); empty otherwise. */
    private final String tone;

    /**
     * Creates a neutral stat tile.
     *
     * @param label caption
     * @param value number shown
     * @param hint  small explanatory text
     */
    public StatCard(String label, long value, String hint) {
        this(label, value, hint, "");
    }

    /**
     * Creates a stat tile with a tone.
     *
     * @param label caption
     * @param value number shown
     * @param hint  small explanatory text
     * @param tone  CSS modifier, e.g. "alert", or ""
     */
    public StatCard(String label, long value, String hint, String tone) {
        this.label = label;
        this.value = value;
        this.hint = hint;
        this.tone = tone;
    }

    /** Returns the label. */
    public String getLabel() {
        return label;
    }

    /** Returns the value. */
    public long getValue() {
        return value;
    }

    /** Returns the hint. */
    public String getHint() {
        return hint;
    }

    /** Returns the tone. */
    public String getTone() {
        return tone;
    }
}
