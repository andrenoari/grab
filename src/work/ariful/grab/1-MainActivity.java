package work.ariful.grab;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import com.yausername.youtubedl_android.YoutubeDL;
import com.yausername.ffmpeg.FFmpeg;
import com.yausername.youtubedl_android.YoutubeDLRequest;
import com.yausername.youtubedl_android.YoutubeDLResponse;
import kotlin.Unit;
import kotlin.jvm.functions.Function3;

import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {

    // One UI palette, applied per theme at startup
    int ACC, ACC_ON, ACC_CONT, NAV_PILL, NAV_ICON;
    int BG, SURF, SURF2, SURF3, TXT, MUT;
    boolean dark = false, m3 = false;
    static int sTab = 0;
    float R(float r) { return m3 && r < 40 ? Math.min(r + 6, 32) : r; }

    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    SharedPreferences prefs;
    LinearLayout root, homeView, libView, setView;
    EditText urlBox, searchBox, serverBox;
    LinearLayout cardActive, detectWrap;
    View detectDot;
    TextView detectText, statusLine, storageLine, testStatus, actTitle, actSub, btnCancel;
    ProgressBar progBar;
    LinearLayout libList;
    boolean forceAudio = false, busy = false, cancelFlag = false;
    String vq = "best", af = "mp3", abr = "320", container = "mp4", imgfmt = "orig";
    NotificationManager nm;
    TextView engineStatus;
    File ytdlDir;
    LinearLayout queueWrap;
    Job current = null;
    final java.util.ArrayDeque<Job> queue = new java.util.ArrayDeque<>();

    void applyTheme() {
        dark = prefs.getString("theme", "light").equals("dark");
        m3 = prefs.getString("design", "oneui").equals("m3e");
        if (m3) {
            // Material 3 Expressive: tonal purple, big shapes, container surfaces
            if (dark) {
                BG = 0xFF141218; SURF = 0xFF211F26; SURF2 = 0xFF2B2930; SURF3 = 0xFF4A4458;
                TXT = 0xFFE6E0E9; MUT = 0xFFCAC4D0;
                ACC = 0xFFD0BCFF; ACC_ON = 0xFF381E72; ACC_CONT = 0xFF4F378B;
                NAV_PILL = 0xFF4A4458; NAV_ICON = 0xFFE8DEF8;
            } else {
                BG = 0xFFFEF7FF; SURF = 0xFFF3EDF7; SURF2 = 0xFFE7E0EC; SURF3 = 0xFFE8DEF8;
                TXT = 0xFF1D1B20; MUT = 0xFF49454F;
                ACC = 0xFF6750A4; ACC_ON = 0xFFFFFFFF; ACC_CONT = 0xFFEADDFF;
                NAV_PILL = 0xFFE8DEF8; NAV_ICON = 0xFF1D192B;
            }
        } else if (dark) {
            BG = 0xFF000000; SURF = 0xFF1B1B1D; SURF2 = 0xFF2A2A2C; SURF3 = 0xFF3A3A3E;
            TXT = 0xFFF4F4F4; MUT = 0xFF9B9BA1;
            ACC = 0xFF3E91FF; ACC_ON = 0xFFFFFFFF; ACC_CONT = 0x333E91FF;
            NAV_PILL = 0x333E91FF; NAV_ICON = ACC;
        } else {
            BG = 0xFFF6F6F6; SURF = 0xFFFFFFFF; SURF2 = 0xFFEEEEEE; SURF3 = 0xFFFFFFFF;
            TXT = 0xFF161616; MUT = 0xFF7B7B7B;
            ACC = 0xFF3E91FF; ACC_ON = 0xFFFFFFFF; ACC_CONT = 0x1A3E91FF;
            NAV_PILL = 0x263E91FF; NAV_ICON = ACC;
        }
        try {
            getWindow().setStatusBarColor(BG);
            getWindow().setNavigationBarColor(m3 ? SURF : BG);
            View d = getWindow().getDecorView();
            int f = d.getSystemUiVisibility();
            if (dark) f &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            else f |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) {
                if (dark) f &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                else f |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            d.setSystemUiVisibility(f);
        } catch (Exception ignored) {}
    }

    int RED_TXT() { return dark ? 0xFFFF8A80 : 0xFFB3261E; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try {
                java.io.PrintWriter pw = new java.io.PrintWriter(new java.io.File(getFilesDir(), "crash.txt"));
                e.printStackTrace(pw); pw.close();
            } catch (Exception ignored) {}
            android.os.Process.killProcess(android.os.Process.myPid());
        });
        try {
            java.io.File cf = new java.io.File(getFilesDir(), "crash.txt");
            if (cf.exists() && cf.length() > 0) {
                java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader(cf));
                StringBuilder sb = new StringBuilder(); String ln;
                while ((ln = br.readLine()) != null) sb.append(ln).append('\n');
                br.close();
                if (sb.length() > 0) {
                    TextView ctv = new TextView(this);
                    ctv.setText(sb.length() > 3500 ? sb.substring(0, 3500) : sb.toString());
                    ctv.setTextSize(10); ctv.setTextColor(0xFF161616); ctv.setPadding(dp(14), dp(14), dp(14), dp(14));
                    android.widget.ScrollView csv = new android.widget.ScrollView(this);
                    csv.addView(ctv);
                    new AlertDialog.Builder(this).setTitle("last crash").setView(csv)
                            .setPositiveButton("OK", (d, w) -> cf.delete()).show();
                }
            }
        } catch (Exception ignored) {}
        prefs = getSharedPreferences("grab", MODE_PRIVATE);
        applyTheme();
        vq = prefs.getString("vq", "best"); af = prefs.getString("af", "mp3");
        container = prefs.getString("container", "mp4"); imgfmt = prefs.getString("imgfmt", "orig");
        nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        File extDir = getExternalFilesDir(null);
        ytdlDir = new File(extDir != null ? extDir : getFilesDir(), "ytdl");
        ytdlDir.mkdirs();
        NotificationChannel ch = new NotificationChannel("dl", "Downloads", NotificationManager.IMPORTANCE_LOW);
        nm.createNotificationChannel(ch);
        new Thread(() -> engineInit(), "grab-init").start();
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 7);
        }
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        FrameLayout body = new FrameLayout(this);
        homeView = buildHome();
        libView = buildLibrary();
        setView = buildSettings();
        body.addView(homeView, new FrameLayout.LayoutParams(-1, -1));
        body.addView(libView, new FrameLayout.LayoutParams(-1, -1));
        body.addView(setView, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout dock = buildDock();
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));
        View hairline = new View(this);
        hairline.setBackgroundColor(m3 ? SURF : SURF2);
        root.addView(hairline, new LinearLayout.LayoutParams(-1, dp(1)));
        root.addView(dock);
        setContentView(root);
        showTab(sTab);
        Intent i = getIntent();
        if (i != null && Intent.ACTION_SEND.equals(i.getAction()) && i.getStringExtra(Intent.EXTRA_TEXT) != null) {
            urlBox.setText(i.getStringExtra(Intent.EXTRA_TEXT));
            if (prefs.getString("sharegrab", "on").equals("on")) {
                urlBox.post(() -> {
                    String r = urlBox.getText().toString().trim();
                    if (r.length() > 0) { enqueue(r, false); urlBox.setText(""); }
                });
            }
        }
    }

    // ---------- shared widgets ----------

    LinearLayout card(Context c, int radius, int pad, int bg) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(bg); g.setCornerRadius(dp(R(radius)));
        l.setBackground(g);
        l.setPadding(dp(pad), dp(pad), dp(pad), dp(pad));
        return l;
    }

    GradientDrawable round(int bg, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(bg); g.setCornerRadius(dp(R(radius)));
        return g;
    }

    TextView label(String t, float sp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(t); tv.setTextSize(sp); tv.setTextColor(color);
        tv.setTypeface(null, bold ? Typeface.BOLD : Typeface.NORMAL);
        return tv;
    }

    TextView sectionTitle(String t) {
        if (m3) return label(t, 14, ACC, true);
        TextView tv = label(t.toUpperCase(Locale.US), 12, MUT, true);
        tv.setLetterSpacing(0.06f);
        return tv;
    }

    /** big One UI screen header: huge title, small subtitle */
    LinearLayout screenHeader(String title, String sub) {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.VERTICAL);
        h.addView(space(m3 ? 36 : 40));
        TextView ht = label(title, m3 ? 40 : 34, TXT, true);
        if (m3) ht.setLetterSpacing(-0.02f);
        h.addView(ht);
        if (sub != null) {
            h.addView(space(m3 ? 4 : 2));
            h.addView(label(sub, m3 ? 16 : 15, MUT, false));
        }
        h.addView(space(m3 ? 22 : 18));
        return h;
    }

    TextView chip(String t, boolean filled) {
        TextView tv = new TextView(this);
        tv.setText(t); tv.setTextSize(14); tv.setGravity(Gravity.CENTER);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setTextColor(filled ? ACC_ON : TXT);
        tv.setBackground(round(filled ? ACC : SURF2, 40));
        tv.setPadding(dp(12), 0, dp(12), 0);
        return tv;
    }

    /** One UI primary button: filled pill, centered icon + label */
    LinearLayout primaryBtn(String text, IconView.T icon) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.HORIZONTAL);
        b.setGravity(Gravity.CENTER);
        final GradientDrawable pbg = new GradientDrawable();
        pbg.setColor(ACC); pbg.setCornerRadius(dp(m3 ? 20 : 28));
        b.setBackground(pbg);
        if (m3) {
            // expressive shape morph: rounded square at rest, full pill while pressed
            b.setOnTouchListener((vw, ev) -> {
                int a = ev.getAction();
                if (a == android.view.MotionEvent.ACTION_DOWN) pbg.setCornerRadius(dp(40));
                else if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL) pbg.setCornerRadius(dp(20));
                return false;
            });
        }
        if (icon != null) {
            IconView iv = new IconView(this, icon, ACC_ON, ACC, 20);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(20), dp(20));
            ip.setMargins(0, 0, dp(8), 0);
            b.addView(iv, ip);
        }
        TextView tv = label(text, m3 ? 18 : 16, ACC_ON, true);
        b.addView(tv);
        return b;
    }

    /** One UI segmented control: rounded track, white active segment */
    void segStyle(TextView seg, boolean sel) {
        if (m3) {
            seg.setTextColor(sel ? ACC_ON : TXT);
            seg.setTypeface(null, sel ? Typeface.BOLD : Typeface.NORMAL);
            seg.setBackground(round(sel ? ACC : SURF2, sel ? 20 : 8));
        } else {
            seg.setTextColor(sel ? TXT : MUT);
            seg.setTypeface(null, sel ? Typeface.BOLD : Typeface.NORMAL);
            seg.setBackground(sel ? round(SURF3, 18) : null);
        }
    }

    /** segmented control. One UI: rounded track with a raised active segment.
     *  Material 3 Expressive: connected button group, active button filled and fully round. */
    LinearLayout segmented(final String[] labs, final String[] vals, final String key) {
        final LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.HORIZONTAL);
        if (!m3) {
            wrap.setBackground(round(SURF2, 21));
            wrap.setPadding(dp(3), dp(3), dp(3), dp(3));
        }
        String cur = prefs.getString(key, vals[0]);
        boolean have = false;
        for (String val : vals) if (val.equals(cur)) have = true;
        final String cval = have ? cur : vals[0];
        for (int i = 0; i < labs.length; i++) {
            final String val = vals[i];
            TextView seg = new TextView(this);
            seg.setText(labs[i]); seg.setTextSize(m3 ? 14 : 13); seg.setGravity(Gravity.CENTER);
            segStyle(seg, val.equals(cval));
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, dp(m3 ? 44 : 34), 1f);
            if (m3) sp.setMargins(dp(i == 0 ? 0 : 2), 0, dp(i == labs.length - 1 ? 0 : 2), 0);
            seg.setLayoutParams(sp);
            seg.setOnClickListener(vv -> {
                prefs.edit().putString(key, val).apply();
                if (key.equals("design")) { recreate(); return; }
                for (int k = 0; k < wrap.getChildCount(); k++) {
                    segStyle((TextView) wrap.getChildAt(k), vals[k].equals(val));
                }
            });
            wrap.addView(seg);
        }
        return wrap;
    }

    /** One UI settings row: title (+ summary) left, switch right */
    LinearLayout switchRow(String name, String summary, final String key, boolean def) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, -2, 1f);
        cp.setMargins(0, 0, dp(12), 0);
        col.setLayoutParams(cp);
        col.addView(label(name, 16, TXT, false));
        if (summary != null) {
            col.addView(space(2));
            col.addView(label(summary, 13, MUT, false));
        }
        r.addView(col);
        final Switch sw = new Switch(this);
        sw.setShowText(false);
        sw.setChecked(prefs.getString(key, def ? "on" : "off").equals("on"));
        int[][] st = new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}};
        sw.setTrackTintList(new ColorStateList(st, new int[]{ACC, m3 ? SURF3 : SURF2}));
        sw.setThumbTintList(new ColorStateList(st, m3 ? new int[]{ACC_ON, MUT} : new int[]{0xFFFFFFFF, dark ? 0xFFC9C9CE : 0xFFFFFFFF}));
        sw.setOnCheckedChangeListener((b2, on) -> prefs.edit().putString(key, on ? "on" : "off").apply());
        r.addView(sw);
        r.setOnClickListener(vv -> sw.toggle());
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
        rp.setMargins(0, dp(6), 0, dp(6));
        r.setLayoutParams(rp);
        return r;
    }

    View space(int h) { View s = new View(this); s.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(h))); return s; }

    void toast(String t) { Toast.makeText(this, t, Toast.LENGTH_SHORT).show(); }

    // ---------- home ----------

    LinearLayout buildHome() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setBackgroundColor(BG);
        v.setPadding(dp(20), 0, dp(20), dp(16));
        v.addView(screenHeader("Grab", "Paste a link. Get the file."));

        ScrollView sc = new ScrollView(this);
        sc.setVerticalScrollBarEnabled(false);
        sc.setClipToPadding(false);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        sc.addView(col, new ScrollView.LayoutParams(-1, -2));
        queueWrap = new LinearLayout(this);
        queueWrap.setOrientation(LinearLayout.VERTICAL);
        col.addView(queueWrap);

        // recent section header
        LinearLayout rh = new LinearLayout(this);
        rh.setOrientation(LinearLayout.HORIZONTAL);
        rh.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rhp = new LinearLayout.LayoutParams(-1, -2);
        rhp.setMargins(dp(2), dp(14), dp(2), dp(8));
        rh.setLayoutParams(rhp);
        TextView rht = label("Recent", 14, TXT, true);
        rh.addView(rht, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView seeAll = label("Library", 13, ACC, true);
        seeAll.setPadding(dp(8), dp(4), dp(8), dp(4));
        seeAll.setOnClickListener(vv -> showTab(1));
        rh.addView(seeAll);
        col.addView(rh);

        LinearLayout recentList = new LinearLayout(this);
        recentList.setOrientation(LinearLayout.VERTICAL);
        col.addView(recentList);
        v.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1f));
        v.addView(space(12));

        // pinned to the bottom: url field, detect pill, download button
        LinearLayout uc = card(this, 28, 6, SURF);
        uc.setOrientation(LinearLayout.HORIZONTAL);
        uc.setGravity(Gravity.CENTER_VERTICAL);
        IconView iv = new IconView(this, IconView.T.PASTE, MUT, SURF, 22);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(22), dp(22));
        ip.setMargins(dp(8), 0, 0, 0);
        uc.addView(iv, ip);
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(0, -2, 1f);
        ep.setMargins(dp(10), 0, dp(6), 0);
        urlBox = new EditText(this);
        urlBox.setHint("Paste or type a link");
        urlBox.setHintTextColor(MUT);
        urlBox.setTextColor(TXT);
        urlBox.setTextSize(15);
        urlBox.setBackground(null);
        urlBox.setSingleLine(true);
        urlBox.setLayoutParams(ep);
        urlBox.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b2, int d) {}
            public void onTextChanged(CharSequence c, int a, int b2, int d) { updateDetect(); }
            public void afterTextChanged(Editable e) {}
        });
        uc.addView(urlBox);
        TextView paste = chip("Paste", false);
        paste.setTextColor(ACC);
        uc.addView(paste, new LinearLayout.LayoutParams(-2, dp(32)));
        paste.setOnClickListener(vv -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null && cm.getPrimaryClip() != null && cm.getPrimaryClip().getItemAt(0) != null) {
                CharSequence t = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
                if (t != null && t.length() > 0) { urlBox.setText(t.toString().trim()); toast("pasted"); }
                else toast("clipboard is empty");
            }
        });
        v.addView(uc);

        // platform detection pill, hidden until a link is typed
        detectWrap = new LinearLayout(this);
        detectWrap.setOrientation(LinearLayout.HORIZONTAL);
        detectWrap.setGravity(Gravity.CENTER_VERTICAL);
        detectWrap.setBackground(round(SURF, 18));
        detectWrap.setPadding(dp(12), dp(7), dp(12), dp(7));
        LinearLayout.LayoutParams dp2 = new LinearLayout.LayoutParams(-2, -2);
        dp2.setMargins(dp(4), dp(10), 0, 0);
        detectWrap.setLayoutParams(dp2);
        detectWrap.setVisibility(View.GONE);
        detectDot = new View(this);
        detectDot.setBackground(round(ACC, 99));
        detectWrap.addView(detectDot, new LinearLayout.LayoutParams(dp(9), dp(9)));
        detectText = label("", 13, TXT, false);
        LinearLayout.LayoutParams dtp = new LinearLayout.LayoutParams(-2, -2);
        dtp.setMargins(dp(8), 0, 0, 0);
        detectWrap.addView(detectText, dtp);
        v.addView(detectWrap);
        v.addView(space(10));

        LinearLayout dl = primaryBtn("Download", IconView.T.DOWNLOAD);
        dl.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(m3 ? 64 : 56)));
        dl.setOnClickListener(vv -> { forceAudio = false; startDownload(); });
        dl.setOnLongClickListener(vv -> { forceAudio = true; toast("ripping the audio from this link"); startDownload(); return true; });
        v.addView(dl);

        v.setTag(R.id.tag_list, recentList);
        return v;
    }

    // ---------- platform detection ----------

    static final String[] DIRECT_EXT = {"mp4","webm","mkv","mov","m4a","mp3","ogg","opus","wav","flac","aac","pdf","jpg","jpeg","png","gif","zip","apk"};

    // community servers, tried in order, no keys. custom server (if set) goes first
    static final String[] OPEN_SERVERS = {"https://co.otomir23.me"};

    String[] detect(String raw) {
        if (raw == null || raw.trim().length() == 0) return null;
        String s = raw.trim();
        if (!s.contains("://")) s = "https://" + s;
        String host; String path;
        try { URL u = new URL(s); host = u.getHost() == null ? "" : u.getHost(); path = u.getPath() == null ? "" : u.getPath(); }
        catch (Exception e) { return new String[]{"invalid link", "" + MUT}; }
        host = host.toLowerCase(Locale.US);
        if (host.contains("youtu")) return new String[]{"YouTube detected", "#EF5350"};
        if (host.contains("instagram")) return new String[]{"Instagram detected", "#E1306C"};
        if (host.contains("tiktok")) return new String[]{"TikTok detected", "#25F4EE"};
        if (host.contains("x.com") || host.contains("twitter")) return new String[]{"X detected", "#E8ECF1"};
        if (host.contains("soundcloud")) return new String[]{"SoundCloud detected", "#FF7700"};
        if (host.contains("reddit")) return new String[]{"Reddit detected", "#FF4500"};
        if (host.contains("facebook") || host.contains("fb.watch")) return new String[]{"Facebook detected", "#1877F2"};
        if (host.contains("vimeo")) return new String[]{"Vimeo detected", "#1AB7EA"};
        if (host.contains("pinterest")) return new String[]{"Pinterest detected", "#E60023"};
        if (host.contains("tumblr")) return new String[]{"Tumblr detected", "#36465D"};
        if (host.contains("dailymotion")) return new String[]{"Dailymotion detected", "#0066DC"};
        if (host.contains("vk.com")) return new String[]{"VK detected", "#0077FF"};
        if (host.contains("bsky.app")) return new String[]{"Bluesky detected", "#1185FE"};
        String low = path.toLowerCase(Locale.US);
        for (String e : DIRECT_EXT) if (low.endsWith("." + e)) return new String[]{"direct file", "#8A93A0"};
        return new String[]{"link detected", "#8A93A0"};
    }

    static boolean isDirect(String raw) {
        if (raw == null) return false;
        String s = raw.trim(); if (!s.contains("://")) s = "https://" + s;
        String path;
        try { URL u = new URL(s); path = u.getPath() == null ? "" : u.getPath(); } catch (Exception e) { return false; }
        String low = path.toLowerCase(Locale.US);
        for (String e : DIRECT_EXT) if (low.endsWith("." + e)) return true;
        return false;
    }

    void updateDetect() {
        if (detectWrap == null) return;
        String[] d = detect(urlBox.getText().toString());
        if (d == null) { detectWrap.setVisibility(View.GONE); return; }
        detectWrap.setVisibility(View.VISIBLE);
        detectText.setText(d[0]);
        GradientDrawable g = (GradientDrawable) detectDot.getBackground();
        g.setColor(Color.parseColor(d[1]));
    }

    // ---------- library ----------

    LinearLayout buildLibrary() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setBackgroundColor(BG);
        v.setPadding(dp(20), 0, dp(20), dp(8));
        v.addView(screenHeader("Library", null));
        LinearLayout sc = card(this, 28, 10, SURF);
        sc.setOrientation(LinearLayout.HORIZONTAL);
        sc.setGravity(Gravity.CENTER_VERTICAL);
        IconView sv = new IconView(this, IconView.T.SEARCH, MUT, SURF, 20);
        LinearLayout.LayoutParams svp = new LinearLayout.LayoutParams(dp(20), dp(20));
        svp.setMargins(dp(6), 0, 0, 0);
        sc.addView(sv, svp);
        searchBox = new EditText(this);
        searchBox.setHint("Search downloads");
        searchBox.setHintTextColor(MUT); searchBox.setTextColor(TXT); searchBox.setTextSize(14);
        searchBox.setBackground(null); searchBox.setSingleLine(true);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(0, -2, 1f);
        sl.setMargins(dp(10), 0, 0, 0);
        searchBox.setLayoutParams(sl);
        searchBox.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b2, int d) {}
            public void onTextChanged(CharSequence c, int a, int b2, int d) { refreshLibrary(); }
            public void afterTextChanged(Editable e) {}
        });
        sc.addView(searchBox);
        v.addView(sc);
        v.addView(space(10));
        storageLine = label("", 13, MUT, false);
        LinearLayout.LayoutParams stp = new LinearLayout.LayoutParams(-2, -2);
        stp.setMargins(dp(4), 0, 0, 0);
        storageLine.setLayoutParams(stp);
        v.addView(storageLine);
        v.addView(space(10));
        ScrollView scr = new ScrollView(this);
        scr.setVerticalScrollBarEnabled(false);
        libList = new LinearLayout(this);
        libList.setOrientation(LinearLayout.VERTICAL);
        scr.addView(libList, new ScrollView.LayoutParams(-1, -2));
        v.addView(scr, new LinearLayout.LayoutParams(-1, 0, 1f));
        return v;
    }

    String humanSize(long n) {
        if (n <= 0) return "0 B";
        String[] u = {"B", "KB", "MB", "GB"};
        int i = 0; double d = n;
        while (d >= 1024 && i < 3) { d /= 1024; i++; }
        return (i == 0 ? String.valueOf(n) : String.format(Locale.US, "%.1f", d)) + " " + u[i];
    }

    String mimeFor(String name) {
        String low = name.toLowerCase(Locale.US);
        if (low.endsWith(".mp4") || low.endsWith(".m4v") || low.endsWith(".mov")) return "video/mp4";
        if (low.endsWith(".webm")) return "video/webm";
        if (low.endsWith(".mkv")) return "video/x-matroska";
        if (low.endsWith(".mp3")) return "audio/mpeg";
        if (low.endsWith(".m4a")) return "audio/mp4";
        if (low.endsWith(".ogg")) return "audio/ogg";
        if (low.endsWith(".opus")) return "audio/opus";
        if (low.endsWith(".wav")) return "audio/wav";
        if (low.endsWith(".flac")) return "audio/flac";
        if (low.endsWith(".pdf")) return "application/pdf";
        if (low.endsWith(".jpg") || low.endsWith(".jpeg")) return "image/jpeg";
        if (low.endsWith(".png")) return "image/png";
        if (low.endsWith(".gif")) return "image/gif";
        return "application/octet-stream";
    }

    IconView.T iconFor(String name) {
        String m = mimeFor(name);
        if (m.startsWith("video/")) return IconView.T.PLAY;
        if (m.startsWith("audio/")) return IconView.T.NOTE;
        return IconView.T.DOC;
    }

    void refreshLibrary() {
        if (libList == null) return;
        libList.removeAllViews();
        String q = searchBox == null ? "" : searchBox.getText().toString().toLowerCase(Locale.US);
        long total = 0; int count = 0; int shown = 0;
        try {
            String[] proj = {MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME,
                    MediaStore.Downloads.SIZE, MediaStore.Downloads.DATE_ADDED};
            android.database.Cursor c = getContentResolver().query(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI, proj,
                    MediaStore.MediaColumns.RELATIVE_PATH + " LIKE ?",
                    new String[]{"Download/Grab%"},
                    MediaStore.Downloads.DATE_ADDED + " DESC");
            if (c != null) {
                while (c.moveToNext()) {
                    long id = c.getLong(0);
                    String name = c.getString(1);
                    long size = c.getLong(2);
                    long added = c.getLong(3);
                    total += size; count++;
                    if (q.length() > 0 && !name.toLowerCase(Locale.US).contains(q)) continue;
                    libList.addView(libRow(id, name, size, added));
                    shown++;
                }
                c.close();
            }
        } catch (Exception ignored) {}
        String free;
        try {
            StatFs st = new StatFs(Environment.getDataDirectory().getPath());
            free = humanSize(st.getAvailableBytes()) + " free on device";
        } catch (Exception e) { free = ""; }
        storageLine.setText(count + (count == 1 ? " download" : " downloads") + " · " + humanSize(total)
                + (free.length() > 0 ? " · " + free : ""));
        if (shown == 0) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.setPadding(0, dp(48), 0, dp(48));
            IconView eic = new IconView(this, IconView.T.FOLDER, SURF2, BG, 56);
            empty.addView(eic, new LinearLayout.LayoutParams(dp(56), dp(56)));
            empty.addView(space(14));
            TextView et = label(q.length() > 0 ? "Nothing matches that search" : "Nothing here yet", 15, TXT, true);
            et.setGravity(Gravity.CENTER);
            empty.addView(et);
            empty.addView(space(4));
            TextView es = label(q.length() > 0 ? "try another name" : "grab something and it lands here", 13, MUT, false);
            es.setGravity(Gravity.CENTER);
            empty.addView(es);
            libList.addView(empty);
        }
    }

    LinearLayout libRow(final long id, final String name, final long size, final long added) {
        LinearLayout r = card(this, 24, 12, SURF);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout thumb = new FrameLayout(this);
        thumb.setBackground(round(SURF2, 18));
        android.widget.ImageView iv = new android.widget.ImageView(this);
        iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        thumb.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        IconView ic = new IconView(this, iconFor(name), MUT, SURF2, 22);
        thumb.addView(ic, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        r.addView(thumb, new LinearLayout.LayoutParams(dp(54), dp(54)));
        loadThumb(String.valueOf(id) + ":" + name, id, name, iv, ic);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -2, 1f);
        cl.setMargins(dp(12), 0, dp(8), 0);
        col.setLayoutParams(cl);
        TextView t1 = label(name, 15, TXT, false);
        t1.setMaxLines(1); t1.setEllipsize(android.text.TextUtils.TruncateAt.END);
        String ext = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toUpperCase(Locale.US) : "";
        String date = SimpleDateFormat.getDateInstance(SimpleDateFormat.SHORT, Locale.US).format(new Date(added * 1000L));
        col.addView(t1);
        col.addView(space(2));
        col.addView(label(ext + " · " + humanSize(size) + " · " + date, 12, MUT, false));
        r.addView(col);
        IconView more = new IconView(this, IconView.T.SHARE, MUT, SURF, 18);
        r.addView(more, new LinearLayout.LayoutParams(dp(18), dp(18)));
        r.setOnClickListener(vv -> {
            Uri uri = ContentUris(id);
            try {
                startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri, mimeFor(name))
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
            } catch (Exception e) { toast("no app can open this"); }
        });
        r.setOnLongClickListener(vv -> {
            new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle(name)
                    .setItems(new CharSequence[]{"Open", "Share", "Delete"}, (dlg, w) -> {
                        Uri uri = ContentUris(id);
                        if (w == 0) {
                            try { startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri, mimeFor(name)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)); }
                            catch (Exception e) { toast("no app can open this"); }
                        } else if (w == 1) {
                            Intent sh = new Intent(Intent.ACTION_SEND);
                            sh.setType(mimeFor(name)); sh.putExtra(Intent.EXTRA_STREAM, uri);
                            sh.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            startActivity(Intent.createChooser(sh, "Share"));
                        } else {
                            getContentResolver().delete(uri, null, null);
                            refreshLibrary(); toast("deleted");
                        }
                    }).show();
            return true;
        });
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
        rl.setMargins(0, 0, 0, dp(10));
        r.setLayoutParams(rl);
        return r;
    }

    Uri ContentUris(long id) { return ContentUrisHelper(id); }

    Uri ContentUrisHelper(long id) {
        return android.content.ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id);
    }

    // ---------- thumbnails ----------

    static final android.util.LruCache<String, android.graphics.Bitmap> THUMBS = new android.util.LruCache<String, android.graphics.Bitmap>(48);

    void loadThumb(final String key, final long id, final String name, final android.widget.ImageView iv, final IconView fallback) {
        android.graphics.Bitmap hit = THUMBS.get(key);
        if (hit != null) { iv.setImageBitmap(hit); fallback.setVisibility(View.GONE); return; }
        final Uri uri = ContentUrisHelper(id);
        new Thread(() -> {
            android.graphics.Bitmap b = null;
            try {
                String m = mimeFor(name);
                if (m.startsWith("video/")) {
                    android.media.MediaMetadataRetriever mm = new android.media.MediaMetadataRetriever();
                    mm.setDataSource(this, uri);
                    b = mm.getFrameAtTime(0, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                    mm.release();
                } else if (m.startsWith("audio/")) {
                    android.media.MediaMetadataRetriever mm = new android.media.MediaMetadataRetriever();
                    mm.setDataSource(this, uri);
                    byte[] art = mm.getEmbeddedPicture();
                    mm.release();
                    if (art != null) b = android.graphics.BitmapFactory.decodeByteArray(art, 0, art.length);
                } else if (m.startsWith("image/")) {
                    android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                    o.inJustDecodeBounds = true;
                    android.graphics.BitmapFactory.decodeStream(getContentResolver().openInputStream(uri), null, o);
                    o.inSampleSize = Math.max(1, Math.max(o.outWidth, o.outHeight) / 256);
                    o.inJustDecodeBounds = false;
                    b = android.graphics.BitmapFactory.decodeStream(getContentResolver().openInputStream(uri), null, o);
                }
            } catch (Exception e) { b = null; }
            if (b != null) THUMBS.put(key, b);
            final android.graphics.Bitmap fb = b;
            runOnUiThread(() -> {
                if (fb != null) { iv.setImageBitmap(fb); fallback.setVisibility(View.GONE); }
            });
        }, "grab-thumb").start();
    }

    // ---------- settings ----------

    LinearLayout buildSettings() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setBackgroundColor(BG);
        v.setPadding(dp(20), 0, dp(20), dp(8));
        v.addView(screenHeader("Settings", null));
        ScrollView scv = new ScrollView(this);
        scv.setVerticalScrollBarEnabled(false);
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        scv.addView(inner, new ScrollView.LayoutParams(-1, -2));
        v.addView(scv, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout ac = card(this, 26, 18, SURF);
        ac.addView(sectionTitle("Appearance"));
        ac.addView(space(8));
        ac.addView(prefRow("Design", new String[]{"One UI", "Material"}, new String[]{"oneui", "m3e"}, "design"));
        ac.addView(space(12));
        LinearLayout dm = switchRow("Dark mode", m3 ? "Material dark palette" : "One UI dark palette", "themetmp_dark", false);
        // rewire the generic row onto the theme pref: checked = dark, flip recreates with the new theme
        final Switch dsw = (Switch) dm.getChildAt(1);
        dsw.setOnCheckedChangeListener(null);
        dsw.setChecked(dark);
        dsw.setOnCheckedChangeListener((b2, on) -> {
            prefs.edit().putString("theme", on ? "dark" : "light").apply();
            recreate();
        });
        ac.addView(dm);
        inner.addView(ac);
        inner.addView(space(14));

        LinearLayout pc = card(this, 26, 18, SURF);
        pc.addView(sectionTitle("Preferred"));
        pc.addView(space(12));
        pc.addView(prefRow("Video quality", new String[]{"Best", "1080p", "720p", "480p"}, new String[]{"best", "1080", "720", "480"}, "vq"));
        pc.addView(space(16));
        pc.addView(prefRow("Video format", new String[]{"MP4", "MKV", "WebM"}, new String[]{"mp4", "mkv", "webm"}, "container"));
        pc.addView(space(16));
        pc.addView(prefRow("Audio", new String[]{"MP3", "M4A", "Opus"}, new String[]{"mp3", "m4a", "opus"}, "af"));
        pc.addView(space(16));
        pc.addView(prefRow("Images", new String[]{"JPG", "PNG", "Original"}, new String[]{"jpg", "png", "orig"}, "imgfmt"));
        inner.addView(pc);
        inner.addView(space(14));

        LinearLayout xc = card(this, 26, 18, SURF);
        xc.addView(sectionTitle("Extras"));
        xc.addView(space(6));
        xc.addView(switchRow("Whole playlist", "grab every item, not just the linked one", "playlist", false));
        xc.addView(switchRow("Subtitles", "embed english subtitles when available", "subs", false));
        xc.addView(switchRow("Metadata + thumbnail", "embed tags and cover art", "meta", true));
        xc.addView(switchRow("Grab on share", "start as soon as a link is shared to Grab", "sharegrab", true));
        inner.addView(xc);
        inner.addView(space(14));

        LinearLayout ec = card(this, 26, 18, SURF);
        ec.addView(sectionTitle("Engine"));
        ec.addView(space(10));
        LinearLayout erow = new LinearLayout(this);
        erow.setOrientation(LinearLayout.HORIZONTAL);
        erow.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout eic = new FrameLayout(this);
        eic.setBackground(round(ACC_CONT, 14));
        IconView eiv = new IconView(this, IconView.T.DOWNLOAD, m3 ? NAV_ICON : ACC, SURF, 20);
        eic.addView(eiv, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        erow.addView(eic, new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout ecol = new LinearLayout(this);
        ecol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams ecp = new LinearLayout.LayoutParams(0, -2, 1f);
        ecp.setMargins(dp(12), 0, 0, 0);
        ecol.setLayoutParams(ecp);
        ecol.addView(label("Download engine", 16, TXT, false));
        ecol.addView(space(2));
        engineStatus = label("checking…", 13, MUT, false);
        ecol.addView(engineStatus);
        erow.addView(ecol);
        ec.addView(erow);
        ec.addView(space(12));
        TextView upd = chip("Update engine", false);
        upd.setOnClickListener(vv -> updateEngine());
        ec.addView(upd, new LinearLayout.LayoutParams(-1, dp(38)));
        inner.addView(ec);
        inner.addView(space(14));

        LinearLayout c = card(this, 26, 18, SURF);
        c.addView(sectionTitle("Other sites"));
        c.addView(space(4));
        c.addView(label("Your own cobalt server (optional)", 13, MUT, false));
        c.addView(space(10));
        LinearLayout sfield = new LinearLayout(this);
        sfield.setBackground(round(SURF2, 14));
        sfield.setPadding(dp(12), dp(2), dp(12), dp(2));
        serverBox = new EditText(this);
        serverBox.setHint("https://your-cobalt-instance");
        serverBox.setHintTextColor(MUT); serverBox.setTextColor(TXT); serverBox.setTextSize(14);
        serverBox.setBackground(null); serverBox.setSingleLine(true);
        serverBox.setText(prefs.getString("api", ""));
        serverBox.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_URI);
        sfield.addView(serverBox, new LinearLayout.LayoutParams(-1, -2));
        c.addView(sfield);
        c.addView(space(12));
        LinearLayout row = new LinearLayout(this);
        TextView save = chip("Save", true);
        save.setOnClickListener(vv -> {
            String s2 = serverBox.getText().toString().trim();
            while (s2.endsWith("/")) s2 = s2.substring(0, s2.length() - 1);
            prefs.edit().putString("api", s2).apply();
            toast("saved");
        });
        TextView test = chip("Test", false);
        test.setOnClickListener(vv -> testServer());
        row.addView(save, new LinearLayout.LayoutParams(0, dp(38), 1f));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, dp(38), 1f);
        tl.setMargins(dp(10), 0, 0, 0);
        row.addView(test, tl);
        c.addView(row);
        c.addView(space(8));
        testStatus = label("", 13, MUT, false);
        c.addView(testStatus);
        inner.addView(c);
        inner.addView(space(14));
        TextView note = label("YouTube, Instagram and anything the community servers can't handle are extracted on your phone — no keys, no servers. Public content only: private or logged-in posts aren't touched. Long-press Download to rip audio.", 12, MUT, false);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2);
        np.setMargins(dp(6), 0, dp(6), 0);
        note.setLayoutParams(np);
        inner.addView(note);
        inner.addView(space(16));
        String ver;
        try { ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { ver = "0.9"; }
        TextView vf = label("Grab " + ver + " · built for ariful", 12, MUT, false);
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, -2);
        vp.setMargins(dp(6), 0, 0, 0);
        vf.setLayoutParams(vp);
        inner.addView(vf);
        inner.addView(space(8));
        return v;
    }

    LinearLayout prefRow(String name, String[] labs, String[] vals, String key) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(dp(2), 0, 0, dp(8));
        TextView t = label(name, 15, TXT, true);
        t.setLayoutParams(lp);
        r.addView(t);
        r.addView(segmented(labs, vals, key));
        return r;
    }

    void convertImageIfNeeded(Uri uri, String fname) {
        if (imgfmt.equals("orig")) return;
        String low = fname.toLowerCase(Locale.US);
        if (!(low.endsWith(".jpg") || low.endsWith(".jpeg") || low.endsWith(".png") || low.endsWith(".webp"))) return;
        try {
            android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeStream(getContentResolver().openInputStream(uri));
            if (b == null) return;
            android.graphics.Bitmap.CompressFormat fmt = imgfmt.equals("png") ? android.graphics.Bitmap.CompressFormat.PNG : android.graphics.Bitmap.CompressFormat.JPEG;
            String newName = fname.replaceAll("\\.(jpg|jpeg|png|webp)$", "") + (imgfmt.equals("png") ? ".png" : ".jpg");
            ContentValues cv2 = new ContentValues();
            cv2.put(MediaStore.MediaColumns.DISPLAY_NAME, newName);
            cv2.put(MediaStore.MediaColumns.MIME_TYPE, imgfmt.equals("png") ? "image/png" : "image/jpeg");
            cv2.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Grab");
            Uri u2 = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv2);
            if (u2 == null) return;
            OutputStream o2 = getContentResolver().openOutputStream(u2);
            if (o2 == null) return;
            b.compress(fmt, 95, o2); o2.flush(); o2.close();
            getContentResolver().delete(uri, null, null);
            notifyDone(newName, u2);
        } catch (Exception ignored) {}
    }

    void testServer() {
        String base = serverBox.getText().toString().trim();
        while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        if (base.length() == 0) { testStatus.setText("enter a server address first"); testStatus.setTextColor(RED_TXT()); return; }
        prefs.edit().putString("api", base).apply();
        testStatus.setText("checking…"); testStatus.setTextColor(MUT);
        final String fbase = base;
        new Thread(() -> {
            String out;
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(fbase + "/").openConnection();
                c.setConnectTimeout(8000); c.setReadTimeout(8000);
                int code = c.getResponseCode();
                InputStream is = code < 400 ? c.getInputStream() : c.getErrorStream();
                byte[] buf = new byte[4096]; StringBuilder sb = new StringBuilder();
                int n; while (is != null && (n = is.read(buf)) > 0) sb.append(new String(buf, 0, n, StandardCharsets.UTF_8));
                if (is != null) is.close();
                String body = sb.toString();
                String ver = "";
                try { ver = new JSONObject(body).getJSONObject("cobalt").optString("version"); } catch (Exception ignored) {}
                out = code < 400 ? ("server ok" + (ver.length() > 0 ? " · cobalt " + ver : "")) : ("server answered " + code);
            } catch (Exception e) {
                out = "unreachable: " + e.getMessage();
            }
            final String f = out;
            runOnUiThread(() -> { testStatus.setText(f); testStatus.setTextColor(f.startsWith("server ok") ? ACC : RED_TXT()); });
        }).start();
    }

    // ---------- dock + tabs ----------

    LinearLayout buildDock() {
        // One UI bottom bar: icon in a pill indicator, label underneath
        LinearLayout dock = new LinearLayout(this);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setGravity(Gravity.CENTER_VERTICAL);
        dock.setBackgroundColor(SURF);
        if (m3) dock.setPadding(dp(8), dp(12), dp(8), dp(16));
        else dock.setPadding(dp(8), dp(8), dp(8), dp(10));
        dock.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        IconView.T[] icons = {IconView.T.HOME, IconView.T.FOLDER, IconView.T.GEAR};
        String[] names = {"Home", "Library", "Settings"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            FrameLayout pill = new FrameLayout(this);
            pill.setId(2000 + i);
            IconView ic = new IconView(this, icons[i], MUT, SURF, 24);
            ic.setId(1000 + i);
            FrameLayout.LayoutParams il = new FrameLayout.LayoutParams(dp(24), dp(24));
            il.gravity = Gravity.CENTER;
            ic.setLayoutParams(il);
            pill.addView(ic);
            cell.addView(pill, new LinearLayout.LayoutParams(dp(64), dp(32)));
            TextView lb = label(names[i], 11, MUT, false);
            lb.setId(3000 + i);
            lb.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-2, -2);
            ll.topMargin = dp(4);
            cell.addView(lb, ll);
            cell.setOnClickListener(vv -> showTab(idx));
            dock.addView(cell, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        return dock;
    }

    void showTab(int i) {
        sTab = i;
        homeView.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
        libView.setVisibility(i == 1 ? View.VISIBLE : View.GONE);
        setView.setVisibility(i == 2 ? View.VISIBLE : View.GONE);
        for (int k = 0; k < 3; k++) {
            IconView ic = (IconView) findViewById(1000 + k);
            FrameLayout pill = (FrameLayout) findViewById(2000 + k);
            TextView lb = (TextView) findViewById(3000 + k);
            if (ic == null || pill == null || lb == null) continue;
            ic.setColor(k == i ? NAV_ICON : MUT);
            GradientDrawable pg = new GradientDrawable();
            pg.setCornerRadius(dp(16));
            pg.setColor(k == i ? NAV_PILL : 0x00000000);
            pill.setBackground(pg);
            lb.setTextColor(k == i ? (m3 ? TXT : ACC) : MUT);
            lb.setTypeface(null, k == i ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }
        if (i == 1) refreshLibrary();
        if (i == 0) refreshRecent();
        if (i == 2) refreshEngineStatus();
        hideKeyboard();
    }

    void hideKeyboard() {
        InputMethodManager im = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        View f = getCurrentFocus();
        if (im != null && f != null) im.hideSoftInputFromWindow(f.getWindowToken(), 0);
    }

    // ---------- download ----------

    static class Job {
        String raw; boolean audio; boolean isDirect;
        LinearLayout card; TextView tTitle, tSub, tStat, btnX; ProgressBar bar;
        android.widget.ImageView jThumb; IconView jThumbIcon;
    }

    void startDownload() {
        String raw = urlBox.getText().toString().trim();
        if (raw.length() == 0) { toast("paste a link first"); return; }
        enqueue(raw, forceAudio);
        urlBox.setText("");
        hideKeyboard();
    }

    void enqueue(String raw, boolean audio) {
        final Job j = new Job();
        j.raw = raw; j.audio = audio; j.isDirect = isDirect(raw);
        String d0 = null;
        String[] dd = detect(raw);
        if (dd != null && dd[0].endsWith("detected")) d0 = dd[0].substring(0, dd[0].length() - " detected".length());
        String host = hostOf(raw);
        String guess = j.isDirect ? fileNameGuess(raw) : "grabbing…";
        String sub = j.isDirect ? "direct file" : (audio
                ? ((d0 != null ? d0 : host) + " · audio " + af.toUpperCase(Locale.US))
                : ((d0 != null ? d0 : host) + " · " + (vq.equals("best") ? "best" : vq + "p") + " " + container.toUpperCase(Locale.US)));
        j.card = card(this, 24, 14, SURF);
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout thf = new FrameLayout(this);
        thf.setBackground(round(SURF2, 16));
        j.jThumb = new android.widget.ImageView(this);
        j.jThumb.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        thf.addView(j.jThumb, new FrameLayout.LayoutParams(-1, -1));
        j.jThumbIcon = new IconView(this, j.isDirect ? iconFor(guess) : IconView.T.PLAY, MUT, SURF2, 20);
        thf.addView(j.jThumbIcon, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        head.addView(thf, new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout tcol = new LinearLayout(this);
        tcol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tcl = new LinearLayout.LayoutParams(0, -2, 1f);
        tcl.setMargins(dp(12), 0, 0, 0);
        tcol.setLayoutParams(tcl);
        j.tTitle = label(guess, 15, TXT, true);
        j.tTitle.setMaxLines(1); j.tTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        tcol.addView(j.tTitle);
        tcol.addView(space(2));
        j.tSub = label(sub, 12, ACC, false);
        tcol.addView(j.tSub);
        head.addView(tcol);
        j.btnX = label("✕", 14, MUT, false);
        j.btnX.setPadding(dp(10), dp(4), dp(2), dp(4));
        head.addView(j.btnX);
        j.card.addView(head);
        j.card.addView(space(10));
        j.bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        j.bar.setProgressTintList(android.content.res.ColorStateList.valueOf(ACC));
        j.bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(SURF2));
        j.card.addView(j.bar, new LinearLayout.LayoutParams(-1, -2));
        j.card.addView(space(6));
        j.tStat = label("", 12, MUT, false);
        j.card.addView(j.tStat);
        j.btnX.setOnClickListener(vv -> {
            if (current == j) { cancelFlag = true; toast("cancelling…"); }
            else { queue.remove(j); queueWrap.removeView(j.card); }
        });
        LinearLayout.LayoutParams jp = new LinearLayout.LayoutParams(-1, -2);
        jp.setMargins(0, 0, 0, dp(10));
        j.card.setLayoutParams(jp);
        queueWrap.addView(j.card);
        queue.addLast(j);
        if (busy) {
            j.tStat.setText("waiting · next in queue");
            j.bar.setVisibility(View.GONE);
        } else {
            startNext();
        }
    }

    void startNext() {
        Job j = queue.pollFirst();
        if (j == null) { busy = false; refreshRecent(); return; }
        current = j; busy = true; cancelFlag = false;
        cardActive = j.card; actTitle = j.tTitle; actSub = j.tSub;
        progBar = j.bar; statusLine = j.tStat; btnCancel = j.btnX;
        j.bar.setVisibility(View.VISIBLE);
        if (!j.isDirect && (hostOf(j.raw).contains("youtu") || hostOf(j.raw).contains("instagram") || j.audio)) {
            j.tStat.setText("extracting on your phone…");
            runYtdl(j.raw, j.audio);
            return;
        }
        String base = prefs.getString("api", "").trim();
        while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        final java.util.ArrayList<String> servers = new java.util.ArrayList<>();
        if (base.length() > 0) servers.add(base);
        for (String sv : OPEN_SERVERS) if (!servers.contains(sv)) servers.add(sv);
        if (!j.isDirect && servers.size() == 0) {
            j.tStat.setText("extracting on your phone…");
            runYtdl(j.raw, false);
            return;
        }
        j.tStat.setText(j.isDirect ? "downloading directly…" : "asking the server…");
        final Job fj = j;
        new Thread(() -> {
            try {
                String dlUrl = null, fname = null;
                if (fj.isDirect) {
                    dlUrl = fj.raw.contains("://") ? fj.raw : "https://" + fj.raw;
                    String path = new URL(dlUrl).getPath();
                    fname = path.substring(path.lastIndexOf('/') + 1);
                    if (fname.length() == 0) fname = "download-" + System.currentTimeMillis();
                } else {
                    Exception lastErr = null;
                    boolean got = false;
                    for (String srv : servers) {
                        if (got) break;
                        try {
                            JSONObject body = new JSONObject();
                            body.put("url", fj.raw);
                            if (fj.audio) { body.put("downloadMode", "audio"); body.put("audioFormat", af); body.put("audioBitrate", abr); }
                            else { body.put("downloadMode", "auto"); body.put("videoQuality", vq.equals("best") ? "4320" : vq); }
                            body.put("filenameStyle", "pretty");
                            HttpURLConnection c = (HttpURLConnection) new URL(srv + "/").openConnection();
                            c.setRequestMethod("POST");
                            c.setConnectTimeout(10000); c.setReadTimeout(20000);
                            c.setDoOutput(true);
                            c.setRequestProperty("Accept", "application/json");
                            c.setRequestProperty("Content-Type", "application/json");
                            OutputStream os = c.getOutputStream();
                            os.write(body.toString().getBytes(StandardCharsets.UTF_8));
                            os.close();
                            int code = c.getResponseCode();
                            InputStream is = code < 400 ? c.getInputStream() : c.getErrorStream();
                            byte[] buf = new byte[8192]; StringBuilder sb = new StringBuilder();
                            int n; while (is != null && (n = is.read(buf)) > 0) sb.append(new String(buf, 0, n, StandardCharsets.UTF_8));
                            if (is != null) is.close();
                            if (code >= 400) { lastErr = new Exception(srv + " answered " + code); continue; }
                            JSONObject resp = new JSONObject(sb.toString());
                            String st = resp.optString("status");
                            if (st.equals("error")) {
                                JSONObject eo = resp.optJSONObject("error");
                                String ecode = eo != null ? eo.optString("code", "server error") : resp.optString("error", "server error");
                                lastErr = new Exception(ecode); continue;
                            }
                            if (st.equals("picker")) {
                                org.json.JSONArray items = resp.optJSONArray("picker");
                                if (items == null || items.length() == 0) { lastErr = new Exception("nothing to grab"); continue; }
                                JSONObject pick = items.getJSONObject(0);
                                dlUrl = pick.getString("url"); fname = pick.optString("filename", "download");
                            } else if (st.equals("tunnel") || st.equals("redirect") || st.equals("stream")) {
                                dlUrl = resp.getString("url");
                                fname = resp.optString("filename", "download");
                            } else {
                                lastErr = new Exception("unexpected answer from " + srv); continue;
                            }
                            got = true;
                        } catch (Exception e) { lastErr = e; }
                    }
                    if (!got) throw (lastErr != null ? lastErr : new Exception("no server available"));
                }
                fname = fname.replaceAll("[\\/:*?\"<>|]", "_");
                if (!fname.contains(".")) fname += (fj.audio ? ".mp3" : ".mp4");
                final String ff = fname;
                runOnUiThread(() -> { if (actTitle != null) actTitle.setText(ff); });
                streamToFile(dlUrl, ff, fj.isDirect);
            } catch (Exception e) {
                if (fj.isDirect) {
                    fail(e.getMessage() == null ? "failed" : e.getMessage());
                } else {
                    runOnUiThread(() -> statusLine.setText("servers busy — extracting on your phone…"));
                    runYtdl(fj.raw, false);
                }
            }
        }, "grab-dl").start();
    }

    String fileNameGuess(String raw) {
        String s2 = raw.contains("://") ? raw : "https://" + raw;
        try {
            String p = new URL(s2).getPath();
            String f = p.substring(p.lastIndexOf('/') + 1);
            if (f.length() == 0) return "downloading…";
            return java.net.URLDecoder.decode(f, "UTF-8");
        } catch (Exception e) { return "downloading…"; }
    }

    void fail(String msg) {
        runOnUiThread(() -> {
            if (statusLine != null) { statusLine.setText(msg); statusLine.setTextColor(RED_TXT()); }
            if (current != null) {
                final Job fj = current;
                fj.card.setOnClickListener(null);
                fj.btnX.setOnClickListener(vv -> queueWrap.removeView(fj.card));
                current = null;
            }
            startNext();
        });
    }

    void markCancelled() {
        cancelFlag = false;
        runOnUiThread(() -> {
            if (current != null) { queueWrap.removeView(current.card); current = null; }
            toast("cancelled");
            refreshRecent();
            startNext();
        });
    }

    void finishOk(java.util.ArrayList<String> names, java.util.ArrayList<Uri> uris) {
        runOnUiThread(() -> {
            if (current != null && names.size() > 0) {
                final Job fj = current;
                progBar.setIndeterminate(false);
                progBar.setProgress(100);
                String head = names.get(0);
                actTitle.setText(names.size() > 1 ? head + "  +" + (names.size() - 1) + " more" : head);
                actSub.setText("Done · " + names.size() + (names.size() > 1 ? " files" : " file") + " · saved to Downloads/Grab · tap to open");
                statusLine.setText("");
                final Uri fu = uris.get(0);
                final String fn0 = head;
                if (fj.jThumb != null) {
                    try { loadThumb(fu.getLastPathSegment() + ":" + head, Long.parseLong(fu.getLastPathSegment()), head, fj.jThumb, fj.jThumbIcon); } catch (Exception ignored) {}
                }
                fj.card.setOnClickListener(vv -> openUri(fu, fn0));
                fj.btnX.setOnClickListener(vv -> queueWrap.removeView(fj.card));
                current = null;
            }
            refreshLibrary(); refreshRecent();
            startNext();
        });
    }

    void openUri(Uri u, String name) {
        try { startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(u, mimeFor(name)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)); }
        catch (Exception ignored) {}
    }

    void streamToFile(String urlS, String fname, boolean direct) throws Exception {
        String mime = mimeFor(fname);
        ContentValues cv = new ContentValues();
        cv.put(MediaStore.MediaColumns.DISPLAY_NAME, fname);
        cv.put(MediaStore.MediaColumns.MIME_TYPE, mime);
        cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Grab");
        Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
        if (uri == null) throw new Exception("could not create file");
        notifyProgress(fname, 0, -1, true);
        HttpURLConnection c = (HttpURLConnection) new URL(urlS).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) Grab/1.0");
        int code = c.getResponseCode();
        if (code >= 400) throw new Exception("download failed (" + code + ")");
        long total = c.getContentLength();
        InputStream is = c.getInputStream();
        OutputStream out = getContentResolver().openOutputStream(uri);
        if (out == null) throw new Exception("could not open file");
        byte[] buf = new byte[65536];
        long done = 0; long lastUi = 0; long lastDone = 0;
        int n;
        while ((n = is.read(buf)) > 0) {
            if (cancelFlag) {
                out.close(); is.close();
                getContentResolver().delete(uri, null, null);
                markCancelled();
                return;
            }
            out.write(buf, 0, n);
            done += n;
            long now = System.currentTimeMillis();
            if (now - lastUi > 400) {
                final int pct = total > 0 ? (int) (100 * done / total) : 0;
                final long fdone = done, ftotal = total;
                final long spd = lastUi > 0 ? (long) ((done - lastDone) * 1000.0 / (now - lastUi)) : 0;
                lastUi = now; lastDone = done;
                runOnUiThread(() -> {
                    progBar.setIndeterminate(false);
                    progBar.setProgress(total > 0 ? pct : 0);
                    statusLine.setText((total > 0 ? pct + "% · " : "") + humanSize(fdone) + (ftotal > 0 ? " of " + humanSize(ftotal) : "")
                            + (spd > 0 ? " · " + humanSize(spd) + "/s" : ""));
                });
                notifyProgress(fname, pct, total, total <= 0);
            }
        }
        out.flush(); out.close(); is.close();
        cv.clear();
        cv.put(MediaStore.MediaColumns.IS_PENDING, 0);
        getContentResolver().update(uri, cv, null, null);
        convertImageIfNeeded(uri, fname);
        notifyDone(fname, uri);
        java.util.ArrayList<String> fn = new java.util.ArrayList<>();
        java.util.ArrayList<Uri> fu = new java.util.ArrayList<>();
        fn.add(fname); fu.add(uri);
        finishOk(fn, fu);
    }

    // ---------- on-device engine (yt-dlp: no servers, no keys) ----------

    String hostOf(String raw) {
        String s = raw.trim(); if (!s.contains("://")) s = "https://" + s;
        try { URL u = new URL(s); return u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.US); } catch (Exception e) { return ""; }
    }

    boolean ytdlMarker() { return new File(getFilesDir(), "ytdl_ready").exists(); }

    boolean engineInited = false;
    static final String ENGINE_PKG = "work.ariful.grab.engine";
    static final String ENGINE_URL = "https://github.com/andrenoari/grab/releases/download/v1.2/grab-engine-1.0.apk";
    String engineState = "checking"; // checking | missing | ready
    LinearLayout engineCard = null;
    TextView engineCardSub = null, engineCardBtn = null;
    ProgressBar engineCardBar = null;

    boolean engineInstalled() {
        try { getPackageManager().getApplicationInfo(ENGINE_PKG, 0); return true; }
        catch (Exception e) { return false; }
    }

    String engineVersionName() {
        try { return getPackageManager().getPackageInfo(ENGINE_PKG, 0).versionName; }
        catch (Exception e) { return ""; }
    }

    /** the full apk carries the engine inside; the lite build fetches it as Grab Engine */
    boolean engineBundled() {
        try { return new File(getApplicationInfo().nativeLibraryDir, "libpython.zip.so").exists(); }
        catch (Exception e) { return false; }
    }

    void ytdlSetup() throws Exception {
        YoutubeDL.getInstance().init(this);
        FFmpeg.getInstance().init(this);
        YoutubeDL.getInstance().updateYoutubeDL(this, YoutubeDL.UpdateChannel._STABLE);
        new File(getFilesDir(), "ytdl_ready").createNewFile();
    }

    /** init must run once per app start: the engine's own flag resets when the process dies */
    void engineInit() {
        if (engineInited) return;
        if (engineBundled()) {
            try {
                YoutubeDL.getInstance().init(this);
                FFmpeg.getInstance().init(this);
                engineInited = true;
                engineState = "ready";
            } catch (Exception e) { engineState = "missing"; showEngineCard(); }
            return;
        }
        if (!engineInstalled()) { engineState = "missing"; showEngineCard(); return; }
        try { engineSetup(); engineState = "ready"; hideEngineCard(); }
        catch (Exception e) { engineState = "missing"; showEngineCard(); }
    }

    /** point the youtubedl-android library at the engine pack installed by Grab Engine */
    void engineSetup() throws Exception {
        android.content.pm.ApplicationInfo ai = getPackageManager().getApplicationInfo(ENGINE_PKG, 0);
        File binDir = new File(ai.nativeLibraryDir);
        File libpython = new File(binDir, "libpython.so");
        File libffmpeg = new File(binDir, "libffmpeg.so");
        File libqjs = new File(binDir, "libqjs.so");
        File pyPkg = new File(binDir, "libpython.zip.so");
        File ffPkg = new File(binDir, "libffmpeg.zip.so");
        File ytdlpBin = new File(binDir, "libytdlp.so");
        if (!libpython.exists() || !libffmpeg.exists() || !libqjs.exists() || !pyPkg.exists() || !ffPkg.exists() || !ytdlpBin.exists())
            throw new Exception("engine pack incomplete — reinstall the engine");
        File base = new File(getNoBackupFilesDir(), "youtubedl-android");
        base.mkdirs();
        File packagesDir = new File(base, "packages");
        File pythonDir = new File(packagesDir, "python");
        File ffmpegDir = new File(packagesDir, "ffmpeg");
        File ytdlpDir = new File(base, "yt-dlp");
        ytdlpDir.mkdirs();
        // unzip the python and ffmpeg payloads once; the lib size is the version marker, like the library does
        String pySize = String.valueOf(pyPkg.length());
        if (!pythonDir.exists() || !pySize.equals(prefs.getString("pyPkgSize", ""))) {
            deleteTree(pythonDir); unzipTo(pyPkg, pythonDir);
            prefs.edit().putString("pyPkgSize", pySize).apply();
        }
        String ffSize = String.valueOf(ffPkg.length());
        if (!ffmpegDir.exists() || !ffSize.equals(prefs.getString("ffPkgSize", ""))) {
            deleteTree(ffmpegDir); unzipTo(ffPkg, ffmpegDir);
            prefs.edit().putString("ffPkgSize", ffSize).apply();
        }
        // the yt-dlp zipapp ships as libytdlp.so; stage it where the library looks for it
        String ytSize = String.valueOf(ytdlpBin.length());
        File ytTarget = new File(ytdlpDir, "yt-dlp");
        if (!ytTarget.exists() || !ytSize.equals(prefs.getString("ytBinSize", ""))) {
            java.io.FileInputStream in = new java.io.FileInputStream(ytdlpBin);
            java.io.FileOutputStream out = new java.io.FileOutputStream(ytTarget);
            byte[] buf = new byte[65536]; int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush(); out.close(); in.close();
            ytTarget.setExecutable(true, false);
            prefs.edit().putString("ytBinSize", ytSize).apply();
        }
        // inject the paths into the library (its own init() expects them inside this apk)
        String ld = pythonDir.getAbsolutePath() + "/usr/lib:" + ffmpegDir.getAbsolutePath() + "/usr/lib";
        setStat(YoutubeDL.class, "initialized", true);
        setStat(YoutubeDL.class, "pythonPath", libpython);
        setStat(YoutubeDL.class, "ffmpegPath", libffmpeg);
        setStat(YoutubeDL.class, "quickJsPath", libqjs);
        setStat(YoutubeDL.class, "ytdlpPath", ytTarget);
        setStat(YoutubeDL.class, "binDir", binDir);
        setStat(YoutubeDL.class, "ENV_LD_LIBRARY_PATH", ld);
        setStat(YoutubeDL.class, "ENV_SSL_CERT_FILE", pythonDir.getAbsolutePath() + "/usr/etc/tls/cert.pem");
        setStat(YoutubeDL.class, "ENV_PYTHONHOME", pythonDir.getAbsolutePath() + "/usr");
        setStat(YoutubeDL.class, "TMPDIR", getCacheDir().getAbsolutePath());
        new File(getFilesDir(), "ytdl_ready").createNewFile();
        engineInited = true;
    }

    void setStat(Class<?> c, String name, Object v) throws Exception {
        java.lang.reflect.Field f = c.getDeclaredField(name);
        f.setAccessible(true);
        f.set(null, v);
    }

    void deleteTree(File d) {
        File[] ls = d.listFiles();
        if (ls != null) for (File f : ls) { if (f.isDirectory()) deleteTree(f); else f.delete(); }
        d.delete();
    }

    void unzipTo(File zip, File outDir) throws Exception {
        java.util.zip.ZipInputStream z = new java.util.zip.ZipInputStream(new java.io.FileInputStream(zip));
        byte[] buf = new byte[65536];
        java.util.zip.ZipEntry e;
        while ((e = z.getNextEntry()) != null) {
            File f = new File(outDir, e.getName());
            if (e.isDirectory()) { f.mkdirs(); continue; }
            File parent = f.getParentFile();
            if (parent != null) parent.mkdirs();
            java.io.FileOutputStream o = new java.io.FileOutputStream(f);
            int n; while ((n = z.read(buf)) > 0) o.write(buf, 0, n);
            o.flush(); o.close(); z.closeEntry();
        }
        z.close();
    }

    void showEngineCard() {
        runOnUiThread(() -> {
            if (queueWrap == null) return;
            if (engineCard != null && engineCard.getParent() == queueWrap) return;
            if (engineCard == null) buildEngineCard();
            if (engineCard.getParent() != null) ((android.view.ViewGroup) engineCard.getParent()).removeView(engineCard);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(0, 0, 0, dp(10));
            engineCard.setLayoutParams(lp);
            queueWrap.addView(engineCard, 0);
            engineCardSub.setText("The extractor ships separately · ~51 MB · one-time setup");
            engineCardBtn.setVisibility(View.VISIBLE);
            engineCardBtn.setText("Get engine");
            engineCardBar.setVisibility(View.GONE);
        });
    }

    void hideEngineCard() {
        runOnUiThread(() -> {
            if (engineCard != null && engineCard.getParent() != null) ((android.view.ViewGroup) engineCard.getParent()).removeView(engineCard);
            refreshEngineStatus();
        });
    }

    void buildEngineCard() {
        engineCard = card(this, 24, 16, SURF);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout eic = new FrameLayout(this);
        eic.setBackground(round(ACC_CONT, 16));
        IconView eiv = new IconView(this, IconView.T.DOWNLOAD, m3 ? NAV_ICON : ACC, SURF, 22);
        eic.addView(eiv, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        row.addView(eic, new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout tcol = new LinearLayout(this);
        tcol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tcp = new LinearLayout.LayoutParams(0, -2, 1f);
        tcp.setMargins(dp(12), 0, 0, 0);
        tcol.setLayoutParams(tcp);
        tcol.addView(label("Download engine", 15, TXT, true));
        tcol.addView(space(2));
        engineCardSub = label("", 12, MUT, false);
        tcol.addView(engineCardSub);
        row.addView(tcol);
        engineCard.addView(row);
        engineCard.addView(space(10));
        engineCardBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        engineCardBar.setProgressTintList(android.content.res.ColorStateList.valueOf(ACC));
        engineCardBar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(SURF2));
        engineCardBar.setVisibility(View.GONE);
        engineCard.addView(engineCardBar, new LinearLayout.LayoutParams(-1, -2));
        engineCard.addView(space(10));
        engineCardBtn = new TextView(this);
        engineCardBtn.setText("Get engine");
        engineCardBtn.setTextSize(15); engineCardBtn.setGravity(Gravity.CENTER);
        engineCardBtn.setTypeface(null, android.graphics.Typeface.BOLD);
        engineCardBtn.setTextColor(ACC_ON);
        engineCardBtn.setBackground(round(ACC, 24));
        engineCardBtn.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(48)));
        engineCardBtn.setOnClickListener(vv -> engineStartDownload());
        engineCard.addView(engineCardBtn);
    }

    void engineStartDownload() {
        if (engineCardBtn != null) engineCardBtn.setVisibility(View.GONE);
        if (engineCardBar != null) engineCardBar.setVisibility(View.VISIBLE);
        if (engineCardSub != null) engineCardSub.setText("downloading…");
        if (engineStatus != null) engineStatus.setText("downloading… · tap allow when android asks");
        new Thread(() -> {
            try {
                File apk = new File(getCacheDir(), "grab-engine.apk");
                HttpURLConnection c = (HttpURLConnection) new URL(ENGINE_URL).openConnection();
                c.setConnectTimeout(15000); c.setReadTimeout(30000);
                c.setInstanceFollowRedirects(true);
                int code = c.getResponseCode();
                if (code >= 400) throw new Exception("download failed (" + code + ")");
                long total = c.getContentLength();
                InputStream is = c.getInputStream();
                java.io.FileOutputStream out = new java.io.FileOutputStream(apk);
                byte[] buf = new byte[65536]; long done = 0; long lastUi = 0; int n;
                while ((n = is.read(buf)) > 0) {
                    out.write(buf, 0, n); done += n;
                    long now = System.currentTimeMillis();
                    if (now - lastUi > 400) {
                        lastUi = now;
                        final int pct = total > 0 ? (int) (100 * done / total) : 0;
                        final long fd = done, ft = total;
                        runOnUiThread(() -> {
                            if (engineCardBar != null) { engineCardBar.setIndeterminate(false); engineCardBar.setProgress(pct); }
                            if (engineCardSub != null) engineCardSub.setText("downloading… " + humanSize(fd) + (ft > 0 ? " of " + humanSize(ft) : ""));
                            if (engineStatus != null) engineStatus.setText("downloading… " + humanSize(fd) + (ft > 0 ? " of " + humanSize(ft) : ""));
                        });
                    }
                }
                out.flush(); out.close(); is.close();
                runOnUiThread(() -> { if (engineCardSub != null) engineCardSub.setText("installing… tap allow when android asks"); });
                Uri uri = Uri.parse("content://work.ariful.grab.files/grab-engine.apk");
                Intent i = new Intent(Intent.ACTION_VIEW);
                i.setDataAndType(uri, "application/vnd.android.package-archive");
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            } catch (Exception e) {
                final String m = e.getMessage() == null ? "download failed" : e.getMessage();
                runOnUiThread(() -> {
                    if (engineCardSub != null) engineCardSub.setText(m);
                    if (engineCardBtn != null) { engineCardBtn.setVisibility(View.VISIBLE); engineCardBtn.setText("Try again"); }
                    if (engineCardBar != null) engineCardBar.setVisibility(View.GONE);
                    if (engineStatus != null) engineStatus.setText(m);
                });
            }
        }, "grab-eng-dl").start();
    }

    void refreshEngineStatus() {
        if (engineStatus == null) return;
        if (engineState.equals("ready")) {
            String yt = "";
            try { yt = " · yt-dlp " + YoutubeDL.getInstance().version(this); } catch (Exception e) {}
            engineStatus.setText(engineBundled() ? ("Built in" + yt) : ("Installed · engine " + engineVersionName() + yt));
            engineStatus.setTextColor(MUT);
        } else if (engineState.equals("missing")) {
            engineStatus.setText("Not installed · get it from the home screen (~51 MB, one-time)");
            engineStatus.setTextColor(RED_TXT());
        } else engineStatus.setText("checking…");
    }

    void updateEngine() {
        if (engineBundled()) {
            if (engineStatus == null) return;
            engineStatus.setText("updating…"); engineStatus.setTextColor(MUT);
            new Thread(() -> {
                String out;
                try {
                    ytdlSetup();
                    String v = YoutubeDL.getInstance().version(this);
                    out = "engine updated" + (v.length() > 0 ? " · yt-dlp " + v : "");
                } catch (Exception ex) { out = "update failed: " + (ex.getMessage() == null ? "unknown" : ex.getMessage()); }
                final String f = out;
                runOnUiThread(() -> { engineStatus.setText(f); engineStatus.setTextColor(f.startsWith("engine updated") ? ACC : RED_TXT()); });
            }, "grab-eng").start();
            return;
        }
        engineStartDownload();
    }

    void runYtdl(final String raw, final boolean audio) {
        final String url = raw.contains("://") ? raw : "https://" + raw;
        final boolean wholeList = prefs.getString("playlist", "off").equals("on");
        final boolean wantSubs = prefs.getString("subs", "off").equals("on");
        final boolean wantMeta = prefs.getString("meta", "on").equals("on");
        new Thread(() -> {
            java.util.ArrayList<String> names = new java.util.ArrayList<>();
            java.util.ArrayList<Uri> uris = new java.util.ArrayList<>();
            try {
                if (!engineInited) engineInit();
                if (!engineInited) throw new Exception("engine not installed — get it from the home screen");
                runOnUiThread(() -> statusLine.setText("reading the link…"));
                YoutubeDLRequest req = new YoutubeDLRequest(url);
                if (!wholeList) req.addOption("--no-playlist");
                req.addOption("--newline");
                req.addOption("--no-mtime");
                if (wantMeta) { req.addOption("--embed-metadata"); req.addOption("--embed-thumbnail"); }
                if (wantSubs && !audio) {
                    req.addOption("--write-subs");
                    req.addOption("--sub-langs", "en.*");
                    req.addOption("--embed-subs");
                }
                req.addOption("-o", new File(ytdlDir, "%(title).100B.%(ext)s").getAbsolutePath());
                if (audio) {
                    req.addOption("-f", "bestaudio/best");
                    req.addOption("-x");
                    req.addOption("--audio-format", af);
                    req.addOption("--audio-quality", abr + "K");
                } else {
                    String h = vq.equals("best") ? "4320" : vq;
                    String fsel = container.equals("mp4")
                            ? "bv*[ext=mp4][height<=" + h + "]+ba[ext=m4a]/b[ext=mp4][height<=" + h + "]/b[height<=" + h + "]/b"
                            : "bv*[height<=" + h + "]+ba/b[height<=" + h + "]/b";
                    req.addOption("-f", fsel);
                    req.addOption("--merge-output-format", container);
                }
                Function3<Float, Long, String, Unit> cb = new Function3<Float, Long, String, Unit>() {
                    public Unit invoke(Float p, Long eta, String line) {
                        final int pct = p == null ? 0 : Math.round(p * 100f);
                        runOnUiThread(() -> {
                            if (pct > 0) {
                                progBar.setIndeterminate(false);
                                progBar.setProgress(pct);
                                statusLine.setText(pct + "% · extracted on your phone");
                            }
                        });
                        return Unit.INSTANCE;
                    }
                };
                YoutubeDL.getInstance().execute(req, "grab", cb);
                if (cancelFlag) {
                    File[] cl = ytdlDir.listFiles();
                    if (cl != null) for (File f : cl) f.delete();
                    markCancelled();
                    return;
                }
                File[] files = ytdlDir.listFiles();
                if (files != null) {
                    for (File f : files) {
                        if (!f.isFile() || f.getName().endsWith(".part")) continue;
                        String fname = f.getName().replaceAll("[\\/:*?\"<>|]", "_");
                        Uri u = publishYtdl(f, fname);
                        names.add(fname); uris.add(u);
                    }
                    for (File f : files) f.delete();
                }
                if (names.size() == 0) throw new Exception("nothing was extracted");
                finishOk(names, uris);
            } catch (Exception e) {
                String m = e.getMessage() == null ? "couldn't extract on device" : e.getMessage();
                if (m.length() > 200) m = m.substring(0, 200);
                fail(m);
            }
        }, "grab-ytdl").start();
    }

    Uri publishYtdl(File f, String fname) throws Exception {
        ContentValues cv = new ContentValues();
        cv.put(MediaStore.MediaColumns.DISPLAY_NAME, fname);
        cv.put(MediaStore.MediaColumns.MIME_TYPE, mimeFor(fname));
        cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Grab");
        Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
        if (uri == null) throw new Exception("could not create file");
        java.io.FileInputStream in = new java.io.FileInputStream(f);
        OutputStream out = getContentResolver().openOutputStream(uri);
        if (out == null) { in.close(); throw new Exception("could not open file"); }
        byte[] buf = new byte[65536]; int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        out.flush(); out.close(); in.close();
        cv.clear(); cv.put(MediaStore.MediaColumns.IS_PENDING, 0);
        getContentResolver().update(uri, cv, null, null);
        notifyDone(fname, uri);
        return uri;
    }

    void notifyProgress(String name, int pct, long total, boolean indet) {
        Notification b = new Notification.Builder(this, "dl")
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle("Grab")
                .setContentText(name + (total > 0 ? " · " + pct + "%" : ""))
                .setProgress(100, pct, indet)
                .setOngoing(true)
                .build();
        try { nm.notify(1, b); } catch (Exception ignored) {}
    }

    void notifyDone(String name, Uri uri) {
        Intent open = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, mimeFor(name)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        android.app.PendingIntent pi = android.app.PendingIntent.getActivity(this, 1, open, android.app.PendingIntent.FLAG_IMMUTABLE);
        Notification b = new Notification.Builder(this, "dl")
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("Saved to Downloads/Grab")
                .setContentText(name)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build();
        try { nm.notify(2, b); } catch (Exception ignored) {}
    }

    // ---------- recent list on home ----------

    void refreshRecent() {
        if (homeView == null) return;
        Object o = homeView.getTag(R.id.tag_list);
        if (!(o instanceof LinearLayout)) return;
        LinearLayout recentList = (LinearLayout) o;
        recentList.removeAllViews();
        int shown = 0;
        try {
            String[] proj = {MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME,
                    MediaStore.Downloads.SIZE, MediaStore.Downloads.DATE_ADDED};
            android.database.Cursor c = getContentResolver().query(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI, proj,
                    MediaStore.MediaColumns.RELATIVE_PATH + " LIKE ?",
                    new String[]{"Download/Grab%"},
                    MediaStore.Downloads.DATE_ADDED + " DESC");
            if (c != null) {
                while (c.moveToNext() && shown < 4) {
                    recentList.addView(libRow(c.getLong(0), c.getString(1), c.getLong(2), c.getLong(3)));
                    shown++;
                }
                c.close();
            }
        } catch (Exception ignored) {}
        if (shown == 0 && (queueWrap == null || queueWrap.getChildCount() == 0)) {
            TextView hint = label("Downloads land in Downloads/Grab", 13, MUT, false);
            LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2);
            hl.setMargins(dp(4), dp(4), 0, dp(10));
            hint.setLayoutParams(hl);
            recentList.addView(hint, hl);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (libView.getVisibility() == View.VISIBLE) refreshLibrary();
        refreshRecent();
        if (!engineInited && engineInstalled()) new Thread(() -> engineInit(), "grab-init").start();
    }

    // serves the downloaded engine apk to the system installer
    public static class ApkProvider extends android.content.ContentProvider {
        public boolean onCreate() { return true; }
        public String getType(Uri uri) { return "application/vnd.android.package-archive"; }
        public android.os.ParcelFileDescriptor openFile(Uri uri, String mode) throws java.io.FileNotFoundException {
            File f = new File(getContext().getCacheDir(), uri.getLastPathSegment());
            return android.os.ParcelFileDescriptor.open(f, android.os.ParcelFileDescriptor.MODE_READ_ONLY);
        }
        public android.database.Cursor query(Uri uri, String[] p, String s2, String[] a, String o) { return null; }
        public Uri insert(Uri uri, ContentValues cv) { return null; }
        public int delete(Uri uri, String s2, String[] a) { return 0; }
        public int update(Uri uri, ContentValues cv, String s2, String[] a) { return 0; }
    }
}
