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

    /** A fresh tinted drawable sized for a Button compound drawable. */
    public Drawable sized(int resId, int tint, int sizePx) {
        Drawable d = context.getResources().getDrawable(resId, null).mutate();
        d.setTint(tint);
        d.setBounds(0, 0, sizePx, sizePx);
        return d;
    }
}
