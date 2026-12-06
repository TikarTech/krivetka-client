package dev.krivetka.client.gui.account;

import dev.krivetka.client.account.AccountManager;
import dev.krivetka.client.account.OfflineAccount;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.widget.KButton;
import dev.krivetka.client.gui.widget.KTextField;
import dev.krivetka.client.gui.widget.Paint;
import dev.krivetka.client.util.Render2D;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Offline account manager UI. */
public final class AccountScreen extends Screen implements dev.krivetka.client.gui.KrivetkaScreen {
    private static final int ROW_H = 30;
    private final Screen parent;
    private int px, py, pw, ph, listY, listH, visibleRows;
    private int scroll;
    private OfflineAccount renaming, confirmDelete;
    private KTextField nameField, labelField;
    private String error = "";
    private String draftName = "", draftLabel = "";
    private final List<Object> rowItems = new ArrayList<>(); // null = launcher session

    public AccountScreen(Screen parent) { super(Text.literal("Accounts")); this.parent = parent; }

    @Override protected void init() {
        pw = Math.min(380, width - 20); ph = Math.min(300, height - 20);
        px = (width - pw) / 2; py = (height - ph) / 2;
        listY = py + 44; listH = ph - 44 - 66;
        visibleRows = Math.max(1, listH / ROW_H);

        rowItems.clear();
        rowItems.add(null);
        rowItems.addAll(AccountManager.accounts());
        scroll = Math.max(0, Math.min(scroll, rowItems.size() - visibleRows));

        if (confirmDelete != null) { initConfirm(); return; }

        for (int i = 0; i < visibleRows && i + scroll < rowItems.size(); i++) {
            Object it = rowItems.get(i + scroll);
            int ry = listY + i * ROW_H;
            int bx = px + pw - 10;
            if (it == null) {
                boolean active = !AccountManager.usingOffline();
                KButton sel = addDrawableChild(new KButton(bx - 56, ry + 7, 56, 16, active ? "Active" : "Select",
                        active ? KButton.Style.PRIMARY : KButton.Style.SECONDARY, () -> { AccountManager.useLauncherSession(); clearAndInit(); }));
                sel.active = !active;
            } else {
                OfflineAccount a = (OfflineAccount) it;
                boolean active = AccountManager.isSelected(a);
                addDrawableChild(new KButton(bx - 22, ry + 7, 22, 16, "\u2715", KButton.Style.DANGER, () -> { confirmDelete = a; clearAndInit(); }))
                        .hint("Delete");
                addDrawableChild(new KButton(bx - 22 - 4 - 50, ry + 7, 50, 16, "Rename", KButton.Style.GHOST, () -> {
                    renaming = a; draftLabel = a.rawLabel(); error = ""; clearAndInit();
                }));
                KButton sel = addDrawableChild(new KButton(bx - 22 - 4 - 50 - 4 - 56, ry + 7, 56, 16, active ? "Active" : "Select",
                        active ? KButton.Style.PRIMARY : KButton.Style.SECONDARY, () -> { AccountManager.select(a); clearAndInit(); }));
                sel.active = !active;
            }
        }

        int fy = py + ph - 56;
        if (renaming == null) {
            nameField = addDrawableChild(new KTextField(textRenderer, px + 10, fy, 130, 18, "Nickname"));
            nameField.setMaxLength(16);
            nameField.setText(draftName);
            nameField.setTextPredicate(s -> s.matches("[A-Za-z0-9_]*"));
            nameField.setChangedListener(s -> { draftName = s; error = s.isEmpty() ? "" : nullToEmpty(AccountManager.validate(s)); });
            labelField = addDrawableChild(new KTextField(textRenderer, px + 146, fy, pw - 146 - 80, 18, "Label (optional)"));
            labelField.setMaxLength(24);
            labelField.setText(draftLabel);
            labelField.setChangedListener(s -> draftLabel = s);
            addDrawableChild(new KButton(px + pw - 72, fy, 62, 18, "Add & Save", KButton.Style.PRIMARY, this::save));
            setInitialFocus(nameField);
        } else {
            labelField = addDrawableChild(new KTextField(textRenderer, px + 10, fy, pw - 20 - 140, 18, "Label for " + renaming.username()));
            labelField.setMaxLength(24);
            labelField.setText(draftLabel);
            labelField.setChangedListener(s -> draftLabel = s);
            addDrawableChild(new KButton(px + pw - 136, fy, 62, 18, "Save", KButton.Style.PRIMARY, () -> {
                AccountManager.rename(renaming, draftLabel); renaming = null; draftLabel = ""; clearAndInit();
            }));
            addDrawableChild(new KButton(px + pw - 70, fy, 60, 18, "Cancel", KButton.Style.SECONDARY, () -> { renaming = null; draftLabel = ""; clearAndInit(); }));
            setInitialFocus(labelField);
        }
        addDrawableChild(new KButton(px + pw - 70, py + 10, 60, 16, "Done", KButton.Style.SECONDARY, this::close));
    }

    private static String nullToEmpty(String s) { return s == null ? "" : s; }

    private void initConfirm() {
        int cw = 220, ch = 70, cx = (width - cw) / 2, cy = (height - ch) / 2;
        addDrawableChild(new KButton(cx + 10, cy + ch - 26, 95, 18, "Cancel", KButton.Style.SECONDARY, () -> { confirmDelete = null; clearAndInit(); }));
        addDrawableChild(new KButton(cx + cw - 105, cy + ch - 26, 95, 18, "Delete", KButton.Style.DANGER, () -> {
            AccountManager.remove(confirmDelete); confirmDelete = null; clearAndInit();
        }));
    }

    private void save() {
        String n = draftName.trim();
        String v = AccountManager.validate(n);
        if (v != null) { error = v; return; }
        OfflineAccount a = AccountManager.add(n, draftLabel.trim());
        if (a != null) {
            draftName = ""; draftLabel = ""; error = "";
            if (!AccountManager.usingOffline()) AccountManager.select(a);
            scroll = Math.max(0, AccountManager.accounts().size() + 1 - visibleRows);
            clearAndInit();
        }
    }

    @Override public boolean keyPressed(KeyInput input) {
        if (confirmDelete == null && renaming == null && (input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER)
                && nameField != null && (nameField.isFocused() || labelField.isFocused())) { save(); return true; }
        if (input.key() == GLFW.GLFW_KEY_ESCAPE && (confirmDelete != null || renaming != null)) { confirmDelete = null; renaming = null; clearAndInit(); return true; }
        return super.keyPressed(input);
    }

    @Override public boolean mouseScrolled(double mx, double my, double h, double v) {
        int max = Math.max(0, rowItems.size() - visibleRows);
        int ns = Math.max(0, Math.min(max, scroll - (int) Math.signum(v)));
        if (ns != scroll) { scroll = ns; clearAndInit(); }
        return true;
    }

    @Override public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        if (parent != null && client.world == null) parent.renderBackground(ctx, mx, my, delta);
        dev.krivetka.client.gui.KrivetkaScreen.backdrop(ctx, width, height, Math.max(0.3f, dev.krivetka.client.gui.Theme.dim()));
    }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        Paint.panel(ctx, px, py, pw, ph);
        Render2D.scaledText(ctx, "Accounts", px + 10, py + 9, 1.5f, Theme.TEXT, false);
        Render2D.text(ctx, "Offline profiles \u2022 no password or e-mail needed", px + 10, py + 25, Theme.TEXT_DIM, false);

        for (int i = 0; i < visibleRows && i + scroll < rowItems.size(); i++) {
            Object it = rowItems.get(i + scroll);
            int ry = listY + i * ROW_H;
            boolean active = it == null ? !AccountManager.usingOffline() : AccountManager.isSelected((OfflineAccount) it);
            Render2D.roundRect(ctx, px + 8, ry + 1, pw - 16, ROW_H - 2, 4, active ? 0x28FFFFFF : 0x14FFFFFF);
            if (active) Render2D.roundRect(ctx, px + 8, ry + 6, 2, ROW_H - 12, 1, Theme.accent());
            String title, sub;
            java.util.UUID uuid;
            if (it == null) {
                var s = AccountManager.launcherSession();
                title = s.getUsername(); sub = "Launcher account"; uuid = s.getUuidOrNull();
            } else {
                OfflineAccount a = (OfflineAccount) it;
                title = a.label(); sub = a.label().equals(a.username()) ? "Offline" : a.username() + "  \u2022  Offline"; uuid = a.uuid();
            }
            PlayerSkinDrawer.draw(ctx, uuid == null ? DefaultSkinHelper.getSteve() : DefaultSkinHelper.getSkinTextures(uuid), px + 16, ry + 7, 16);
            Render2D.text(ctx, title, px + 38, ry + 6, Theme.TEXT, false);
            Render2D.text(ctx, sub, px + 38, ry + 17, Theme.TEXT_FAINT, false);
        }
        if (rowItems.size() > visibleRows) {
            int trackH = visibleRows * ROW_H;
            int barH = Math.max(12, trackH * visibleRows / rowItems.size());
            int barY = listY + (trackH - barH) * scroll / Math.max(1, rowItems.size() - visibleRows);
            Render2D.roundRect(ctx, px + pw - 5, barY, 2, barH, 1, 0x60FFFFFF);
        }

        int fy = py + ph - 56;
        Render2D.text(ctx, renaming == null ? "Add account" : "Rename " + renaming.username(), px + 10, fy - 11, Theme.TEXT_DIM, false);
        if (!error.isEmpty()) Render2D.text(ctx, error, px + 10, fy + 22, Theme.DANGER, false);
        Render2D.text(ctx, "Works in singleplayer and on servers that allow offline mode.", px + 10, py + ph - 14, Theme.TEXT_FAINT, false);

        super.render(ctx, mx, my, delta);

        if (confirmDelete != null) {
            ctx.fill(0, 0, width, height, 0x90000000);
            int cw = 220, ch = 70, cx = (width - cw) / 2, cy = (height - ch) / 2;
            Paint.panel(ctx, cx, cy, cw, ch);
            Render2D.text(ctx, "Delete profile?", cx + 10, cy + 10, Theme.TEXT, false);
            Render2D.text(ctx, confirmDelete.label() + " will be removed.", cx + 10, cy + 22, Theme.TEXT_DIM, false);
            for (var c : children()) if (c instanceof KButton b) b.render(ctx, mx, my, delta);
        }
    }

    @Override public void close() { client.setScreen(parent); }
}
