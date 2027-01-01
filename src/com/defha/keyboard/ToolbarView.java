package com.defha.keyboard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** One of the two toolbars above the keys. Every icon is an imported
 *  Material Symbols (rounded) VectorDrawable (see MsIcons / NOTICE.md),
 *  tinted at runtime — nothing is hand-drawn in code. The En / ع language
 *  keys stay text, as they are language names. Items can be active
 *  (gold pill) or disabled (dim). */
public final class ToolbarView extends View {
    public interface Listener {
        void onToolbarItem(int id, boolean longPress);
        void onToolbarFeedback();
    }

    // edit toolbar ids
    public static final int ID_HIDE = 1;
    public static final int ID_SELECT_ALL = 2;
    public static final int ID_COPY = 3;
    public static final int ID_CUT = 4;
    public static final int ID_CURSOR_LEFT = 5;
    public static final int ID_CURSOR_RIGHT = 6;
    public static final int ID_PASTE = 7;
    public static final int ID_CLIP_HISTORY = 8;
    public static final int ID_SELECT_MODE = 9;
    // tools toolbar ids
    public static final int ID_SETTINGS = 11;
    public static final int ID_FACES = 12;
    public static final int ID_EMOJI = 13;
    public static final int ID_DIACRITICS = 14;
    public static final int ID_DECORATE = 15;
    public static final int ID_CLIPBOARD = 16;
    public static final int ID_GLOBE = 17;
    public static final int ID_LANG_EN = 18;
    public static final int ID_LANG_AR = 19;

    public static final class Item {
        public final int id;
        public boolean active;
        public boolean enabled = true;
        public float x, w;
        Item(int id) { this.id = id; }
    }

    private final List<Item> items = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final MsIcons icons;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Listener listener;
    private Prefs.Theme theme;
    private Item pressed;
    private boolean longFired;

    private final Runnable longRunnable = new Runnable() {
        @Override public void run() {
            if (pressed != null && pressed.enabled && listener != null) {
                longFired = true;
                listener.onToolbarItem(pressed.id, true);
                invalidate();
            }
        }
    };

    public ToolbarView(Context ctx, boolean editBar) {
        super(ctx);
        icons = new MsIcons(ctx);
        int[] ids = editBar
                ? new int[]{ID_HIDE, ID_SELECT_ALL, ID_COPY, ID_CUT,
                        ID_CURSOR_LEFT, ID_CURSOR_RIGHT, ID_PASTE,
                        ID_CLIP_HISTORY, ID_SELECT_MODE}
                : new int[]{ID_SETTINGS, ID_FACES, ID_EMOJI, ID_DIACRITICS,
                        ID_DECORATE, ID_CLIPBOARD, ID_GLOBE, ID_LANG_EN,
                        ID_LANG_AR};
        for (int id : ids) items.add(new Item(id));
    }

    public void setListener(Listener l) { listener = l; }

    public void configure(Prefs.Theme theme) {
        this.theme = theme;
        invalidate();
    }

    public Item item(int id) {
        for (Item i : items) if (i.id == id) return i;
        return null;
    }

    public void setState(int id, boolean active, boolean enabled) {
        Item i = item(id);
        if (i == null) return;
        if (i.active != active || i.enabled != enabled) {
            i.active = active;
            i.enabled = enabled;
            invalidate();
        }
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }
    private boolean royal() { return theme != null && "royal".equals(theme.id); }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), (int) dp(44));
    }

    private void layoutItems() {
        float w = getWidth();
        float each = w / Math.max(1, items.size());
        for (int i = 0; i < items.size(); i++) {
            items.get(i).x = i * each;
            items.get(i).w = each;
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (theme == null) return;
        layoutItems();
        float w = getWidth(), h = getHeight();
        // bar background: near-black with a gold hairline in royal theme
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(royal() ? Color.parseColor("#0D0C0A") : theme.suggestBg);
        canvas.drawRect(0, 0, w, h, paint);
        if (royal()) {
            // one quiet hairline only — no glow band over the tools
            paint.setColor(Color.argb(90, 138, 106, 42));
            canvas.drawRect(0, h - dp(1), w, h, paint);
        }
        for (Item item : items) drawItem(canvas, item, h);
    }

    private void drawItem(Canvas canvas, Item item, float h) {
        float cx = item.x + item.w / 2f;
        float cy = h / 2f;
        boolean isPressed = item == pressed;
        int ink = royal() ? Color.parseColor("#D9B45F") : theme.suggestText;
        if (item.active || isPressed) {
            // gold pill behind the active / pressed tool
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(item.active ? theme.accent : theme.pressed);
            float pw = Math.min(item.w - dp(6), dp(46));
            rect.set(cx - pw / 2f, dp(5), cx + pw / 2f, h - dp(5));
            canvas.drawRoundRect(rect, dp(9), dp(9), paint);
            if (item.active) ink = Color.parseColor("#191204");
        }
        if (!item.enabled) ink = Color.argb(90, Color.red(ink), Color.green(ink),
                Color.blue(ink));
        textPaint.setColor(ink);
        textPaint.setTextAlign(Paint.Align.CENTER);
        drawIcon(canvas, item.id, cx, cy, ink);
    }

    private void text(Canvas c, String s, float cx, float cy, float sizeDp) {
        textPaint.setTextSize(dp(sizeDp));
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        c.drawText(s, cx, cy - (fm.ascent + fm.descent) / 2f, textPaint);
    }

    /** Imported Material Symbols icon for each tool, one uniform size. */
    private void drawIcon(Canvas c, int id, float cx, float cy, int ink) {
        int res;
        switch (id) {
            case ID_HIDE: res = R.drawable.ic_ms_keyboard_hide; break;
            case ID_SELECT_ALL: res = R.drawable.ic_ms_select_all; break;
            case ID_COPY: res = R.drawable.ic_ms_content_copy; break;
            case ID_CUT: res = R.drawable.ic_ms_content_cut; break;
            case ID_CURSOR_LEFT: res = R.drawable.ic_ms_chevron_left; break;
            case ID_CURSOR_RIGHT: res = R.drawable.ic_ms_chevron_right; break;
            case ID_PASTE: res = R.drawable.ic_ms_content_paste; break;
            case ID_CLIP_HISTORY:
                res = R.drawable.ic_ms_content_paste_search; break;
            case ID_SELECT_MODE: res = R.drawable.ic_ms_edit_note; break;
            case ID_SETTINGS: res = R.drawable.ic_ms_settings; break;
            case ID_FACES:
                // honest built-in faces panel (no online GIF, no internet)
                res = R.drawable.ic_ms_sentiment_satisfied; break;
            case ID_EMOJI: res = R.drawable.ic_ms_add_reaction; break;
            case ID_DIACRITICS: res = R.drawable.ic_ms_spellcheck; break;
            case ID_DECORATE: res = R.drawable.ic_ms_auto_awesome; break;
            case ID_CLIPBOARD: res = R.drawable.ic_ms_assignment; break;
            case ID_GLOBE: res = R.drawable.ic_ms_globe; break;
            case ID_LANG_EN: text(c, "En", cx, cy, 16); return;
            case ID_LANG_AR: text(c, "ع", cx, cy, 19); return;
            default: return;
        }
        icons.draw(c, res, cx, cy, dp(23), ink);
    }

    private Item itemAt(float x) {
        layoutItems();
        for (Item i : items)
            if (x >= i.x && x < i.x + i.w) return i;
        return null;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                pressed = itemAt(event.getX());
                longFired = false;
                if (pressed != null && pressed.enabled) {
                    if (listener != null) listener.onToolbarFeedback();
                    handler.postDelayed(longRunnable, 480);
                }
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (pressed != null && itemAt(event.getX()) != pressed) {
                    handler.removeCallbacks(longRunnable);
                    pressed = null;
                    invalidate();
                }
                return true;
            }
            case MotionEvent.ACTION_UP: {
                handler.removeCallbacks(longRunnable);
                Item item = pressed;
                pressed = null;
                invalidate();
                if (item != null && item.enabled && !longFired && listener != null)
                    listener.onToolbarItem(item.id, false);
                return true;
            }
            case MotionEvent.ACTION_CANCEL: {
                handler.removeCallbacks(longRunnable);
                pressed = null;
                invalidate();
                return true;
            }
            default:
                return true;
        }
    }

    @Override protected void onDetachedFromWindow() {
        handler.removeCallbacksAndMessages(null);
        super.onDetachedFromWindow();
    }
}
