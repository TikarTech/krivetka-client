package dev.krivetka.client.account;

import java.util.UUID;
import net.minecraft.util.Uuids;

/** A local offline profile: just a nickname and an optional display label. No credentials. */
public final class OfflineAccount {
    private String username;
    private String label;
    private long lastUsed;

    public OfflineAccount(String username, String label) { this.username = username; this.label = label == null ? "" : label; }

    public String username() { return username; }
    public String label() { return label == null || label.isBlank() ? username : label; }
    public String rawLabel() { return label == null ? "" : label; }
    public void setLabel(String l) { this.label = l == null ? "" : l.trim(); }
    public long lastUsed() { return lastUsed; }
    public void touch() { lastUsed = System.currentTimeMillis(); }
    void setLastUsed(long t) { lastUsed = t; }
    /** Same UUID the vanilla server assigns to offline players. */
    public UUID uuid() { return Uuids.getOfflinePlayerUuid(username); }
}
