package com.defha.keyboard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;

import java.util.HashMap;
import java.util.Map;

/** Imported Material Symbols (rounded) icons, bundled as VectorDrawable
 *  resources (res/drawable/ic_ms_*.xml) so they work fully offline.
 *  Material Symbols by Google, Apache License 2.0 — see NOTICE.md and
 *  licenses/Apache-2.0.txt. No interface icon is drawn by hand in code;
 *  this helper only loads, tints and places the imported artwork. */
public final class MsIcons {
    private final Context context;
    private final Map<Integer, Drawable> cache = new HashMap<>();
    private final Map<Long, Drawable> sizedCache = new HashMap<>();

    public MsIcons(Context context) {
        this.context = context;
    }

    /** A tinted copy of the icon, cached per resource. The same drawable
     *  instance is re-tinted on each call, so draw it before asking for
     *  the same resource in another colour. */
    public Drawable get(int resId, int tint) {
        Drawable d = cache.get(resId);
        if (d == null) {
            d = context.getResources().getDrawable(resId, null).mutate();
            cache.put(resId, d);
        }
        d.setTint(tint);
        return d;
    }

    /** Draws the icon centred at (cx, cy) with the given pixel size. */
    public void draw(Canvas canvas, int resId, float cx, float cy,
                     float sizePx, int tint) {
        Drawable d = get(resId, tint);
        int half = Math.round(sizePx / 2f);
        int x = Math.round(cx);
        int y = Math.round(cy);
        d.setBounds(x - half, y - half, x - half + Math.round(sizePx),
                y - half + Math.round(sizePx));
        d.draw(canvas);
    }

    /** A tinted drawable sized for a button, cached per
     *  resource+tint+size (v4.6: panel rebuilds no longer reload and
     *  re-mutate the same vector artwork dozens of times). */
    public Drawable sized(int resId, int tint, int sizePx) {
        long key = ((long) resId << 42) ^ ((long) (tint & 0xffffff) << 12) ^ sizePx;
        Drawable d = sizedCache.get(key);
        if (d == null) {
            d = context.getResources().getDrawable(resId, null).mutate();
            d.setTint(tint);
            d.setBounds(0, 0, sizePx, sizePx);
            if (sizedCache.size() > 256) sizedCache.clear();
            sizedCache.put(key, d);
        }
        return d;
    }
}
