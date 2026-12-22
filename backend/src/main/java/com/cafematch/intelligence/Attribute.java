package com.cafematch.intelligence;

/** Everything CafeMatch can know about a café, each backed by evidence. */
public enum Attribute {
    // Facilities: yes / no / unknown
    WIFI(Kind.FACILITY, "Wi-Fi"),
    CHARGING(Kind.FACILITY, "Charging points"),
    OUTDOOR_SEATING(Kind.FACILITY, "Outdoor seating"),
    GROUP_SEATING(Kind.FACILITY, "Group seating"),
    DESSERT(Kind.FACILITY, "Desserts"),
    BREAKFAST(Kind.FACILITY, "Breakfast"),
    TAKEAWAY(Kind.FACILITY, "Takeaway"),
    // Qualities: a 0..1 estimate / unknown
    QUIETNESS(Kind.SCALE, "Quietness"),
    STUDY(Kind.SCALE, "Study-friendly"),
    LONG_STAY(Kind.SCALE, "Long stays"),
    COZY(Kind.SCALE, "Cozy"),
    SOCIAL(Kind.SCALE, "Lively & social"),
    DATE(Kind.SCALE, "Date-friendly");

    public enum Kind { FACILITY, SCALE }

    private final Kind kind;
    private final String label;

    Attribute(Kind kind, String label) {
        this.kind = kind;
        this.label = label;
    }

    public Kind kind() {
        return kind;
    }

    public String label() {
        return label;
    }
}
