package dev.krivetka.client.gui.widget;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

/**
 * Text field with KRIVETKA styling. Editing logic is vanilla; drawing, scrolling and
 * click-to-cursor mapping use the client font so text, caret and selection line up.
 */
public class KTextField extends TextFieldWidget {
    private final String placeholderText;
    private int bx, by, bw, bh;
    private int scroll;
    private long focusTime;

    public KTextField(TextRenderer tr, int x, int y, int w, int h, String placeholder) {
        super(tr, x + 6, y + (h - 8) / 2, w - 12, 9, Text.literal(placeholder));
        setDrawsBackground(false);
        setPlaceholder(Text.literal(placeholder).withColor(Theme.TEXT_FAINT & 0xFFFFFF));
        this.placeholderText = placeholder;
        this.bx = x; this.by = y; this.bw = w; this.bh = h;
    }

    public void setBox(int x, int y, int w, int h) {
        bx = x; by = y; bw = w; bh = h;
        setX(x + 6); setY(y + (h - 8) / 2); setWidth(w - 12);
    }

    @Override public void setFocused(boolean f) {
        if (f && !isFocused()) focusTime = Util.getMeasuringTimeMs();
        super.setFocused(f);
    }

    private int innerW() { return Math.max(4, bw - 12); }

    /** Keeps the caret visible inside the field, measured with the client font. */
    private void fixScroll() {
        String t = getText();
        int cur = Math.min(getCursor(), t.length());
        scroll = Math.max(0, Math.min(scroll, t.length()));
        if (cur < scroll) scroll = cur;
        while (scroll < cur && Render2D.width(t.substring(scroll, cur)) > innerW() - 2) scroll++;
        // pull back when there is free space on the right
        while (scroll > 0 && Render2D.width(t.substring(scroll - 1)) <= innerW() - 2) scroll--;
    }

    private int visibleEnd() {
        String t = getText();
        int end = scroll;
        while (end < t.length() && Render2D.width(t.substring(scroll, end + 1)) <= innerW()) end++;
        return end;
    }

    private int indexAt(double mx) {
        String t = getText();
        int rel = (int) Math.round(mx - (bx + 6));
        if (rel <= 0) return scroll;
        int end = visibleEnd();
        for (int i = scroll; i < end; i++) {
            int a = Render2D.width(t.substring(scroll, i));
            int b = Render2D.width(t.substring(scroll, i + 1));
            if (rel < (a + b) / 2) return i;
        }
        return end;
    }

    @Override public void onClick(Click click, boolean doubled) {
        int i = indexAt(click.x());
        if (doubled) {
            String t = getText();
            int s = i, e = i;
            while (s > 0 && !Character.isWhitespace(t.charAt(s - 1))) s--;
            while (e < t.length() && !Character.isWhitespace(t.charAt(e))) e++;
            setCursor(e, false);
            setSelectionEnd(s);
        } else {
            setCursor(i, false);
        }
    }

    @Override protected void onDrag(Click click, double dx, double dy) {
        setCursor(indexAt(click.x()), true);
    }

    @Override public void renderWidget(DrawContext ctx, int mx, int my, float delta) {
        if (!isVisible()) return;
        boolean hover = mx >= bx && mx < bx + bw && my >= by && my < by + bh;
        Render2D.roundRect(ctx, bx, by, bw, bh, Math.min(Theme.radius(), 4), hover && !isFocused() ? Theme.SURFACE_3 : Theme.SURFACE_2);
        if (isFocused()) Render2D.outline(ctx, bx, by, bw, bh, ColorUtil.withAlpha(Theme.accent(), 200));
        fixScroll();
        String t = getText();
        int tx = bx + 6;
        int ty = by + (bh - 8) / 2;
        ctx.enableScissor(bx + 2, by, bx + bw - 2, by + bh);
        if (t.isEmpty() && !isFocused()) {
            Render2D.text(ctx, Render2D.ellipsis(placeholderText, innerW()), tx, ty, Theme.TEXT_FAINT, false);
        } else {
            int end = visibleEnd();
            String vis = t.substring(scroll, end);
            int cur = Math.min(getCursor(), t.length());
            int sel = Math.max(0, Math.min(selectionEnd, t.length()));
            if (sel != cur) {
                int a = Math.max(scroll, Math.min(cur, sel)), b = Math.min(end, Math.max(cur, sel));
                if (b > a) {
                    int x0 = tx + Render2D.width(t.substring(scroll, a));
                    int x1 = tx + Render2D.width(t.substring(scroll, b));
                    ctx.fill(x0, ty - 1, x1, ty + 9, ColorUtil.withAlpha(Theme.accent(), 110));
                }
            }
            Render2D.text(ctx, vis, tx, ty, Theme.TEXT, false);
            if (isFocused() && (Util.getMeasuringTimeMs() - focusTime) / 500 % 2 == 0 && cur >= scroll && cur <= end) {
                int cx = tx + Render2D.width(t.substring(scroll, cur));
                ctx.fill(cx, ty - 1, cx + 1, ty + 9, Theme.accent());
            }
        }
        ctx.disableScissor();
    }
}
