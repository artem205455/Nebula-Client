package com.nebula.client.modules;

/** The ClickGUI's rail per kind of module; "All" is no category at all. */
public enum Category {

    HUD("HUD"),
    VISUAL("Visual"),
    UTILITY("Utility"),
    PERFORMANCE("Performance");

    private final String label;

    Category(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
