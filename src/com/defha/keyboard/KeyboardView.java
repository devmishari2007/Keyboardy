package com.defha.keyboard;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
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
        void onSpaceSwipeLanguage();         // swipe on space: switch language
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
    private final MsIcons icons;

    private Layouts.Key pressedKey;
    private Layouts.Key popupKey;
    private int popupIndex = -1;
    private boolean longPressFired;
    private boolean gestureFired;
    private boolean spaceDragging;
    private boolean spaceSwipeFired;
    private boolean consumedByRebuild;
    private String committedText;      // text committed on down, if any
    private float downX, downY, lastX, lastY;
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
            } else if (pressedKey.action == Layouts.A_SPACE) {
                // microphone drawn on the space bar: long-press = voice input
                longPressFired = true;
                if (listener != null) listener.onAlternate("\u0001voice", false);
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
        icons = new MsIcons(ctx);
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
        float h = dp(prefs != null ? prefs.rowHeightDp() : 56);
        if (isLandscape() && prefs != null && prefs.landscapeShrink()) h *= 0.72f;
        float factor = layout != null ? layout.totalHeightFactor() : 4f;
        float maxTotal = getResources().getDisplayMetrics().heightPixels * 0.64f;
        if (h * factor > maxTotal) h = maxTotal / factor;
        return h;
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        float factor = layout != null ? layout.totalHeightFactor() : 4f;
        int height = (int) (rowHeightPx() * factor + dp(4));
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
        float boardX = dp(2);
        float boardW = width - dp(4);
        boolean split = false;
        if (prefs != null && prefs.boardMode() != 0 && !isLandscape()) {
            boardW = (width - dp(4)) * prefs.boardWidthPct() / 100f;
            if (prefs.boardMode() == 1) boardX = width - dp(2) - boardW; // right
        } else if (prefs != null && isLandscape() && prefs.landscapeSplit()) {
            split = true;
        }
        float y = dp(2);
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

    private boolean royal() { return theme != null && "royal".equals(theme.id); }

    /** Key label typeface: user font-style choice (settings grid). */
    private Typeface keyTypeface(Layouts.Key k) {
        boolean bold = royal() && k.label.length() <= 2;
        switch (prefs != null ? prefs.fontStyle() : 0) {
            case 1: return bold ? Typeface.create(Typeface.SERIF, Typeface.BOLD)
                    : Typeface.SERIF;
            case 2: return bold ? Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    : Typeface.MONOSPACE;
            case 3: return Typeface.DEFAULT_BOLD;
            default: return bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT;
        }
    }

    private static int lighten(int color, float f) {
        int r = Color.red(color), g = Color.green(color), b = Color.blue(color);
        r += (int) ((255 - r) * f);
        g += (int) ((255 - g) * f);
        b += (int) ((255 - b) * f);
        return Color.rgb(r, g, b);
    }

    private static int darken(int color, float f) {
        return Color.rgb((int) (Color.red(color) * (1 - f)),
                (int) (Color.green(color) * (1 - f)),
                (int) (Color.blue(color) * (1 - f)));
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (layout == null || theme == null) return;
        layoutKeys();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(theme.bg);
        canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
        if (royal() && bgBitmap == null) {
            // diagonal gold sheen over near-black, light enough to stay
            // behind the letters
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.BUTT);
            float w = getWidth(), h = getHeight();
            paint.setColor(Color.argb(22, 217, 164, 65));
            paint.setStrokeWidth(dp(26));
            canvas.drawLine(w * 0.08f, h, w * 0.52f, 0, paint);
            canvas.drawLine(w * 0.72f, h, w * 1.05f, 0, paint);
            paint.setColor(Color.argb(40, 232, 197, 110));
            paint.setStrokeWidth(dp(2));
            canvas.drawLine(w * 0.20f, h, w * 0.62f, 0, paint);
            canvas.drawLine(w * 0.86f, h, w * 1.12f, 0, paint);
            paint.setStyle(Paint.Style.FILL);
        }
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
        float corner = Math.max(dp(prefs.cornerDp()), royal() ? dp(7) : 0);
        float fontScale = prefs.fontScalePct() / 100f;
        textPaint.setTextAlign(Paint.Align.CENTER);
        hintPaint.setTextAlign(Paint.Align.CENTER);
        hintPaint.setColor(theme.hint);
        hintPaint.setTextSize(dp(9.5f) * fontScale * prefs.hintScalePct() / 100f);

        for (Layouts.Row row : layout.rows) {
            for (Layouts.Key k : row.keys) {
                boolean pressed = k == pressedKey && popupKey == null;
                boolean goldKey = k.gold || (k.accent && k.action == Layouts.A_ENTER);
                int fill;
                if (pressed) fill = theme.pressed;
                else if (goldKey) fill = theme.accent;
                else if (k.accent) fill = theme.accent;
                else fill = k.func ? theme.keyFunc : theme.key;
                rect.set(k.x + gapH, k.y + gapV, k.x + k.w - gapH, k.y + k.h - gapV);
                paint.setStyle(Paint.Style.FILL);
                if (royal()) {
                    // soft drop shadow so keys sit on the board
                    paint.setColor(Color.argb(130, 0, 0, 0));
                    RectF shadow = new RectF(rect.left, rect.top + dp(1.6f),
                            rect.right, rect.bottom + dp(1.6f));
                    canvas.drawRoundRect(shadow, corner, corner, paint);
                    // glossy vertical gradient: lit top, deep bottom
                    int top, mid, bottom;
                    if (pressed && !goldKey) {
                        top = Color.parseColor("#57431F");
                        mid = Color.parseColor("#45351A");
                        bottom = Color.parseColor("#2E2310");
                    } else if (goldKey || k.accent) {
                        top = Color.parseColor("#F4D27E");
                        mid = Color.parseColor("#DFAF45");
                        bottom = Color.parseColor("#A87B24");
                    } else if (k.func) {
                        top = Color.parseColor("#2B251B");
                        mid = Color.parseColor("#1E1A13");
                        bottom = Color.parseColor("#100E0A");
                    } else {
                        top = Color.parseColor("#29231A");
                        mid = Color.parseColor("#171410");
                        bottom = Color.parseColor("#0C0B09");
                    }
                    paint.setShader(new LinearGradient(0, rect.top, 0, rect.bottom,
                            new int[]{top, mid, bottom},
                            new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
                    canvas.drawRoundRect(rect, corner, corner, paint);
                    paint.setShader(null);
                    // top sheen line
                    paint.setColor(Color.argb(goldKey ? 50 : 26, 255, 244, 210));
                    RectF sheen = new RectF(rect.left + dp(1.5f), rect.top + dp(1),
                            rect.right - dp(1.5f), rect.top + rect.height() * 0.32f);
                    canvas.drawRoundRect(sheen, corner, corner, paint);
                    // clear gold border (v3.1 was too washed-out)
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(dp(1.1f));
                    paint.setShader(new LinearGradient(0, rect.top, 0, rect.bottom,
                            goldKey ? Color.parseColor("#8A6825")
                                    : Color.parseColor("#D9B45F"),
                            goldKey ? Color.parseColor("#5E4715")
                                    : Color.parseColor("#8A6D2B"),
                            Shader.TileMode.CLAMP));
                    canvas.drawRoundRect(rect, corner, corner, paint);
                    paint.setShader(null);
                    paint.setStyle(Paint.Style.FILL);
                } else {
                    paint.setColor(fill);
                    canvas.drawRoundRect(rect, corner, corner, paint);
                }
                if (!royal() && (goldKey || k.accent)) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(dp(1));
                    paint.setColor(darken(fill, 0.25f));
                    canvas.drawRoundRect(rect, corner, corner, paint);
                    paint.setStyle(Paint.Style.FILL);
                }

                int textColor;
                if (goldKey) {
                    // black on gold (royal) / readable on other accents
                    double lum = 0.299 * Color.red(fill) + 0.587 * Color.green(fill)
                            + 0.114 * Color.blue(fill);
                    textColor = lum > 110 ? Color.parseColor("#191204") : Color.WHITE;
                } else if (k.accent) {
                    textColor = royal() ? Color.parseColor("#191204") : Color.WHITE;
                } else {
                    textColor = theme.text;
                }
                if (pressed && royal() && !goldKey) textColor = Color.parseColor("#F5DE9E");
                textPaint.setColor(textColor);

                if (drawKeyIcon(canvas, k, textColor)) {
                    // icon keys still show their hint below
                } else {
                    float size = dp(k.label.length() > 3 ? 13 : 20.5f) * fontScale;
                    if (k.action == Layouts.A_SPACE) size = dp(13) * fontScale;
                    if (k.smallText) size = dp(15) * fontScale;
                    if (k.label.length() == 2) size = dp(16) * fontScale;
                    textPaint.setTextSize(size);
                    textPaint.setTypeface(keyTypeface(k));
                    String label = k.label;
                    // v4.2: Arabic glyph ink (ض/ش…) is wider than its
                    // advance on narrow 11-key rows, so keep a real
                    // inset and always scale the glyph to fit inside
                    // the key instead of clipping its edges.
                    float maxW = k.w - dp(10);
                    float measured = textPaint.measureText(label);
                    if (measured > maxW && measured > 0) {
                        float scaled = size * maxW / measured;
                        if (scaled >= dp(10) || label.length() <= 2) {
                            textPaint.setTextSize(Math.max(scaled, dp(9)));
                        } else {
                            textPaint.setTextSize(dp(11) * fontScale);
                            int count = textPaint.breakText(label, true, maxW, null);
                            if (count < label.length())
                                label = label.substring(0, Math.max(1, count - 1)) + "…";
                        }
                    }
                    Paint.FontMetrics fm = textPaint.getFontMetrics();
                    float cy = k.y + k.h / 2f - (fm.ascent + fm.descent) / 2f;
                    if (royal() && k.hint != null && k.hint.length() > 0)
                        cy += dp(3);
                    canvas.drawText(label, k.x + k.w / 2f, cy, textPaint);
                }

                if (prefs.showHints() && k.hint != null && k.hint.length() > 0) {
                    hintPaint.setColor(goldKey ? darken(theme.accent, 0.45f)
                            : theme.hint);
                    float hx = royal() ? k.x + k.w / 2f
                            : (layout.rtl ? k.x + dp(9) : k.x + k.w - dp(9));
                    canvas.drawText(k.hint, hx, k.y + dp(12), hintPaint);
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

    /** Special keys use imported Material Symbols icons (see MsIcons /
     *  NOTICE.md), tinted to the key ink — black on gold keys. Returns
     *  true when the key was fully drawn as an icon. */
    private boolean drawKeyIcon(Canvas canvas, Layouts.Key k, int ink) {
        float cx = k.x + k.w / 2f;
        float cy = k.y + k.h / 2f;
        switch (k.action) {
            case Layouts.A_DELETE:
                icons.draw(canvas, R.drawable.ic_ms_backspace, cx, cy, dp(24), ink);
                return true;
            case Layouts.A_SHIFT:
                if ("⇧".equals(k.label)) {
                    icons.draw(canvas, R.drawable.ic_ms_shift, cx, cy, dp(24), ink);
                    return true;
                }
                if ("⇪".equals(k.label)) {
                    icons.draw(canvas, R.drawable.ic_ms_keyboard_capslock,
                            cx, cy, dp(24), ink);
                    return true;
                }
                return false; // أبجد / diacritics layers keep their text label
            case Layouts.A_ENTER:
                if (!"↵".equals(k.label)) return false;
                icons.draw(canvas, R.drawable.ic_ms_keyboard_return,
                        cx, cy, dp(24), ink);
                return true;
            case Layouts.A_LANG:
                icons.draw(canvas, R.drawable.ic_ms_globe, cx, cy, dp(24), ink);
                return true;
            case Layouts.A_EMOJI:
                icons.draw(canvas, R.drawable.ic_ms_sentiment_satisfied,
                        cx, cy, dp(24), ink);
                return true;
            case Layouts.A_LEFT:
                icons.draw(canvas, R.drawable.ic_ms_chevron_left, cx, cy, dp(24), ink);
                return true;
            case Layouts.A_RIGHT:
                icons.draw(canvas, R.drawable.ic_ms_chevron_right, cx, cy, dp(24), ink);
                return true;
            case Layouts.A_SPACE: {
                // The space bar shows the current language name (العربية /
                // English) with a small microphone beside it. Tap = space,
                // swipe left/right = switch language, long-press = voice.
                String label = k.label == null ? "" : k.label;
                if (label.length() == 0) {
                    icons.draw(canvas, R.drawable.ic_ms_mic, cx, cy, dp(24), ink);
                    return true;
                }
                textPaint.setColor(ink);
                textPaint.setTypeface(Typeface.DEFAULT_BOLD);
                textPaint.setTextSize(dp(15) * prefs.fontScalePct() / 100f);
                float tw = textPaint.measureText(label);
                Paint.FontMetrics fm = textPaint.getFontMetrics();
                float ty = cy - (fm.ascent + fm.descent) / 2f;
                icons.draw(canvas, R.drawable.ic_ms_mic,
                        cx - tw / 2f - dp(18), cy, dp(22), ink);
                canvas.drawText(label, cx + dp(8), ty, textPaint);
                return true;
            }
            default:
                return false;
        }
    }

    private void drawPreview(Canvas canvas) {
        if (pressedKey == null || popupKey != null || gestureFired) return;
        if (!prefs.preview()) return;
        Layouts.Key k = pressedKey;
        if (k.action != Layouts.A_CHAR && k.action != Layouts.A_DOT) return;
        if (k.smallText) return;
        float pw = Math.max(k.w * 1.3f, dp(54));
        float ph = dp(62);
        float px = clamp(k.x + k.w / 2f - pw / 2f, dp(2), getWidth() - pw - dp(2));
        float py = k.y - ph - dp(6);
        if (py < dp(2)) py = k.y + k.h + dp(6);
        paint.setColor(royal() ? Color.parseColor("#171410") : theme.accent);
        rect.set(px, py, px + pw, py + ph);
        canvas.drawRoundRect(rect, dp(12), dp(12), paint);
        if (royal()) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1.4f));
            paint.setColor(theme.accent);
            canvas.drawRoundRect(rect, dp(12), dp(12), paint);
            paint.setStyle(Paint.Style.FILL);
        }
        textPaint.setColor(royal() ? theme.text : Color.WHITE);
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);
        textPaint.setTextSize(dp(31) * prefs.fontScalePct() / 100f);
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        canvas.drawText(k.label, px + pw / 2f, py + ph / 2f - (fm.ascent + fm.descent) / 2f,
                textPaint);
    }

    // v4.4: long-press popup as a big gold-framed grid (dot-key
    // diacritics/symbols 8x2, @ domains 2x3, letter alternates one row).
    private int popupCols() {
        if (popupKey == null || popupKey.alternates == null) return 1;
        if (popupKey.popupCols > 0)
            return Math.min(popupKey.popupCols, popupKey.alternates.length);
        return popupKey.alternates.length;
    }

    private int popupRows() {
        if (popupKey == null || popupKey.alternates == null) return 1;
        int cols = popupCols();
        return (popupKey.alternates.length + cols - 1) / cols;
    }

    private float popupCellWidth() {
        if (popupKey == null) return dp(46);
        int cols = popupCols();
        float maxCell = cols <= 2 ? dp(170) : dp(52);
        float cell = Math.min(maxCell, (getWidth() - dp(16)) / cols);
        if (popupKey.popupCols == 0)
            cell = Math.max(dp(46), Math.min(cell, Math.max(dp(46), popupKey.w)));
        return cell;
    }

    private float popupCellHeight() {
        return popupRows() > 1 ? dp(56) : dp(54);
    }

    private float popupLeft() {
        float pw = popupCellWidth() * popupCols();
        return clamp(popupKey.x + popupKey.w / 2f - pw / 2f, dp(4),
                Math.max(dp(4), getWidth() - pw - dp(4)));
    }

    private float popupTop() {
        float ph = popupCellHeight() * popupRows();
        float py = popupKey.y - ph - dp(10);
        if (py < dp(2)) py = popupKey.y + popupKey.h + dp(10);
        return py;
    }

    /** Popup cell index at a point, or -1 when outside the popup. */
    private int popupIndexAt(float x, float y) {
        if (popupKey == null || popupKey.alternates == null) return -1;
        float px = popupLeft(), py = popupTop();
        float cellW = popupCellWidth(), cellH = popupCellHeight();
        int col = (int) ((x - px) / cellW);
        int row = (int) ((y - py) / cellH);
        if (col < 0 || col >= popupCols() || row < 0 || row >= popupRows())
            return -1;
        int idx = row * popupCols() + col;
        return idx < popupKey.alternates.length ? idx : -1;
    }

    private void drawPopup(Canvas canvas) {
        if (popupKey == null || popupKey.alternates == null) return;
        String[] alts = popupKey.alternates;
        float cellW = popupCellWidth(), cellH = popupCellHeight();
        float pw = cellW * popupCols(), ph = cellH * popupRows();
        float px = popupLeft(), py = popupTop();
        // gold frame, dark cells — like the reference popup
        paint.setColor(Color.parseColor("#14100A"));
        rect.set(px - dp(5), py - dp(5), px + pw + dp(5), py + ph + dp(5));
        canvas.drawRoundRect(rect, dp(14), dp(14), paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(2.2f));
        paint.setColor(theme.accent);
        canvas.drawRoundRect(rect, dp(14), dp(14), paint);
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < alts.length; i++) {
            int col = i % popupCols(), row = i / popupCols();
            float cx = px + cellW * col, cy = py + cellH * row;
            paint.setColor(Color.parseColor("#1D180F"));
            rect.set(cx + dp(2), cy + dp(2), cx + cellW - dp(2), cy + cellH - dp(2));
            canvas.drawRoundRect(rect, dp(10), dp(10), paint);
            if (i == popupIndex) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(2f));
                paint.setColor(theme.accent);
                canvas.drawRoundRect(rect, dp(10), dp(10), paint);
                paint.setStyle(Paint.Style.FILL);
            }
            String label = popupKey.altLabels != null
                    && i < popupKey.altLabels.length
                    ? popupKey.altLabels[i] : alts[i];
            textPaint.setColor(theme.text);
            textPaint.setTypeface(Typeface.DEFAULT_BOLD);
            textPaint.setTextSize(dp(label.length() > 4 ? 16
                    : label.length() > 2 ? 19 : 23));
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            canvas.drawText(label, cx + cellW / 2f,
                    cy + cellH / 2f - (fm.ascent + fm.descent) / 2f, textPaint);
        }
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
        // space, symbols and 123 act on release so their long-press
        // (voice / settings / big number pad) can fire first
        return k.action != Layouts.A_SPACE && k.action != Layouts.A_SYMBOLS
                && k.action != Layouts.A_SYMBOLS2;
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
                spaceSwipeFired = false;
                consumedByRebuild = false;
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
                    int idx = popupIndexAt(x, y);
                    if (idx != popupIndex) { popupIndex = idx; invalidate(); }
                    lastX = x; lastY = y;
                    return true;
                }
                if (pressedKey != null && pressedKey.action == Layouts.A_SPACE
                        && Math.abs(dx) > dp(24)
                        && Math.abs(dx) > Math.abs(dy) * 1.5f) {
                    // swipe on the space bar switches language (Samsung
                    // style) — never moves the cursor or the keyboard.
                    // One switch per swipe, past a clear 48dp threshold,
                    // and the release writes no space.
                    spaceDragging = true;
                    handler.removeCallbacks(longPressRunnable);
                    float density = getResources().getDisplayMetrics().density;
                    if (Logic.spaceSwipeSwitches(dx / density, dy / density,
                            spaceSwipeFired)) {
                        spaceSwipeFired = true;
                        if (listener != null) listener.onSpaceSwipeLanguage();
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
                    if (prefs.slideReplace() && under != null && under != pressedKey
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
                if (!cancelled && popupKey != null
                        && popupIndexAt(event.getX(), event.getY()) < 0) {
                    // released outside the popup: close, insert nothing
                    Layouts.Key key = pressedKey;
                    popupKey = null;
                    pressedKey = null;
                    committedText = null;
                    invalidate();
                    if (listener != null) listener.onKeyUp(key);
                    return true;
                }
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
