package com.defha.keyboard;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;

/** The keyboard surface.
 *
 *  Smoothness rules (v2.0):
 *  - characters commit on touch DOWN, not on release;
 *  - sliding the finger to a neighbouring letter replaces the committed
 *    character instead of typing a second one;
 *  - long-press alternates replace the committed character;
 *  - a swipe gesture first cancels the character committed on down;
 *  - delete repeats with acceleration;
 *  - key geometry is cached and only recomputed when layout/size/config
 *    changes; press feedback invalidates only the touched key area.
 *  Space (cursor drag) and the symbols key (long-press = settings) are the
 *  two deliberate exceptions that act on release. */
public final class KeyboardView extends View {
    public interface Listener {
        void onKey(Layouts.Key key);
        void onKeyUp(Layouts.Key key);
        void onAlternate(String text, boolean replaceCommitted);
        void onCancelCommitted(String text);
        void onSlideReplace(String oldText, Layouts.Key newKey);
        void onGesture(int direction);       // 0 left,1 right,2 up,3 down
        void onSpaceCursor(int steps);
        void onSpaceDragState(boolean dragging);
        void onPressFeedback();
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Listener listener;
    private Layouts.Layout layout;
    private Prefs.Theme theme;
    private Prefs prefs;
    private Bitmap bgBitmap;
    private int generation = 0;
    private boolean geometryDirty = true;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private Layouts.Key pressedKey;
    private Layouts.Key popupKey;
    private int popupIndex = -1;
    private boolean longPressFired;
    private boolean gestureFired;
    private boolean spaceDragging;
    private boolean consumedByRebuild;
    private String committedText;      // text committed on down, if any
    private float downX, downY, lastX, lastY;
    private float spaceAccum;
    private int repeatCount;

    private final Runnable longPressRunnable = new Runnable() {
        @Override public void run() {
            if (pressedKey == null || gestureFired || consumedByRebuild) return;
            if (pressedKey.alternates != null && pressedKey.alternates.length > 0
                    && prefs.getBool(Prefs.POPUP_ALT, true)) {
                longPressFired = true;
                popupKey = pressedKey;
                popupIndex = 0;
                invalidate();
            } else if (pressedKey.action == Layouts.A_SHIFT) {
                longPressFired = true;
                if (listener != null) listener.onAlternate("\u0001caps", false);
            }
        }
    };

    private final Runnable repeatRunnable = new Runnable() {
        @Override public void run() {
            if (pressedKey == null || !pressedKey.repeat || consumedByRebuild) return;
            repeatCount++;
            if (listener != null) listener.onKey(pressedKey);
            // accelerate: 90ms -> 30ms
            long delay = Math.max(30, 90 - repeatCount * 4L);
            handler.postDelayed(this, delay);
        }
    };

    public KeyboardView(Context ctx) {
        super(ctx);
        setWillNotDraw(false);
    }

    public void setListener(Listener l) { listener = l; }

    public void configure(Layouts.Layout layout, Prefs.Theme theme, Prefs prefs, Bitmap bg) {
        this.layout = layout;
        this.theme = theme;
        this.prefs = prefs;
        this.bgBitmap = bg;
        pressedKey = null;
        popupKey = null;
        committedText = null;
        generation++;
        geometryDirty = true;
        requestLayout();
        invalidate();
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    private boolean isLandscape() {
        return getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
    }

    private float rowHeightPx() {
        float h = dp(prefs != null ? prefs.rowHeightDp() : 54);
        if (isLandscape() && prefs != null && prefs.landscapeShrink()) h *= 0.72f;
        float factor = layout != null ? layout.totalHeightFactor() : 4f;
        float maxTotal = getResources().getDisplayMetrics().heightPixels * 0.64f;
        if (h * factor > maxTotal) h = maxTotal / factor;
        return h;
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        float factor = layout != null ? layout.totalHeightFactor() : 4f;
        int height = (int) (rowHeightPx() * factor + dp(6));
        setMeasuredDimension(width, height);
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        geometryDirty = true;
    }

    /** Board geometry: full width, one-hand (right/left), or split halves. */
    private void layoutKeys() {
        if (layout == null || !geometryDirty || getWidth() == 0) return;
        geometryDirty = false;
        float width = getWidth();
        float rowH = rowHeightPx();
        float boardX = dp(3);
        float boardW = width - dp(6);
        boolean split = false;
        if (prefs != null && prefs.boardMode() != 0 && !isLandscape()) {
            boardW = (width - dp(6)) * prefs.boardWidthPct() / 100f;
            if (prefs.boardMode() == 1) boardX = width - dp(3) - boardW; // right
        } else if (prefs != null && isLandscape() && prefs.landscapeSplit()) {
            split = true;
        }
        float y = dp(3);
        for (Layouts.Row row : layout.rows) {
            float totalWeight = 0;
            for (Layouts.Key k : row.keys) totalWeight += k.weight;
            float x = 0; // logical offset inside the board
            float rh = rowH * row.heightFactor;
            for (Layouts.Key k : row.keys) {
                float kw = boardW * k.weight / totalWeight;
                float logicalX = x;
                float drawW = kw;
                if (split) {
                    // map each half of the row onto its half of the screen,
                    // leaving a thumb gap in the middle
                    float centerFrac = (x + kw / 2f) / boardW;
                    float half = boardW * 0.44f;
                    float gap = boardW * 0.12f;
                    if (centerFrac < 0.5f) {
                        logicalX = (x / (boardW / 2f)) * half;
                        drawW = kw / (boardW / 2f) * half;
                    } else {
                        logicalX = half + gap
                                + ((x - boardW / 2f) / (boardW / 2f)) * half;
                        drawW = kw / (boardW / 2f) * half;
                    }
                }
                if (layout.rtl) {
                    k.x = boardX + boardW - logicalX - drawW;
                } else {
                    k.x = boardX + logicalX;
                }
                k.y = y;
                k.w = drawW;
                k.h = rh;
                x += kw;
            }
            y += rh;
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (layout == null || theme == null) return;
        layoutKeys();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(theme.bg);
        canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
        if (bgBitmap != null && !bgBitmap.isRecycled()) {
            paint.setAlpha((int) (255 * prefs.bgOpacity() / 100f));
            RectF dst = new RectF(0, 0, getWidth(), getHeight());
            canvas.drawBitmap(bgBitmap, null, dst, paint);
            paint.setAlpha(255);
            int dim = (int) (255 * prefs.bgDim() / 100f);
            if (dim > 0) {
                paint.setColor(Color.argb(dim, 0, 0, 0));
                canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
            }
        }
        float gapH = dp(prefs.gapHDp()) / 2f;
        float gapV = dp(prefs.gapVDp()) / 2f;
        float corner = dp(prefs.cornerDp());
        float fontScale = prefs.fontScalePct() / 100f;
        textPaint.setTextAlign(Paint.Align.CENTER);
        hintPaint.setTextAlign(Paint.Align.CENTER);
        hintPaint.setColor(theme.hint);
        hintPaint.setTextSize(dp(10) * fontScale * prefs.hintScalePct() / 100f);

        for (Layouts.Row row : layout.rows) {
            for (Layouts.Key k : row.keys) {
                boolean pressed = k == pressedKey && popupKey == null;
                int fill = k.accent ? theme.accent : (k.func ? theme.keyFunc : theme.key);
                if (pressed) fill = theme.pressed;
                paint.setColor(fill);
                rect.set(k.x + gapH, k.y + gapV, k.x + k.w - gapH, k.y + k.h - gapV);
                canvas.drawRoundRect(rect, corner, corner, paint);

                int textColor = k.accent ? Color.WHITE : theme.text;
                textPaint.setColor(textColor);
                float size = dp(k.label.length() > 3 ? 13 : 20) * fontScale;
                if (k.action == Layouts.A_SPACE) size = dp(13) * fontScale;
                if (k.smallText) size = dp(15) * fontScale;
                textPaint.setTextSize(size);
                String label = k.label;
                float maxW = k.w - dp(8);
                if (textPaint.measureText(label) > maxW) {
                    // shrink first, then ellipsize
                    float scaled = size * maxW / textPaint.measureText(label);
                    if (scaled >= dp(10)) {
                        textPaint.setTextSize(scaled);
                    } else {
                        textPaint.setTextSize(dp(11) * fontScale);
                        int count = textPaint.breakText(label, true, maxW, null);
                        if (count < label.length())
                            label = label.substring(0, Math.max(1, count - 1)) + "…";
                    }
                }
                Paint.FontMetrics fm = textPaint.getFontMetrics();
                float cy = k.y + k.h / 2f - (fm.ascent + fm.descent) / 2f;
                canvas.drawText(label, k.x + k.w / 2f, cy, textPaint);

                if (prefs.showHints() && k.hint != null && k.hint.length() > 0) {
                    float hx = layout.rtl ? k.x + dp(9) : k.x + k.w - dp(9);
                    canvas.drawText(k.hint, hx, k.y + dp(13), hintPaint);
                } else if (prefs.showHints() && k.alternates != null
                        && k.alternates.length > 0 && k.action == Layouts.A_CHAR
                        && !k.smallText) {
                    paint.setColor(theme.hint);
                    float dx = layout.rtl ? k.x + dp(7) : k.x + k.w - dp(7);
                    canvas.drawCircle(dx, k.y + dp(8), dp(1.6f), paint);
                }
            }
        }
        drawPreview(canvas);
        drawPopup(canvas);
    }

    private void drawPreview(Canvas canvas) {
        if (pressedKey == null || popupKey != null || gestureFired) return;
        if (!prefs.preview()) return;
        Layouts.Key k = pressedKey;
        if (k.action != Layouts.A_CHAR && k.action != Layouts.A_DOT) return;
        if (k.smallText) return;
        float pw = Math.max(k.w * 1.15f, dp(48));
        float ph = dp(56);
        float px = clamp(k.x + k.w / 2f - pw / 2f, dp(2), getWidth() - pw - dp(2));
        float py = k.y - ph - dp(6);
        if (py < dp(2)) py = k.y + k.h + dp(6);
        paint.setColor(theme.accent);
        rect.set(px, py, px + pw, py + ph);
        canvas.drawRoundRect(rect, dp(12), dp(12), paint);
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(dp(28) * prefs.fontScalePct() / 100f);
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        canvas.drawText(k.label, px + pw / 2f, py + ph / 2f - (fm.ascent + fm.descent) / 2f,
                textPaint);
    }

    private void drawPopup(Canvas canvas) {
        if (popupKey == null || popupKey.alternates == null) return;
        String[] alts = popupKey.alternates;
        float cell = popupCellWidth();
        float pw = cell * alts.length;
        float ph = dp(54);
        float px = popupLeft();
        float py = popupKey.y - ph - dp(8);
        if (py < dp(2)) py = popupKey.y + popupKey.h + dp(8);
        paint.setColor(theme.key);
        rect.set(px - dp(4), py - dp(4), px + pw + dp(4), py + ph + dp(4));
        canvas.drawRoundRect(rect, dp(12), dp(12), paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1));
        paint.setColor(theme.hint);
        canvas.drawRoundRect(rect, dp(12), dp(12), paint);
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < alts.length; i++) {
            float cx = px + cell * i;
            if (i == popupIndex) {
                paint.setColor(theme.accent);
                rect.set(cx + dp(2), py + dp(2), cx + cell - dp(2), py + ph - dp(2));
                canvas.drawRoundRect(rect, dp(9), dp(9), paint);
                textPaint.setColor(Color.WHITE);
            } else {
                textPaint.setColor(theme.text);
            }
            textPaint.setTextSize(dp(alts[i].length() > 2 ? 13 : 20));
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            canvas.drawText(alts[i], cx + cell / 2f,
                    py + ph / 2f - (fm.ascent + fm.descent) / 2f, textPaint);
        }
    }

    private float popupCellWidth() {
        if (popupKey == null) return dp(46);
        float cell = Math.max(dp(46), popupKey.w);
        int n = popupKey.alternates.length;
        if (cell * n > getWidth() - dp(8)) cell = (getWidth() - dp(8)) / n;
        return cell;
    }

    private float popupLeft() {
        float pw = popupCellWidth() * popupKey.alternates.length;
        return clamp(popupKey.x + popupKey.w / 2f - pw / 2f, dp(2),
                Math.max(dp(2), getWidth() - pw - dp(2)));
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private Layouts.Key keyAt(float x, float y) {
        if (layout == null) return null;
        layoutKeys();
        for (Layouts.Row row : layout.rows)
            for (Layouts.Key k : row.keys)
                if (x >= k.x && x < k.x + k.w && y >= k.y && y < k.y + k.h) return k;
        return null;
    }

    private void invalidateKey(Layouts.Key k) {
        if (k == null) { invalidate(); return; }
        int pad = (int) dp(70);
        invalidate((int) k.x - pad, (int) k.y - pad,
                (int) (k.x + k.w) + pad, (int) (k.y + k.h) + pad);
    }

    private boolean actsOnDown(Layouts.Key k) {
        return k.action != Layouts.A_SPACE && k.action != Layouts.A_SYMBOLS;
    }

    private boolean isCommittable(Layouts.Key k) {
        return k.action == Layouts.A_CHAR || k.action == Layouts.A_DOT;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN: {
                downX = lastX = event.getX();
                downY = lastY = event.getY();
                gestureFired = false;
                longPressFired = false;
                spaceDragging = false;
                consumedByRebuild = false;
                spaceAccum = 0;
                repeatCount = 0;
                popupKey = null;
                committedText = null;
                pressedKey = keyAt(downX, downY);
                if (pressedKey != null) {
                    if (listener != null) listener.onPressFeedback();
                    handler.postDelayed(longPressRunnable,
                            prefs != null ? prefs.longPressMs() : 320);
                    if (pressedKey.repeat) {
                        handler.postDelayed(repeatRunnable, 360);
                    }
                    if (actsOnDown(pressedKey)) {
                        int gen = generation;
                        Layouts.Key key = pressedKey;
                        if (isCommittable(key))
                            committedText = key.text != null ? key.text : key.label;
                        if (listener != null) listener.onKey(key);
                        if (generation != gen) {
                            // layout rebuilt under the finger (shift/lang/…)
                            consumedByRebuild = true;
                            handler.removeCallbacks(longPressRunnable);
                            handler.removeCallbacks(repeatRunnable);
                        }
                    }
                }
                invalidateKey(pressedKey);
                return true;
            }
            case MotionEvent.ACTION_POINTER_DOWN: {
                // rollover typing: a second finger commits its key at once
                int idx = event.getActionIndex();
                Layouts.Key key = keyAt(event.getX(idx), event.getY(idx));
                if (key != null && isCommittable(key) && listener != null) {
                    listener.onPressFeedback();
                    listener.onKey(key);
                }
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                float x = event.getX(), y = event.getY();
                float dx = x - downX, dy = y - downY;
                if (pressedKey != null && pressedKey.repeat
                        && keyAt(x, y) != pressedKey) {
                    handler.removeCallbacks(repeatRunnable);
                }
                if (popupKey != null) {
                    float cell = popupCellWidth();
                    int idx = (int) ((x - popupLeft()) / cell);
                    idx = Math.max(0, Math.min(popupKey.alternates.length - 1, idx));
                    if (idx != popupIndex) { popupIndex = idx; invalidate(); }
                    lastX = x; lastY = y;
                    return true;
                }
                if (pressedKey != null && pressedKey.action == Layouts.A_SPACE
                        && prefs.spaceCursor() && Math.abs(dx) > dp(14)) {
                    if (!spaceDragging && listener != null) listener.onSpaceDragState(true);
                    spaceDragging = true;
                    handler.removeCallbacks(longPressRunnable);
                    float step = dp(14);
                    spaceAccum += x - lastX;
                    int steps = (int) (spaceAccum / step);
                    if (steps != 0) {
                        spaceAccum -= steps * step;
                        if (listener != null) listener.onSpaceCursor(steps);
                    }
                    lastX = x; lastY = y;
                    return true;
                }
                if (!gestureFired && !longPressFired && !consumedByRebuild
                        && pressedKey != null && pressedKey.action == Layouts.A_CHAR) {
                    float threshold = dp(72) * 100f
                            / Math.max(50, prefs.gestureSensitivity());
                    if (Math.abs(dx) > threshold || Math.abs(dy) > threshold) {
                        gestureFired = true;
                        handler.removeCallbacks(longPressRunnable);
                        int dir;
                        if (Math.abs(dx) >= Math.abs(dy)) dir = dx < 0 ? 0 : 1;
                        else dir = dy < 0 ? 2 : 3;
                        Layouts.Key old = pressedKey;
                        String cancel = committedText;
                        pressedKey = null;
                        committedText = null;
                        invalidateKey(old);
                        if (listener != null) {
                            if (cancel != null) listener.onCancelCommitted(cancel);
                            listener.onGesture(dir);
                        }
                        lastX = x; lastY = y;
                        return true;
                    }
                    // slide between letter keys: replace, don't double-type
                    Layouts.Key under = keyAt(x, y);
                    if (under != null && under != pressedKey
                            && under.action == Layouts.A_CHAR && !under.smallText
                            && committedText != null && committedText.length() <= 2) {
                        Layouts.Key old = pressedKey;
                        String oldText = committedText;
                        pressedKey = under;
                        committedText = under.text != null ? under.text : under.label;
                        handler.removeCallbacks(longPressRunnable);
                        handler.postDelayed(longPressRunnable,
                                prefs != null ? prefs.longPressMs() : 320);
                        if (listener != null) listener.onSlideReplace(oldText, under);
                        invalidateKey(old);
                        invalidateKey(under);
                    }
                }
                lastX = x; lastY = y;
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                handler.removeCallbacks(longPressRunnable);
                handler.removeCallbacks(repeatRunnable);
                boolean cancelled = action == MotionEvent.ACTION_CANCEL;
                if (spaceDragging && listener != null) listener.onSpaceDragState(false);
                if (!cancelled && popupKey != null && popupIndex >= 0
                        && popupIndex < popupKey.alternates.length) {
                    String chosen = popupKey.alternates[popupIndex];
                    boolean replace = committedText != null;
                    Layouts.Key key = pressedKey;
                    popupKey = null;
                    pressedKey = null;
                    committedText = null;
                    invalidate();
                    if (listener != null) {
                        listener.onAlternate(chosen, replace);
                        listener.onKeyUp(key);
                    }
                    return true;
                }
                Layouts.Key key = pressedKey;
                boolean wasLong = longPressFired;
                boolean wasGesture = gestureFired;
                boolean wasSpaceDrag = spaceDragging;
                boolean wasConsumed = consumedByRebuild;
                pressedKey = null;
                popupKey = null;
                committedText = null;
                spaceDragging = false;
                invalidateKey(key);
                if (!cancelled && key != null && !wasLong && !wasGesture
                        && !wasSpaceDrag && !wasConsumed && !actsOnDown(key)) {
                    // space / symbols act on release
                    Layouts.Key upKey = keyAt(event.getX(), event.getY());
                    if (listener != null)
                        listener.onKey(upKey != null && upKey.action == key.action
                                ? upKey : key);
                }
                if (listener != null && key != null) listener.onKeyUp(key);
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
