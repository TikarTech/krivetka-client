package dev.krivetka.client.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;

/** A button in the module settings that runs an action (open an editor, apply a preset ...). Not persisted. */
public final class ActionSetting extends Setting<Boolean> {
    private final Runnable action;
    public ActionSetting(String id, String name, String desc, Runnable action) { super(id, name, desc, false); this.action = action; }
    public void run() { action.run(); }
    @Override public JsonElement toJson() { return JsonNull.INSTANCE; }
    @Override public void fromJson(JsonElement e) { }
}
