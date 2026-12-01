package dev.local.aaswitch;

/** Entry point that requested a command. */
enum Origin {
    APP, WIDGET, TILE, ROUTINE;

    static Origin parse(String value) {
        if (value == null) return null;
        for (Origin o : values()) if (o.name().equals(value)) return o;
        return null;
    }
}
