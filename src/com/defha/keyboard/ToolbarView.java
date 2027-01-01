package com.defha.keyboard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** One of the two v3.0 toolbars above the keys. All icons are drawn
 *  here with canvas paths (our own artwork, no copied assets and no
 *  cheap text symbols). Items can be active (gold) or disabled (dim). */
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
    private final Path path = new Path();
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
            paint.setColor(Color.argb(46, 217, 164, 65));
            canvas.drawRect(0, 0, w, dp(10), paint);
            paint.setColor(Color.parseColor("#8A6A2A"));
            canvas.drawRect(0, h - dp(1), w, h, paint);
        }
        for (Item item : items) drawItem(canvas, item, h);
    }

    private void drawItem(Canvas canvas, Item item, float h) {
        float cx = item.x + item.w / 2f;
        float cy = h / 2f;
        boolean isPressed = item == pressed;
        int ink = royal() ? Color.parseColor("#E8C56E") : theme.suggestText;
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
        paint.setColor(ink);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.8f));
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        textPaint.setColor(ink);
        textPaint.setTextAlign(Paint.Align.CENTER);
        drawIcon(canvas, item.id, cx, cy);
        paint.setStyle(Paint.Style.FILL);
    }

    private void line(Canvas c, float x1, float y1, float x2, float y2) {
        c.drawLine(x1, y1, x2, y2, paint);
    }

    private void circle(Canvas c, float cx, float cy, float r) {
        c.drawCircle(cx, cy, r, paint);
    }

    private void rrect(Canvas c, float l, float t, float r, float b, float rad) {
        rect.set(l, t, r, b);
        c.drawRoundRect(rect, rad, rad, paint);
    }

    private void text(Canvas c, String s, float cx, float cy, float sizeDp) {
        textPaint.setTextSize(dp(sizeDp));
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        c.drawText(s, cx, cy - (fm.ascent + fm.descent) / 2f, textPaint);
    }

    private void drawIcon(Canvas c, int id, float cx, float cy) {
        float u = dp(1);
        switch (id) {
            case ID_HIDE: // X in a circle
                circle(c, cx, cy, 10 * u);
                line(c, cx - 4 * u, cy - 4 * u, cx + 4 * u, cy + 4 * u);
                line(c, cx + 4 * u, cy - 4 * u, cx - 4 * u, cy + 4 * u);
                break;
            case ID_SELECT_ALL: // dashed frame with corner ticks
                rrect(c, cx - 11 * u, cy - 8 * u, cx + 11 * u, cy + 8 * u, 2 * u);
                line(c, cx - 6 * u, cy, cx + 6 * u, cy);
                break;
            case ID_COPY: // two overlapping sheets
                rrect(c, cx - 4 * u, cy - 10 * u, cx + 10 * u, cy + 6 * u, 2 * u);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(royal() ? Color.parseColor("#0D0C0A") : theme.suggestBg);
                rect.set(cx - 11 * u, cy - 5 * u, cx + 5 * u, cy + 11 * u);
                c.drawRoundRect(rect, 2 * u, 2 * u, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(textPaint.getColor());
                rrect(c, cx - 11 * u, cy - 5 * u, cx + 5 * u, cy + 11 * u, 2 * u);
                break;
            case ID_CUT: // scissors
                circle(c, cx - 6 * u, cy + 7 * u, 3.4f * u);
                circle(c, cx + 6 * u, cy + 7 * u, 3.4f * u);
                line(c, cx - 4 * u, cy + 4 * u, cx + 8 * u, cy - 10 * u);
                line(c, cx + 4 * u, cy + 4 * u, cx - 8 * u, cy - 10 * u);
                break;
            case ID_CURSOR_LEFT:
                path.reset();
                path.moveTo(cx + 5 * u, cy - 9 * u);
                path.lineTo(cx - 6 * u, cy);
                path.lineTo(cx + 5 * u, cy + 9 * u);
                c.drawPath(path, paint);
                break;
            case ID_CURSOR_RIGHT:
                path.reset();
                path.moveTo(cx - 5 * u, cy - 9 * u);
                path.lineTo(cx + 6 * u, cy);
                path.lineTo(cx - 5 * u, cy + 9 * u);
                c.drawPath(path, paint);
                break;
            case ID_PASTE: // clipboard with plus
                rrect(c, cx - 9 * u, cy - 8 * u, cx + 9 * u, cy + 11 * u, 2 * u);
                rrect(c, cx - 4 * u, cy - 11 * u, cx + 4 * u, cy - 5 * u, 2 * u);
                line(c, cx, cy - 1 * u, cx, cy + 7 * u);
                line(c, cx - 4 * u, cy + 3 * u, cx + 4 * u, cy + 3 * u);
                break;
            case ID_CLIP_HISTORY: // clipboard with list lines
                rrect(c, cx - 9 * u, cy - 8 * u, cx + 9 * u, cy + 11 * u, 2 * u);
                rrect(c, cx - 4 * u, cy - 11 * u, cx + 4 * u, cy - 5 * u, 2 * u);
                line(c, cx - 5 * u, cy + 1 * u, cx + 5 * u, cy + 1 * u);
                line(c, cx - 5 * u, cy + 6 * u, cx + 5 * u, cy + 6 * u);
                break;
            case ID_SELECT_MODE: // pencil over a text frame
                rrect(c, cx - 11 * u, cy - 9 * u, cx + 6 * u, cy + 10 * u, 2 * u);
                line(c, cx - 7 * u, cy - 3 * u, cx + 2 * u, cy - 3 * u);
                line(c, cx - 7 * u, cy + 2 * u, cx - 1 * u, cy + 2 * u);
                path.reset();
                path.moveTo(cx + 2 * u, cy + 10 * u);
                path.lineTo(cx + 11 * u, cy + 1 * u);
                path.lineTo(cx + 7 * u, cy - 3 * u);
                path.lineTo(cx - 2 * u, cy + 6 * u);
                path.close();
                c.drawPath(path, paint);
                break;
            case ID_SETTINGS: // gear
                circle(c, cx, cy, 4 * u);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4;
                    line(c, cx + (float) Math.cos(a) * 6.5f * u,
                            cy + (float) Math.sin(a) * 6.5f * u,
                            cx + (float) Math.cos(a) * 10.5f * u,
                            cy + (float) Math.sin(a) * 10.5f * u);
                }
                break;
            case ID_FACES: // honest "وجوه" badge (built-in faces, no online GIF)
                rrect(c, cx - 16 * u, cy - 10 * u, cx + 16 * u, cy + 10 * u, 5 * u);
                text(c, "وجوه", cx, cy, 12);
                break;
            case ID_EMOJI: // smiley
                circle(c, cx, cy, 10 * u);
                paint.setStyle(Paint.Style.FILL);
                c.drawCircle(cx - 3.5f * u, cy - 2.5f * u, 1.5f * u, paint);
                c.drawCircle(cx + 3.5f * u, cy - 2.5f * u, 1.5f * u, paint);
                paint.setStyle(Paint.Style.STROKE);
                rect.set(cx - 5.5f * u, cy - 3 * u, cx + 5.5f * u, cy + 6 * u);
                c.drawArc(rect, 25, 130, false, paint);
                break;
            case ID_DIACRITICS: // ع with vowel marks
                text(c, "ع", cx, cy + 3 * u, 17);
                line(c, cx - 6 * u, cy - 10 * u, cx - 1 * u, cy - 13 * u);
                line(c, cx + 1 * u, cy - 13 * u, cx + 6 * u, cy - 10 * u);
                break;
            case ID_DECORATE:
                text(c, "a→\u200Eأ", cx, cy, 14);
                break;
            case ID_CLIPBOARD: // clipboard with scissors mark
                rrect(c, cx - 9 * u, cy - 8 * u, cx + 9 * u, cy + 11 * u, 2 * u);
                rrect(c, cx - 4 * u, cy - 11 * u, cx + 4 * u, cy - 5 * u, 2 * u);
                circle(c, cx - 3 * u, cy + 6 * u, 2.2f * u);
                circle(c, cx + 3 * u, cy + 6 * u, 2.2f * u);
                line(c, cx - 2 * u, cy + 4 * u, cx + 5 * u, cy - 3 * u);
                line(c, cx + 2 * u, cy + 4 * u, cx - 5 * u, cy - 3 * u);
                break;
            case ID_GLOBE:
                circle(c, cx, cy, 10 * u);
                rect.set(cx - 5 * u, cy - 10 * u, cx + 5 * u, cy + 10 * u);
                c.drawOval(rect, paint);
                line(c, cx - 10 * u, cy, cx + 10 * u, cy);
                break;
            case ID_LANG_EN:
                text(c, "En", cx, cy, 16);
                break;
            case ID_LANG_AR:
                text(c, "ع", cx, cy, 19);
                break;
            default:
                break;
        }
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
