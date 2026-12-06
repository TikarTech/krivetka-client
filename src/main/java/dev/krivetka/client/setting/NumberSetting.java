package dev.krivetka.client.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public final class NumberSetting extends Setting<Double> {
    private final double min, max, step;
    private final String suffix;

    public NumberSetting(String id, String name, String desc, double def, double min, double max, double step, String suffix) {
        super(id, name, desc, def);
        this.min = min; this.max = max; this.step = step; this.suffix = suffix == null ? "" : suffix;
    }
    public NumberSetting(String id, String name, String desc, double def, double min, double max, double step) {
        this(id, name, desc, def, min, max, step, "");
    }

    public double min() { return min; }
    public double max() { return max; }
    public float f() { return value.floatValue(); }
    public int i() { return (int) Math.round(value); }

    @Override public void set(Double v) {
        if (v == null || v.isNaN() || v.isInfinite()) return;
        double snapped = step > 0 ? Math.round((v - min) / step) * step + min : v;
        value = Math.max(min, Math.min(max, snapped));
    }

    public double fraction() { return (value - min) / (max - min); }
    public void setFraction(double f) { set(min + (max - min) * Math.max(0, Math.min(1, f))); }

    public String display() {
        String s = step >= 1 ? String.valueOf(Math.round(value)) : String.format(java.util.Locale.ROOT, step >= 0.1 ? "%.1f" : "%.2f", value);
        return s + suffix;
    }

    @Override public JsonElement toJson() { return new JsonPrimitive(value); }
    @Override public void fromJson(JsonElement e) {
        if (e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) set(e.getAsDouble());
    }
}
