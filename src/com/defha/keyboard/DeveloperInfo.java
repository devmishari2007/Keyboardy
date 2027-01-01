package com.defha.keyboard;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Calendar;

/**
 * Developer credits & contact ("معلوماتي"), shared style across the
 * Dev Mishari apps: WhatsApp card (name only), Telegram and Instagram
 * cards showing the username, then a YouTube / Telegram channel /
 * GitHub tile row. Links open in the user's own apps/browser; the app
 * itself needs no internet permission for this.
 */
public final class DeveloperInfo {
    private DeveloperInfo() {}

    private static final String WHATSAPP_URL = "https://wa.me/967784419191";
    private static final String TELEGRAM_URL = "https://t.me/TheLoneSpider";
    private static final String CHANNEL_URL = "https://t.me/TheLoneSpiderDev";
    private static final String INSTAGRAM_URL = "https://instagram.com/dev_mishari";
    private static final String YOUTUBE_URL = "https://youtube.com/@thelonespiderdev";

    private static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    private static TextView tv(Context c, String s, float size, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private static void open(Context c, String url, String label, boolean arabic) {
        try {
            c.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(c, arabic
                    ? "ما لقينا تطبيقًا يفتح " + label + " على هاتفك الآن."
                    : "No app on your phone could open " + label + " just now.",
                    Toast.LENGTH_SHORT).show();
        }
    }

    private static GradientDrawable cardBg(Context c, int fill, int border) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(c, 16));
        d.setStroke(Math.max(1, dp(c, 1)), border);
        return d;
    }

    private static ImageView icon(Context c, int res, String desc, int sizeDp) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(res);
        iv.setContentDescription(desc);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return iv;
    }

    /** Full-width contact card; username may be null (name only). */
    private static View contactCard(final Context c, final boolean arabic,
            int text, int muted, int fill, int border, int accent,
            int iconRes, String label, String username, final String url) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setLayoutDirection(arabic ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        r.setBackground(cardBg(c, fill, border));
        r.setPadding(dp(c, 12), dp(c, 10), dp(c, 12), dp(c, 10));
        r.setClickable(true);
        r.addView(icon(c, iconRes, label, 42));
        LinearLayout mid = new LinearLayout(c);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setPadding(dp(c, 12), 0, dp(c, 6), 0);
        if (username == null) {
            mid.addView(tv(c, label, 17, text, true));
        } else {
            mid.addView(tv(c, label, 13, muted, true));
            TextView v = tv(c, username, 17, text, true);
            v.setTextDirection(View.TEXT_DIRECTION_LTR);
            v.setSingleLine(true);
            mid.addView(v);
        }
        r.addView(mid, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(tv(c, arabic ? "فتح ‹" : "Open ›", 12, accent, true));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(c, 3), 0, dp(c, 3));
        r.setLayoutParams(lp);
        r.setOnClickListener(v -> open(c, url, label, arabic));
        return r;
    }

    private static View tile(final Context c, final boolean arabic,
            int text, int fill, int border,
            int iconRes, final String label, final String url) {
        LinearLayout t = new LinearLayout(c);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        t.setBackground(cardBg(c, fill, border));
        t.setPadding(dp(c, 6), dp(c, 10), dp(c, 6), dp(c, 10));
        t.setClickable(true);
        ImageView iv = icon(c, iconRes, label, 40);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(c, 40), dp(c, 40));
        ilp.gravity = Gravity.CENTER_HORIZONTAL;
        t.addView(iv, ilp);
        TextView n = tv(c, label, 12.5f, text, true);
        n.setGravity(Gravity.CENTER);
        n.setPadding(0, dp(c, 6), 0, 0);
        n.setSingleLine(true);
        t.addView(n);
        t.setOnClickListener(v -> open(c, url, label, arabic));
        return t;
    }

    /**
     * Builds the whole section in the host app's own colours.
     * githubRepo is this app's repository name under devmishari2007.
     */
    public static View build(Context c, boolean arabic, int text, int muted,
            int fill, int border, int accent, String githubRepo) {
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(arabic ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        col.addView(tv(c, arabic ? "معلوماتي" : "My info", 14, accent, true));
        col.addView(contactCard(c, arabic, text, muted, fill, border, accent,
                R.drawable.ic_social_whatsapp,
                arabic ? "واتساب" : "WhatsApp", null, WHATSAPP_URL));
        col.addView(contactCard(c, arabic, text, muted, fill, border, accent,
                R.drawable.ic_social_telegram,
                arabic ? "تيليغرام" : "Telegram", "@TheLoneSpider", TELEGRAM_URL));
        col.addView(contactCard(c, arabic, text, muted, fill, border, accent,
                R.drawable.ic_social_instagram,
                arabic ? "إنستغرام" : "Instagram", "@dev_mishari", INSTAGRAM_URL));
        LinearLayout tiles = new LinearLayout(c);
        tiles.setOrientation(LinearLayout.HORIZONTAL);
        tiles.setLayoutDirection(arabic ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        String[][] spec = {
            {arabic ? "يوتيوب" : "YouTube", YOUTUBE_URL},
            {arabic ? "قناة تيليغرام" : "Telegram channel", CHANNEL_URL},
            {"GitHub", "https://github.com/devmishari2007/" + githubRepo},
        };
        int[] icons = {R.drawable.ic_social_youtube,
                R.drawable.ic_social_telegram, R.drawable.ic_social_github};
        for (int i = 0; i < spec.length; i++) {
            View t = tile(c, arabic, text, fill, border, icons[i], spec[i][0], spec[i][1]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(i == 0 ? 0 : dp(c, 4), dp(c, 3),
                    i == spec.length - 1 ? 0 : dp(c, 4), dp(c, 3));
            t.setLayoutParams(lp);
            tiles.addView(t);
        }
        col.addView(tiles);
        TextView copy = tv(c, "© " + Calendar.getInstance().get(Calendar.YEAR)
                + " Dev Mishari", 12, muted, true);
        copy.setGravity(Gravity.CENTER);
        copy.setPadding(0, dp(c, 10), 0, 0);
        col.addView(copy);
        TextView legal = tv(c, arabic
                ? "أيقونات الواجهة: Material Symbols من Google — Apache-2.0"
                : "Interface icons: Material Symbols by Google — Apache-2.0",
                11, muted, false);
        legal.setGravity(Gravity.CENTER);
        legal.setPadding(0, dp(c, 4), 0, 0);
        col.addView(legal);
        return col;
    }
}
