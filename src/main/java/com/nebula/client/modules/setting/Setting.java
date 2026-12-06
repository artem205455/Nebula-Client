package com.nebula.client.modules.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.nebula.client.core.Dirty;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.lwjgl.input.Keyboard;

/**
 * One module option, with its own JSON form.
 *
 * <p>Settings are read and written by hand rather than by reflection: a config
 * file that survives a rename of a field is worth the extra ten lines, and this
 * way an unknown or damaged value degrades to the default instead of throwing.
 * The file layout is documented in docs/INSTALL-LAYOUT.md.</p>
 */
public abstract class Setting {

    private final String id;
    private final String label;
    private final List<Runnable> listeners = new ArrayList<Runnable>();

    /** 0..1, driven by the screen that draws the row; survives a redraw. */
    private float anim;

    protected Setting(String id, String label) {
        this.id = id;
        this.label = label;
    }

    public String getId() {
        return id;
    }

    public String getLabel() {
        return label;
    }

    public float getAnim() {
        return anim;
    }

    public void setAnim(float anim) {
        this.anim = anim;
    }

    /** Registers a callback for a value change; returns this, so it can be chained. */
    public Setting changed(Runnable listener) {
        listeners.add(listener);
        return this;
    }

    protected void fireChanged() {
        Dirty.mark();
        for (int i = 0; i < listeners.size(); i++) {
            listeners.get(i).run();
        }
    }

    public abstract JsonElement save();

    public abstract void load(JsonElement element);

    /** One short value, for the right-hand side of a ClickGUI row. */
    public abstract String displayValue();

    /** Restore the value declared by this setting's constructor. */
    public abstract void reset();

    /* ------------------------------------------------------------------ */

    /** A switch. */
    public static final class Bool extends Setting {

        private final boolean defaultValue;
        private boolean value;

        public Bool(String id, String label, boolean value) {
            super(id, label);
            this.defaultValue = value;
            this.value = value;
        }

        public boolean getValue() {
            return value;
        }

        public void setValue(boolean value) {
            if (this.value == value) {
                return;
            }
            this.value = value;
            fireChanged();
        }

        public void toggle() {
            setValue(!value);
        }

        @Override
        public JsonElement save() {
            return new JsonPrimitive(value);
        }

        @Override
        public void load(JsonElement element) {
            if (element != null && element.isJsonPrimitive()) {
                JsonPrimitive primitive = element.getAsJsonPrimitive();
                if (primitive.isBoolean()) {
                    value = primitive.getAsBoolean();
                }
            }
        }

        @Override
        public String displayValue() {
            return value ? "On" : "Off";
        }

        @Override
        public void reset() {
            setValue(defaultValue);
        }
    }

    /* ------------------------------------------------------------------ */

    /** A number on a track, quantised to a step so a slider cannot produce 0.30000000004. */
    public static final class Num extends Setting {

        private final double min;
        private final double max;
        private final double step;
        private final double defaultValue;
        private double value;

        public Num(String id, String label, double value, double min, double max, double step) {
            super(id, label);
            this.min = min;
            this.max = max;
            this.step = step <= 0.0D ? 0.01D : step;
            this.defaultValue = quantise(value);
            this.value = defaultValue;
        }

        public double getValue() {
            return value;
        }

        public float getFloat() {
            return (float) value;
        }

        public int getInt() {
            return (int) Math.round(value);
        }

        public double getMin() {
            return min;
        }

        public double getMax() {
            return max;
        }

        public double getStep() {
            return step;
        }

        /** 0..1 position on the track. */
        public float fraction() {
            double span = max - min;
            return span <= 0.0D ? 0.0F : (float) ((value - min) / span);
        }

        public void setValue(double next) {
            double quantised = quantise(next);
            if (quantised == value) {
                return;
            }
            value = quantised;
            fireChanged();
        }

        public void setFraction(float fraction) {
            setValue(min + ((max - min) * Math.max(0.0F, Math.min(1.0F, fraction))));
        }

        private double quantise(double raw) {
            double clamped = Math.max(min, Math.min(max, raw));
            double steps = Math.round((clamped - min) / step);
            double snapped = min + (steps * step);
            // Kill the float noise the snapping introduces.
            return Math.round(snapped * 1000.0D) / 1000.0D;
        }

        @Override
        public JsonElement save() {
            return new JsonPrimitive(value);
        }

        @Override
        public void load(JsonElement element) {
            if (element != null && element.isJsonPrimitive()
                    && element.getAsJsonPrimitive().isNumber()) {
                value = quantise(element.getAsDouble());
            }
        }

        @Override
        public String displayValue() {
            if (step >= 1.0D) {
                return Long.toString(Math.round(value));
            }
            return String.format(Locale.ROOT, "%.1f", value);
        }

        @Override
        public void reset() {
            setValue(defaultValue);
        }
    }

    /* ------------------------------------------------------------------ */

    /** One of a fixed list of words. */
    public static final class Option extends Setting {

        private final String[] values;
        private final int defaultIndex;
        private int index;

        public Option(String id, String label, String[] values) {
            this(id, label, values, 0);
        }

        public Option(String id, String label, String[] values, int index) {
            super(id, label);
            this.values = values.clone();
            this.defaultIndex = index < 0 || index >= values.length ? 0 : index;
            this.index = defaultIndex;
        }

        public String getValue() {
            return values[index];
        }

        public int getIndex() {
            return index;
        }

        public String[] getValues() {
            return values.clone();
        }

        public void setIndex(int next) {
            int bounded = next < 0 || next >= values.length ? 0 : next;
            if (bounded == index) {
                return;
            }
            index = bounded;
            fireChanged();
        }

        public void cycle() {
            setIndex((index + 1) % values.length);
        }

        @Override
        public JsonElement save() {
            return new JsonPrimitive(values[index]);
        }

        @Override
        public void load(JsonElement element) {
            if (element == null || !element.isJsonPrimitive()) {
                return;
            }
            String stored = element.getAsString();
            for (int i = 0; i < values.length; i++) {
                if (values[i].equalsIgnoreCase(stored)) {
                    index = i;
                    return;
                }
            }
        }

        @Override
        public String displayValue() {
            return values[index];
        }

        @Override
        public void reset() {
            setIndex(defaultIndex);
        }
    }

    /* ------------------------------------------------------------------ */

    /** A short line of the player's own text: a watermark's extra word. */
    public static final class Text extends Setting {

        private static final int MAX = 24;

        private final String defaultValue;
        private String value;

        public Text(String id, String label, String value) {
            super(id, label);
            this.defaultValue = value == null ? "" : value;
            this.value = defaultValue;
        }

        public String getValue() {
            return value;
        }

        public void setValue(String next) {
            String sane = next == null ? "" : next.trim();
            if (sane.length() > MAX) {
                sane = sane.substring(0, MAX);
            }
            if (value.equals(sane)) {
                return;
            }
            this.value = sane;
            fireChanged();
        }

        public boolean isEmpty() {
            return value.isEmpty();
        }

        @Override
        public JsonElement save() {
            return new JsonPrimitive(value);
        }

        @Override
        public void load(JsonElement element) {
            if (element != null && element.isJsonPrimitive()) {
                value = element.getAsString();
            }
        }

        @Override
        public String displayValue() {
            return value.isEmpty() ? "..." : value;
        }

        @Override
        public void reset() {
            setValue(defaultValue);
        }
    }

    /* ------------------------------------------------------------------ */

    /**
     * A keyboard key, stored as the LWJGL key code so it survives a mapping change.
     *
     * <p>Not final because a module's key row is a view over the module's own
     * key: one number read by the poll, the file and the row, so they cannot
     * drift apart.</p>
     */
    public static class Key extends Setting {

        private int defaultKey;
        private int key;

        public Key(String id, String label, int key) {
            super(id, label);
            this.defaultKey = key;
            this.key = key;
        }

        public int getKey() {
            return key;
        }

        /** Updates the reset target when a module declares its built-in key. */
        public void setDefaultKey(int defaultKey) {
            this.defaultKey = defaultKey;
        }

        public void setKey(int key) {
            if (this.key == key) {
                return;
            }
            this.key = key;
            fireChanged();
        }

        @Override
        public JsonElement save() {
            return new JsonPrimitive(key);
        }

        @Override
        public void load(JsonElement element) {
            if (element != null && element.isJsonPrimitive()
                    && element.getAsJsonPrimitive().isNumber()) {
                key = element.getAsInt();
            }
        }

        @Override
        public String displayValue() {
            if (key <= 0) {
                return "None";
            }
            String name = Keyboard.getKeyName(key);
            return name == null || name.isEmpty() ? "Key " + key : name;
        }

        @Override
        public void reset() {
            setKey(defaultKey);
        }
    }
}
