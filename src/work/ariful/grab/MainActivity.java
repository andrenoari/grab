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
    LinearLayout cardActive, detectWrap;
    View detectDot;
    TextView detectText, statusLine, storageLine, testStatus, btnDl, actTitle, actSub, btnCancel;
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
        root.addView(dock);
        setContentView(root);
        showTab(0);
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
        sc.setFillViewport(true);
        sc.addView(col, new ScrollView.LayoutParams(-1, -1));
        v.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1f));

        TextView h = label("Grab", 34, TXT, true);
        h.setGravity(Gravity.CENTER_HORIZONTAL);
        col.addView(h, new LinearLayout.LayoutParams(-1, -2));
        TextView subT = label("paste a link from anywhere", 14, MUT, false);
        subT.setGravity(Gravity.CENTER_HORIZONTAL);
        col.addView(subT, new LinearLayout.LayoutParams(-1, -2));
        col.addView(space(16));
        LinearLayout spacerTop = new LinearLayout(this);
        col.addView(spacerTop, new LinearLayout.LayoutParams(-1, 0, 1f));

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
            public void onTextChanged(CharSequence c, int a, int b2, int d) {}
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

        // download button
        btnDl = chip("Download", true);
        btnDl.setTextSize(16);
        btnDl.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(56)));
        btnDl.setOnClickListener(vv -> { forceAudio = false; startDownload(); });
        btnDl.setOnLongClickListener(vv -> { forceAudio = true; toast("ripping the audio from this link"); startDownload(); return true; });
        col.addView(btnDl);
        col.addView(space(14));

        // download queue cards
        queueWrap = new LinearLayout(this);
        queueWrap.setOrientation(LinearLayout.VERTICAL);
        col.addView(queueWrap);
        col.addView(space(10));

        LinearLayout recentList = new LinearLayout(this);
        recentList.setOrientation(LinearLayout.VERTICAL);
        col.addView(recentList);
        col.addView(space(8));
        LinearLayout spacerBottom = new LinearLayout(this);
        col.addView(spacerBottom, new LinearLayout.LayoutParams(-1, 0, 1f));

        v.setTag(R.id.tag_list, recentList);
        return v;
    }

    View space(int h) { View s = new View(this); s.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(h))); return s; }

    void toast(String t) { Toast.makeText(this, t, Toast.LENGTH_SHORT).show(); }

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
        TextView sh = label("Settings", 34, TXT, true);
        sh.setGravity(Gravity.CENTER_HORIZONTAL);
        v.addView(sh, new LinearLayout.LayoutParams(-1, -2));
        v.addView(space(16));
        ScrollView scv = new ScrollView(this);
        scv.setVerticalScrollBarEnabled(false);
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        scv.addView(inner, new ScrollView.LayoutParams(-1, -2));
        v.addView(scv, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout pc = card(this, 20, 16, SURF, true);
        pc.addView(label("PREFERRED", 12, MUT, true));
        pc.addView(space(12));
        pc.addView(prefRow("Video quality", new String[]{"Best", "1080p", "720p", "480p"}, new String[]{"best", "1080", "720", "480"}, "vq"));
        pc.addView(space(14));
        pc.addView(prefRow("Video format", new String[]{"MP4", "MKV", "WebM"}, new String[]{"mp4", "mkv", "webm"}, "container"));
        pc.addView(space(14));
        pc.addView(prefRow("Audio", new String[]{"MP3", "M4A", "Opus"}, new String[]{"mp3", "m4a", "opus"}, "af"));
        pc.addView(space(14));
        pc.addView(prefRow("Images", new String[]{"JPG", "PNG", "Original"}, new String[]{"jpg", "png", "orig"}, "imgfmt"));
        inner.addView(pc);
        inner.addView(space(12));

        LinearLayout xc = card(this, 20, 14, SURF, true);
        xc.addView(label("EXTRAS", 12, MUT, true));
        xc.addView(space(10));
        xc.addView(toggleRow("Whole playlist", "playlist", false));
        xc.addView(space(14));
        xc.addView(toggleRow("Subtitles", "subs", false));
        xc.addView(space(14));
        xc.addView(toggleRow("Metadata + thumbnail", "meta", true));
        xc.addView(space(14));
        xc.addView(toggleRow("Grab on share", "sharegrab", true));
        inner.addView(xc);
        inner.addView(space(12));

        LinearLayout ec = card(this, 20, 14, SURF, true);
        ec.addView(label("ENGINE", 12, MUT, true));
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
        inner.addView(ec);
        inner.addView(space(12));

        LinearLayout c = card(this, 20, 14, SURF, true);
        c.addView(label("OTHER SITES · your own cobalt server (optional)", 12, MUT, true));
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
            String s2 = serverBox.getText().toString().trim();
            while (s2.endsWith("/")) s2 = s2.substring(0, s2.length() - 1);
            prefs.edit().putString("api", s2).apply();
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
        inner.addView(c);
        inner.addView(space(12));
        TextView note = label("youtube, instagram and anything the community servers can't handle are extracted on your phone — no keys, no servers. public content only: private or logged-in posts aren't touched. long-press download to rip audio. extras sit in settings: whole playlist, subtitles, tags + cover art, grab on share.", 12, MUT, false);
        inner.addView(note);
        inner.addView(space(16));
        String ver;
        try { ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { ver = "0.9"; }
        inner.addView(label("Grab " + ver + " · built for ariful", 12, MUT, false));
        return v;
    }

    LinearLayout prefRow(String name, String[] labs, String[] vals, String key) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.addView(label(name, 15, TXT, true));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String cur = prefs.getString(key, vals[0]);
        boolean have = false;
        for (String val : vals) if (val.equals(cur)) have = true;
        final String cval = have ? cur : vals[0];
        for (int i2 = 0; i2 < labs.length; i2++) {
            final String val = vals[i2];
            TextView ch = chip(labs[i2], vals[i2].equals(cval));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(34));
            if (i2 > 0) lp.setMargins(dp(8), 0, 0, 0);
            ch.setLayoutParams(lp);
            ch.setOnClickListener(vv -> {
                prefs.edit().putString(key, val).apply();
                for (int k = 0; k < row.getChildCount(); k++) {
                    TextView sib = (TextView) row.getChildAt(k);
                    GradientDrawable g = (GradientDrawable) sib.getBackground();
                    boolean sel2 = vals[k].equals(val);
                    g.setColor(sel2 ? ACC : SURF2);
                    sib.setTextColor(sel2 ? BG : TXT);
                }
            });
            row.addView(ch);
        }
        r.addView(row);
        return r;
    }

    LinearLayout toggleRow(String name, final String key, boolean def) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.addView(label(name, 15, TXT, true));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String cur = prefs.getString(key, def ? "on" : "off");
        String[] labs = {"Off", "On"};
        final String[] vals = {"off", "on"};
        for (int i2 = 0; i2 < 2; i2++) {
            final String val = vals[i2];
            TextView ch = chip(labs[i2], val.equals(cur));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(34));
            if (i2 > 0) lp.setMargins(dp(8), 0, 0, 0);
            ch.setLayoutParams(lp);
            ch.setOnClickListener(vv -> {
                prefs.edit().putString(key, val).apply();
                for (int k = 0; k < row.getChildCount(); k++) {
                    TextView sib = (TextView) row.getChildAt(k);
                    GradientDrawable g = (GradientDrawable) sib.getBackground();
                    boolean sel2 = vals[k].equals(val);
                    g.setColor(sel2 ? ACC : SURF2);
                    sib.setTextColor(sel2 ? BG : TXT);
                }
            });
            row.addView(ch);
        }
        r.addView(row);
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

    static class Job {
        String raw; boolean audio; boolean isDirect;
        LinearLayout card; TextView tTitle, tSub, tStat, btnX; ProgressBar bar;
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
        j.card = card(this, 20, 14, SURF, true);
        j.tTitle = label(guess, 15, TXT, true);
        j.tTitle.setMaxLines(1); j.tTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        j.card.addView(j.tTitle);
        j.tSub = label(sub, 12, ACC, false);
        j.card.addView(j.tSub);
        j.card.addView(space(8));
        j.bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        j.bar.setProgressTintList(android.content.res.ColorStateList.valueOf(ACC));
        j.bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(SURF2));
        j.card.addView(j.bar, new LinearLayout.LayoutParams(-1, -2));
        j.card.addView(space(6));
        LinearLayout statRow = new LinearLayout(this);
        statRow.setOrientation(LinearLayout.HORIZONTAL);
        statRow.setGravity(Gravity.CENTER_VERTICAL);
        j.tStat = label("", 12, MUT, false);
        j.tStat.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        statRow.addView(j.tStat);
        j.btnX = label("✕", 14, MUT, false);
        j.btnX.setPadding(dp(10), 0, dp(2), 0);
        statRow.addView(j.btnX);
        j.card.addView(statRow);
        j.btnX.setOnClickListener(vv -> {
            if (current == j) { cancelFlag = true; toast("cancelling…"); }
            else { queue.remove(j); queueWrap.removeView(j.card); }
        });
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

    /** init must run once per app start: the engine's own flag resets when the process dies */
    void engineInit() {
        if (engineInited) return;
        try { YoutubeDL.getInstance().init(this); } catch (Exception ignored) {}
        try { FFmpeg.getInstance().init(this); } catch (Exception ignored) {}
        engineInited = true;
    }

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


    void runYtdl(final String raw, final boolean audio) {
        final String url = raw.contains("://") ? raw : "https://" + raw;
        final boolean wholeList = prefs.getString("playlist", "off").equals("on");
        final boolean wantSubs = prefs.getString("subs", "off").equals("on");
        final boolean wantMeta = prefs.getString("meta", "on").equals("on");
        new Thread(() -> {
            java.util.ArrayList<String> names = new java.util.ArrayList<>();
            java.util.ArrayList<Uri> uris = new java.util.ArrayList<>();
            try {
                if (!ytdlMarker()) {
                    runOnUiThread(() -> statusLine.setText("first run: setting up the extractor, about a minute…"));
                    ytdlSetup();
                } else {
                    engineInit();
                }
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
            TextView hint = label("downloads land in Downloads/Grab", 13, MUT, false);
            hint.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2);
            hl.setMargins(0, dp(10), 0, dp(10));
            recentList.addView(hint, hl);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (libView.getVisibility() == View.VISIBLE) refreshLibrary();
        refreshRecent();
    }
}
