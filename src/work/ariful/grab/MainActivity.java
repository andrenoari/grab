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
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import com.yausername.youtubedl_android.YoutubeDL;
import com.yausername.youtubedl_android.YoutubeDLRequest;
import com.yausername.youtubedl_android.YoutubeDLResponse;
import com.yausername.ffmpeg.FFmpeg;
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

    static final int BG   = 0xFF0B0E13;
    static final int SURF = 0xFF141921;
    static final int SURF2= 0xFF1E2530;
    static final int LINE = 0xFF262E3A;
    static final int ACC  = 0xFF34D399;
    static final int TXT  = 0xFFE8ECF1;
    static final int MUT  = 0xFF8A93A0;

    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    SharedPreferences prefs;
    LinearLayout root, homeView, libView, setView;
    EditText urlBox, searchBox, serverBox;
    LinearLayout detectWrap;
    View detectDot;
    TextView detectText, statusLine, chipQ, chipFmt, chipModeV, chipModeA, storageLine, testStatus, btnDl;
    ProgressBar progBar;
    LinearLayout libList;
    int mode = 0; // 0 video, 1 audio
    String vq = "1080", af = "mp3", abr = "320", container = "mp4";
    NotificationManager nm;
    TextView engineStatus;
    File ytdlDir;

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
                    ctv.setTextSize(10); ctv.setTextColor(TXT); ctv.setPadding(dp(14), dp(14), dp(14), dp(14));
                    android.widget.ScrollView csv = new android.widget.ScrollView(this);
                    csv.addView(ctv);
                    new AlertDialog.Builder(this).setTitle("last crash").setView(csv)
                            .setPositiveButton("OK", (d, w) -> cf.delete()).show();
                }
            }
        } catch (Exception ignored) {}
        prefs = getSharedPreferences("grab", MODE_PRIVATE);
        nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        File extDir = getExternalFilesDir(null);
        ytdlDir = new File(extDir != null ? extDir : getFilesDir(), "ytdl");
        ytdlDir.mkdirs();
        NotificationChannel ch = new NotificationChannel("dl", "Downloads", NotificationManager.IMPORTANCE_LOW);
        nm.createNotificationChannel(ch);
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
        root.addView(dock);
        setContentView(root);
        showTab(0);
        Intent i = getIntent();
        if (i != null && Intent.ACTION_SEND.equals(i.getAction()) && i.getStringExtra(Intent.EXTRA_TEXT) != null) {
            urlBox.setText(i.getStringExtra(Intent.EXTRA_TEXT));
        }
    }

    // ---------- shared widgets ----------

    LinearLayout card(Context c, int radius, int pad, int bg, boolean stroke) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(bg); g.setCornerRadius(dp(radius));
        if (stroke) { g.setStroke(dp(1), LINE); }
        l.setBackground(g);
        l.setPadding(dp(pad), dp(pad), dp(pad), dp(pad));
        return l;
    }

    TextView label(String t, float sp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(t); tv.setTextSize(sp); tv.setTextColor(color);
        tv.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        return tv;
    }

    TextView chip(String t, boolean filled) {
        TextView tv = new TextView(this);
        tv.setText(t); tv.setTextSize(14); tv.setGravity(Gravity.CENTER);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(filled ? BG : TXT);
        GradientDrawable g = new GradientDrawable();
        g.setColor(filled ? ACC : SURF2); g.setCornerRadius(dp(18));
        tv.setBackground(g);
        tv.setPadding(dp(10), 0, dp(10), 0);
        return tv;
    }

    LinearLayout buildHome() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setBackgroundColor(BG);
        v.setPadding(dp(20), dp(20), dp(20), dp(8));
        ScrollView sc = new ScrollView(this);
        sc.setVerticalScrollBarEnabled(false);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        sc.addView(col, new ScrollView.LayoutParams(-1, -2));
        v.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1f));

        TextView h = label("Grab", 34, TXT, true);
        col.addView(h);
        col.addView(label("paste a link from anywhere", 14, MUT, false));
        col.addView(space(14));

        // url card
        LinearLayout uc = card(this, 20, 6, SURF, true);
        uc.setOrientation(LinearLayout.HORIZONTAL);
        uc.setGravity(Gravity.CENTER_VERTICAL);
        IconView iv = new IconView(this, IconView.T.PASTE, MUT, SURF, 22);
        uc.addView(iv, new LinearLayout.LayoutParams(dp(22), dp(22)));
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(0, -2, 1f);
        ep.setMargins(dp(10), 0, dp(6), 0);
        urlBox = new EditText(this);
        urlBox.setHint("paste or type a link");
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
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-2, dp(32));
        paste.setLayoutParams(pl);
        paste.setOnClickListener(vv -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null && cm.getPrimaryClip() != null && cm.getPrimaryClip().getItemAt(0) != null) {
                CharSequence t = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
                if (t != null && t.length() > 0) { urlBox.setText(t.toString().trim()); toast("pasted"); }
                else toast("clipboard is empty");
            }
        });
        uc.addView(paste);
        col.addView(uc);
        col.addView(space(12));

        // detection pill
        detectWrap = card(this, 16, 8, SURF2, false);
        detectWrap.setOrientation(LinearLayout.HORIZONTAL);
        detectWrap.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.HORIZONTAL);
        outer.setGravity(Gravity.CENTER_VERTICAL);
        if (detectDot == null) {
            detectDot = new View(this);
            GradientDrawable ddg = new GradientDrawable(); ddg.setShape(GradientDrawable.OVAL); ddg.setColor(ACC);
            detectDot.setBackground(ddg);
            detectDot.setLayoutParams(new LinearLayout.LayoutParams(dp(10), dp(10)));
            detectText = label("", 13, TXT, false);
        }
        detectWrap.addView(outer);
        outer.addView(detectDot);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.setMargins(dp(10), 0, 0, 0);
        outer.addView(detectText, tl);
        detectWrap.setVisibility(View.GONE);
        LinearLayout dwl = new LinearLayout(this);
        dwl.addView(detectWrap, new LinearLayout.LayoutParams(-2, -2));
        col.addView(dwl);
        col.addView(space(14));

        // mode segments
        LinearLayout seg = new LinearLayout(this);
        chipModeV = chip("Video", true);
        chipModeA = chip("Audio", false);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, dp(36), 1f);
        chipModeV.setLayoutParams(cl);
        LinearLayout.LayoutParams cl2 = new LinearLayout.LayoutParams(0, dp(36), 1f);
        cl2.setMargins(dp(10), 0, 0, 0);
        chipModeA.setLayoutParams(cl2);
        chipModeV.setOnClickListener(vv -> setMode(0));
        chipModeA.setOnClickListener(vv -> setMode(1));
        seg.addView(chipModeV); seg.addView(chipModeA);
        col.addView(seg);
        col.addView(space(10));

        // dropdown chips
        LinearLayout dds = new LinearLayout(this);
        chipQ = chip("1080p", false);
        chipFmt = chip("MP4", false);
        chipQ.setLayoutParams(new LinearLayout.LayoutParams(0, dp(36), 1f));
        LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(0, dp(36), 1f);
        fl.setMargins(dp(10), 0, 0, 0);
        chipFmt.setLayoutParams(fl);
        chipQ.setOnClickListener(vv -> showQualityMenu());
        chipFmt.setOnClickListener(vv -> showFmtMenu());
        dds.addView(chipQ); dds.addView(chipFmt);
        col.addView(dds);
        col.addView(space(18));

        // download button
        btnDl = chip("Download", true);
        btnDl.setTextSize(16);
        btnDl.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(52)));
        btnDl.setOnClickListener(vv -> startDownload());
        col.addView(btnDl);
        col.addView(space(14));

        // progress
        LinearLayout progWrap = new LinearLayout(this);
        progWrap.setOrientation(LinearLayout.VERTICAL);
        progBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progBar.setProgressTintList(android.content.res.ColorStateList.valueOf(ACC));
        progBar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(SURF2));
        progWrap.addView(progBar, new LinearLayout.LayoutParams(-1, -2));
        statusLine = label("", 13, MUT, false);
        statusLine.setPadding(0, dp(6), 0, 0);
        progWrap.addView(statusLine);
        progWrap.setVisibility(View.GONE);
        col.addView(progWrap);
        col.addView(space(20));

        col.addView(label("Recent", 16, TXT, true));
        col.addView(space(10));
        LinearLayout recentList = new LinearLayout(this);
        recentList.setOrientation(LinearLayout.VERTICAL);
        col.addView(recentList);
        v.setTag(R.id.tag_list, recentList);
        return v;
    }

    View space(int h) { View s = new View(this); s.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(h))); return s; }

    void toast(String t) { Toast.makeText(this, t, Toast.LENGTH_SHORT).show(); }

    void setMode(int m) {
        mode = m;
        chipModeV.setTextColor(m == 0 ? BG : TXT);
        GradientDrawable g1 = (GradientDrawable) chipModeV.getBackground(); g1.setColor(m == 0 ? ACC : SURF2);
        chipModeA.setTextColor(m == 1 ? BG : TXT);
        GradientDrawable g2 = (GradientDrawable) chipModeA.getBackground(); g2.setColor(m == 1 ? ACC : SURF2);
        refreshDropdowns();
    }

    void refreshDropdowns() {
        if (mode == 0) {
            chipQ.setText(vq.equals("max") ? "Max" : vq + "p");
            chipFmt.setText(container.toUpperCase(Locale.US));
        } else {
            chipQ.setText(af.toUpperCase(Locale.US));
            chipFmt.setText(abr + "kbps");
        }
    }

    void showQualityMenu() {
        PopupMenu pm = new PopupMenu(this, mode == 0 ? chipQ : chipQ);
        if (mode == 0) {
            String[] opts = {"480", "720", "1080", "1440", "2160", "max"};
            String[] labs = {"480p", "720p", "1080p", "1440p", "4K", "Max"};
            for (int i = 0; i < opts.length; i++) {
                final String o = opts[i];
                pm.getMenu().add(labs[i]).setOnMenuItemClickListener(it -> { vq = o; refreshDropdowns(); return true; });
            }
        } else {
            String[] opts = {"mp3", "ogg", "opus", "wav", "flac"};
            for (String o : opts) {
                final String f = o;
                pm.getMenu().add(o.toUpperCase(Locale.US)).setOnMenuItemClickListener(it -> { af = f; refreshDropdowns(); return true; });
            }
        }
        pm.show();
    }

    void showFmtMenu() {
        PopupMenu pm = new PopupMenu(this, chipFmt);
        if (mode == 0) {
            String[] opts = {"mp4", "webm"};
            for (String o : opts) {
                final String f = o;
                pm.getMenu().add(o.toUpperCase(Locale.US)).setOnMenuItemClickListener(it -> { container = f; refreshDropdowns(); return true; });
            }
        } else {
            String[] opts = {"320", "256", "128", "96"};
            for (String o : opts) {
                final String b = o;
                pm.getMenu().add(o + "kbps").setOnMenuItemClickListener(it -> { abr = b; refreshDropdowns(); return true; });
            }
        }
        pm.show();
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
        v.setPadding(dp(20), dp(20), dp(20), dp(8));
        v.addView(label("Library", 34, TXT, true));
        v.addView(space(14));
        LinearLayout sc = card(this, 24, 10, SURF, true);
        sc.setOrientation(LinearLayout.HORIZONTAL);
        sc.setGravity(Gravity.CENTER_VERTICAL);
        IconView sv = new IconView(this, IconView.T.SEARCH, MUT, SURF, 20);
        sc.addView(sv, new LinearLayout.LayoutParams(dp(20), dp(20)));
        searchBox = new EditText(this);
        searchBox.setHint("search downloads");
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
        v.addView(space(12));
        storageLine = label("", 13, MUT, false);
        v.addView(storageLine);
        v.addView(space(12));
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
        long total = 0; int count = 0;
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
        if (count == 0) {
            TextView empty = label("nothing here yet — grab something", 14, MUT, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, dp(40), 0, dp(40));
            libList.addView(empty);
        }
    }

    LinearLayout libRow(final long id, final String name, final long size, final long added) {
        LinearLayout r = card(this, 20, 12, SURF, true);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout thumb = card(this, 12, 0, SURF2, false);
        thumb.setGravity(Gravity.CENTER);
        IconView ic = new IconView(this, iconFor(name), MUT, SURF2, 22);
        thumb.addView(ic, new LinearLayout.LayoutParams(dp(22), dp(22)));
        r.addView(thumb, new LinearLayout.LayoutParams(dp(52), dp(52)));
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

    // ---------- settings ----------

    LinearLayout buildSettings() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setBackgroundColor(BG);
        v.setPadding(dp(20), dp(20), dp(20), dp(8));
        v.addView(label("Settings", 34, TXT, true));
        v.addView(space(16));
        LinearLayout c = card(this, 20, 14, SURF, true);
        c.addView(label("Your own server (optional)", 12, MUT, false));
        c.addView(space(6));
        serverBox = new EditText(this);
        serverBox.setHint("https://your-cobalt-instance");
        serverBox.setHintTextColor(MUT); serverBox.setTextColor(TXT); serverBox.setTextSize(14);
        serverBox.setBackground(null); serverBox.setSingleLine(true);
        serverBox.setText(prefs.getString("api", ""));
        serverBox.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_URI);
        c.addView(serverBox);
        c.addView(space(10));
        LinearLayout row = new LinearLayout(this);
        TextView save = chip("Save", true);
        save.setOnClickListener(vv -> {
            String s = serverBox.getText().toString().trim();
            while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
            prefs.edit().putString("api", s).apply();
            toast("saved");
        });
        TextView test = chip("Test", false);
        test.setOnClickListener(vv -> testServer());
        row.addView(save, new LinearLayout.LayoutParams(0, dp(36), 1f));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, dp(36), 1f);
        tl.setMargins(dp(10), 0, 0, 0);
        row.addView(test, tl);
        c.addView(row);
        c.addView(space(10));
        testStatus = label("", 13, MUT, false);
        c.addView(testStatus);
        v.addView(c);
        v.addView(space(12));
        LinearLayout ec = card(this, 20, 14, SURF, true);
        ec.addView(label("On-device engine (yt-dlp)", 12, MUT, false));
        ec.addView(space(6));
        String verTxt;
        try { verTxt = ytdlMarker() ? "ready · yt-dlp " + YoutubeDL.getInstance().version(this) : "sets itself up on your first youtube or instagram download"; }
        catch (Exception e2) { verTxt = "ready"; }
        engineStatus = label(verTxt, 13, MUT, false);
        ec.addView(engineStatus);
        ec.addView(space(10));
        TextView upd = chip("Update engine", false);
        upd.setOnClickListener(vv -> updateEngine());
        ec.addView(upd, new LinearLayout.LayoutParams(-1, dp(36)));
        v.addView(ec);
        v.addView(space(12));
        TextView note = label("youtube, instagram and anything the community servers can't handle are extracted on your phone — no keys, no servers. public content only: private or logged-in posts aren't touched.", 12, MUT, false);
        v.addView(note);
        v.addView(space(16));
        String ver;
        try { ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { ver = "0.3"; }
        v.addView(label("Grab " + ver + " · built for ariful", 12, MUT, false));
        return v;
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

    int RED_TXT() { return 0xFFEF5350; }

    // ---------- dock + tabs ----------

    LinearLayout buildDock() {
        LinearLayout dock = card(this, 28, 0, SURF, true);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(56));
        p.setMargins(dp(12), dp(6), dp(12), dp(10));
        dock.setLayoutParams(p);
        IconView.T[] icons = {IconView.T.HOME, IconView.T.FOLDER, IconView.T.GEAR};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            FrameLayout cell = new FrameLayout(this);
            IconView ic = new IconView(this, icons[i], MUT, SURF, 24);
            ic.setId(1000 + i);
            FrameLayout.LayoutParams il = new FrameLayout.LayoutParams(dp(24), dp(24));
            il.gravity = Gravity.CENTER;
            ic.setLayoutParams(il);
            cell.addView(ic);
            View dot = new View(this);
            GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(ACC);
            dot.setBackground(g);
            FrameLayout.LayoutParams dl = new FrameLayout.LayoutParams(dp(5), dp(5));
            dl.gravity = Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM;
            dl.setMargins(0, 0, 0, dp(4));
            dot.setLayoutParams(dl);
            cell.addView(dot);
            cell.setOnClickListener(vv -> showTab(idx));
            dock.addView(cell, new LinearLayout.LayoutParams(0, -1, 1f));
        }
        return dock;
    }

    void showTab(int i) {
        homeView.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
        libView.setVisibility(i == 1 ? View.VISIBLE : View.GONE);
        setView.setVisibility(i == 2 ? View.VISIBLE : View.GONE);
        for (int k = 0; k < 3; k++) {
            IconView ic = (IconView) findViewById(1000 + k);
            if (ic != null) ic.setColor(k == i ? ACC : MUT);
            ViewGroup cell = (ViewGroup) ic.getParent();
            View dot = cell.getChildAt(1);
            dot.setVisibility(k == i ? View.VISIBLE : View.GONE);
        }
        if (i == 1) refreshLibrary();
        if (i == 0) refreshRecent();
        hideKeyboard();
    }

    void hideKeyboard() {
        InputMethodManager im = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        View f = getCurrentFocus();
        if (im != null && f != null) im.hideSoftInputFromWindow(f.getWindowToken(), 0);
    }

    // ---------- download ----------

    void startDownload() {
        String raw = urlBox.getText().toString().trim();
        if (raw.length() == 0) { toast("paste a link first"); return; }
        boolean direct = isDirect(raw);
        String host = hostOf(raw);
        btnDl.setEnabled(false);
        btnDl.setAlpha(0.6f);
        progBar.setVisibility(View.VISIBLE);
        statusLine.setVisibility(View.VISIBLE);
        statusLine.setTextColor(MUT);
        if (!direct && (host.contains("youtu") || host.contains("instagram"))) {
            statusLine.setText("extracting on your phone…");
            runYtdl(raw);
            return;
        }
        String base = prefs.getString("api", "").trim();
        while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        final java.util.ArrayList<String> servers = new java.util.ArrayList<>();
        if (base.length() > 0) servers.add(base);
        for (String s : OPEN_SERVERS) if (!servers.contains(s)) servers.add(s);
        if (!direct && servers.size() == 0) {
            statusLine.setText("extracting on your phone…");
            runYtdl(raw);
            return;
        }
        statusLine.setText("asking the server…");
        final String fbase = base, fraw = raw;
        new Thread(() -> {
            try {
                String dlUrl = null, fname = null;
                if (direct) {
                    dlUrl = fraw.contains("://") ? fraw : "https://" + fraw;
                    String path = new URL(dlUrl).getPath();
                    fname = path.substring(path.lastIndexOf('/') + 1);
                    if (fname.length() == 0) fname = "download-" + System.currentTimeMillis();
                    runOnUiThread(() -> statusLine.setText("downloading directly…"));
                } else {
                    Exception lastErr = null;
                    boolean got = false;
                    for (String srv : servers) {
                        if (got) break;
                        try {
                            JSONObject body = new JSONObject();
                            body.put("url", fraw);
                            body.put("downloadMode", mode == 1 ? "audio" : "auto");
                            if (mode == 1) { body.put("audioFormat", af); body.put("audioBitrate", abr); }
                            else { body.put("videoQuality", vq); }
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
                // clean filename
                fname = fname.replaceAll("[\\\\/:*?\"<>|]", "_");
                if (!fname.contains(".")) fname += (mode == 1 ? ".mp3" : ".mp4");
                streamToFile(dlUrl, fname, direct);
            } catch (Exception e) {
                if (direct) {
                    final String msg = e.getMessage() == null ? "failed" : e.getMessage();
                    runOnUiThread(() -> {
                        statusLine.setText(msg);
                        statusLine.setTextColor(RED_TXT());
                        btnDl.setEnabled(true); btnDl.setAlpha(1f);
                    });
                } else {
                    runOnUiThread(() -> statusLine.setText("servers busy — extracting on your phone…"));
                    runYtdl(fraw);
                }
            }
        }, "grab-dl").start();
    }

    void streamToFile(String urlS, String fname, boolean direct) throws Exception {
        String mime = mimeFor(fname);
        ContentValues cv = new ContentValues();
        cv.put(MediaStore.MediaColumns.DISPLAY_NAME, fname);
        cv.put(MediaStore.MediaColumns.MIME_TYPE, mime);
        cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Grab");
        Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
        if (uri == null) throw new Exception("could not create file");
        runOnUiThread(() -> statusLine.setText("downloading " + fname));
        notifyProgress(fname, 0, -1, true);
        HttpURLConnection c = (HttpURLConnection) new URL(urlS).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) Grab/0.1");
        int code = c.getResponseCode();
        if (code >= 400) throw new Exception("download failed (" + code + ")");
        long total = c.getContentLength();
        InputStream is = c.getInputStream();
        OutputStream out = getContentResolver().openOutputStream(uri);
        if (out == null) throw new Exception("could not open file");
        byte[] buf = new byte[65536];
        long done = 0; long lastUi = 0;
        int n;
        while ((n = is.read(buf)) > 0) {
            out.write(buf, 0, n);
            done += n;
            long now = System.currentTimeMillis();
            if (now - lastUi > 400) {
                lastUi = now;
                final int pct = total > 0 ? (int) (100 * done / total) : 0;
                final long fdone = done, ftotal = total;
                runOnUiThread(() -> { progBar.setProgress(total > 0 ? pct : 0); statusLine.setText(humanSize(fdone) + (ftotal > 0 ? " of " + humanSize(ftotal) : "")); });
                notifyProgress(fname, pct, total, total <= 0);
            }
        }
        out.flush(); out.close(); is.close();
        cv.clear();
        cv.put(MediaStore.MediaColumns.IS_PENDING, 0);
        getContentResolver().update(uri, cv, null, null);
        notifyDone(fname, uri);
        runOnUiThread(() -> {
            statusLine.setTextColor(ACC);
            statusLine.setText("saved " + fname + " · in Downloads/Grab");
            btnDl.setEnabled(true); btnDl.setAlpha(1f);
            refreshLibrary(); refreshRecent();
        });
    }

    // ---------- on-device engine (yt-dlp: no servers, no keys) ----------

    String hostOf(String raw) {
        String s = raw.trim(); if (!s.contains("://")) s = "https://" + s;
        try { URL u = new URL(s); return u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.US); } catch (Exception e) { return ""; }
    }

    boolean ytdlMarker() { return new File(getFilesDir(), "ytdl_ready").exists(); }

    void ytdlSetup() throws Exception {
        if (ytdlMarker()) return;
        YoutubeDL.getInstance().init(this);
        FFmpeg.getInstance().init(this);
        YoutubeDL.getInstance().updateYoutubeDL(this, YoutubeDL.UpdateChannel._STABLE);
        new File(getFilesDir(), "ytdl_ready").createNewFile();
    }

    void updateEngine() {
        if (engineStatus == null) return;
        engineStatus.setText("updating…"); engineStatus.setTextColor(MUT);
        new Thread(() -> {
            String out;
            try {
                ytdlSetup();
                YoutubeDL.getInstance().updateYoutubeDL(this, YoutubeDL.UpdateChannel._STABLE);
                String v = YoutubeDL.getInstance().version(this);
                out = "engine updated" + (v.length() > 0 ? " · yt-dlp " + v : "");
            } catch (Exception ex) { out = "update failed: " + (ex.getMessage() == null ? "unknown" : ex.getMessage()); }
            final String f = out;
            runOnUiThread(() -> { engineStatus.setText(f); engineStatus.setTextColor(f.startsWith("engine updated") ? ACC : RED_TXT()); });
        }, "grab-eng").start();
    }

    void runYtdl(final String raw) {
        final String url = raw.contains("://") ? raw : "https://" + raw;
        new Thread(() -> {
            try {
                if (!ytdlMarker()) {
                    runOnUiThread(() -> statusLine.setText("first run: setting up the extractor, about a minute…"));
                    ytdlSetup();
                }
                runOnUiThread(() -> statusLine.setText("reading the link…"));
                YoutubeDLRequest req = new YoutubeDLRequest(url);
                req.addOption("--no-playlist");
                req.addOption("--newline");
                req.addOption("--no-mtime");
                req.addOption("-o", new File(ytdlDir, "%(title).100B.%(ext)s").getAbsolutePath());
                if (mode == 1) {
                    req.addOption("-f", "bestaudio/best");
                    req.addOption("-x");
                    req.addOption("--audio-format", af);
                    req.addOption("--audio-quality", abr + "K");
                } else {
                    String h = vq.equals("max") ? "4320" : vq;
                    req.addOption("-f", "bv*[ext=mp4][height<=" + h + "]+ba[ext=m4a]/b[ext=mp4][height<=" + h + "]/b[height<=" + h + "]/b");
                    req.addOption("--merge-output-format", container.equals("webm") ? "webm" : "mp4");
                }
                Function3<Float, Long, String, Unit> cb = new Function3<Float, Long, String, Unit>() {
                    public Unit invoke(Float p, Long eta, String line) {
                        final int pct = p == null ? 0 : Math.round(p * 100f);
                        runOnUiThread(() -> {
                            if (pct > 0) {
                                progBar.setIndeterminate(false);
                                progBar.setProgress(pct);
                                statusLine.setText(pct + "% downloaded");
                                notifyProgress("downloading", pct, 100, false);
                            } else {
                                notifyProgress("downloading", 0, 0, true);
                            }
                        });
                        return Unit.INSTANCE;
                    }
                };
                YoutubeDL.getInstance().execute(req, "grab", cb);
                File best = null;
                File[] files = ytdlDir.listFiles();
                if (files != null) for (File f : files) if (f.isFile() && !f.getName().endsWith(".part") && (best == null || f.lastModified() > best.lastModified())) best = f;
                if (best == null) throw new Exception("nothing was extracted");
                String fname = best.getName().replaceAll("[\\/:*?\"<>|]", "_");
                publishYtdl(best, fname);
                if (files != null) for (File f : files) f.delete();
            } catch (Exception e) {
                String m = e.getMessage() == null ? "couldn't extract on device" : e.getMessage();
                if (m.length() > 200) m = m.substring(0, 200);
                final String fm = m;
                runOnUiThread(() -> {
                    statusLine.setText(fm);
                    statusLine.setTextColor(RED_TXT());
                    btnDl.setEnabled(true); btnDl.setAlpha(1f);
                    progBar.setIndeterminate(false);
                });
            }
        }, "grab-ytdl").start();
    }

    void publishYtdl(File f, String fname) throws Exception {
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
        runOnUiThread(() -> {
            progBar.setIndeterminate(false);
            progBar.setProgress(100);
            statusLine.setTextColor(ACC);
            statusLine.setText("saved " + fname + " · in Downloads/Grab");
            btnDl.setEnabled(true); btnDl.setAlpha(1f);
            refreshLibrary(); refreshRecent();
        });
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
        try {
            String[] proj = {MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME,
                    MediaStore.Downloads.SIZE, MediaStore.Downloads.DATE_ADDED};
            android.database.Cursor c = getContentResolver().query(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI, proj,
                    MediaStore.MediaColumns.RELATIVE_PATH + " LIKE ?",
                    new String[]{"Download/Grab%"},
                    MediaStore.Downloads.DATE_ADDED + " DESC");
            int shown = 0;
            if (c != null) {
                while (c.moveToNext() && shown < 3) {
                    recentList.addView(libRow(c.getLong(0), c.getString(1), c.getLong(2), c.getLong(3)));
                    shown++;
                }
                c.close();
            }
        } catch (Exception ignored) {}
    }

    @Override protected void onResume() {
        super.onResume();
        updateDetect();
        if (libView.getVisibility() == View.VISIBLE) refreshLibrary();
    }
}
