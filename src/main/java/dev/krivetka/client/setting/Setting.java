package dev.krivetka.client.setting;

import com.google.gson.JsonElement;
import java.util.function.BooleanSupplier;

public abstract class Setting<T> {
    private final String id;
    private final String name;
    private final String description;
    private BooleanSupplier visible = () -> true;
    protected T value;
    protected final T defaultValue;

    protected Setting(String id, String name, String description, T defaultValue) {
        this.id = id; this.name = name; this.description = description;
        this.defaultValue = defaultValue; this.value = defaultValue;
    }

    public String id() { return id; }
    public String name() { return name; }
    public String description() { return description; }
    public T get() { return value; }
    public T defaultValue() { return defaultValue; }
    public void set(T v) { this.value = v; }
    public void reset() { this.value = defaultValue; }
    public boolean isVisible() { return visible.getAsBoolean(); }
    @SuppressWarnings("unchecked")
    public <S extends Setting<T>> S visibleWhen(BooleanSupplier s) { this.visible = s; return (S) this; }

    public abstract JsonElement toJson();
    /** Must tolerate malformed input and keep the current value in that case. */
    public abstract void fromJson(JsonElement e);
}
