package com.walter.overlay;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;

public class TranslationService extends android.accessibilityservice.AccessibilityService {
    private static final String TAG = "DeepalTranslate";
    private static final int NOTIFICATION_ID = 1001;
    private static final String CHANNEL_ID = "translation_channel";
    private static final long DEBOUNCE_MS = 350;
    private static final long[] FOLLOW_UP_SCAN_DELAYS = {400, 1200, 2500};
    private static TranslationService instance;
    // True until the first onServiceConnected of this process. The OS
    // kill / reboot that dies the process resets it (statics can't
    // survive the death), so it marks "genuinely new process" for the
    // ON->OFF reset below: a same-process service rebind must not wipe
    // an explicit in-session toggle (T-52).
    private static boolean firstConnectThisProcess = true;
    // One handle to the app-wide prefs file ("deepal", shared with
    // MainActivity). Initialized in onServiceConnected before any consumer
    // runs; the static accessors (reactivate/...) gate on instance != null,
    // which is set right before this.
    private SharedPreferences prefs;
    // T-52 state contract (T-55: extracted from onServiceConnected as a
    // pure function — the ONE decision in the ON/OFF lifecycle, now
    // testable without a device). The OS auto-rebinds an enabled
    // accessibility service after a reboot or a process kill with no user
    // action, so ON may survive a restart ONLY after a clean stop:
    //  - firstConnect: first onServiceConnected of a NEW process (the OS
    //    death resets the static; a same-process rebind must not wipe an
    //    explicit in-session toggle).
    //  - sessionAlive: the previous run ended WITHOUT onDestroy (unclean
    //    death: kill / reboot).
    //  - enabled: persisted translation state.
    //  - appOpenedServiceDown: the activity was launched while the service
    //    was down — opening the app IS the explicit enable (spec v2.10.2).
    // Returns the translation state the next connect should start with.
    static boolean computeInitialState(boolean firstConnect, boolean sessionAlive,
                                        boolean enabled, boolean appOpenedServiceDown) {
        if (firstConnect && sessionAlive && enabled && !appOpenedServiceDown) {
            return false; // unclean system restart: ON was not an explicit act
        }
        return enabled;
    }

    private InlineOverlayManager inlineManager;
    private Handler mainHandler = new Handler(Looper.getMainLooper());
    private NotificationManager notificationManager;
    private int translateCount = 0;
    private String lastPackage = "";
    private long lastScanTime = 0;
    private String lastWindowPackage = "";
    private volatile boolean translating = false;
    private final List<TextNodeInfo> translateQueue = new ArrayList<>();
    private final Set<String> queuedTexts = new HashSet<>();
    // Access-order LRU caches, guarded by cacheLock: the executor thread and the
    // main thread both read/write, so the non-thread-safe LinkedHashMap must be
    // synchronized externally
    private final Object cacheLock = new Object();
    private final Map<String, String> cacheEn = newLruCache();
    private final Map<String, String> cacheRu = newLruCache();
    private static final int CACHE_MAX_ENTRIES = 20000;
    private static final String CACHE_FILE = "translation_cache.json";
    private Map<String, String> dictEn = new HashMap<>();
    private Map<String, String> dictRu = new HashMap<>();
    // Secondary lookup index: markup-stripped form of the tagged dict keys.
    // A11y text arrives tag-stripped, so the raw tagged keys ("有<font …>…")
    // can never hit a plain dict.get — without this index those 15 entries
    // were unreachable and fell through to the network API (T-58 review).
    private volatile Map<String, String> dictEnNorm = new HashMap<>();
    private volatile Map<String, String> dictRuNorm = new HashMap<>();
    private volatile boolean dictLoaded = false;
    // Negative cache for failed API translations: without it a persistently
    // unreachable endpoint means an infinite retry storm on every 3s
    // watchdog scan (T-58 review). Per-text backoff: 5 min doubling, cap 1 h.
    private final Map<String, Integer> failCounts = new ConcurrentHashMap<>();
    private final Map<String, Long> retryAfter = new ConcurrentHashMap<>();
    // Texts the running batch is translating: a scan mid-batch must not
    // re-queue them (the cache write lands only at batch end)
    private final Set<String> inFlight = ConcurrentHashMap.newKeySet();

    // Static per-resource-id textSize (sp) map extracted from the decompiled
    // Deepal APK (tools/decompile_ids.py -> assets/view_profiles.json). Only
    // ids that declare exactly one textSize across all their layouts are
    // carried; everything else (server text, sizes set in code or via styles)
    // is absent and falls back to the height-based estimate.
    private volatile Map<String, Integer> viewProfiles = new HashMap<>();
    // Step-4 alignment classifier (see ProfileAlign). Built by
    // loadViewProfiles() before the overlay manager is constructed;
    // null until the profile loads (the manager treats null as all-NONE).
    private volatile ProfileAlign alignClassifier;
    // Ids whose text is left-aligned in EVERY layout the app ships (no
    // layout declares a horizontal center gravity). Held for the overlay
    // manager: those pills may be left-anchored unconditionally, which the
    // px-calibrated centering gates are not.
    private volatile Set<String> startLockedIds = new HashSet<String>();
    // T-36a iter 3 (DESIGN.md, 10-23): per-node gravity facts for nodes whose
    // resource-id is EMPTY (the id profile cannot reach them — boundary
    // recorded there). Key = text + "|" + dp width x dp height (half-dp
    // grid, d2.25), value = "start" | "center" = the APP's alignment fact
    // (layout oracle + baseline), NOT the overlay's own rendered gravity.
    // Built by loadEmptyIdAlign() before the first scan; null entries / a
    // missing asset = the legacy length heuristic (the known limitation).
    private volatile Map<String, String> emptyIdAlign = new HashMap<>();
    // The EMPTY-ID-FALLBACK line is printed once per app session per key
    // (never cleared — a 38-empty-id screen must not spam the logcat, and a
    // repeatedly visited node must be logged once, not per scan).
    private final Set<String> emptyFallbackLogged = new HashSet<String>();
    // The TITLE-DEDUP line is printed once per app session per source text
    // (same session-once pattern: a collapsing bar is re-scanned every 3s
    // watchdog tick, and the pair must be logged once, not per scan).
    private final Set<String> dedupLogged = new HashSet<String>();
    private boolean translationEnabled = true;
    private boolean trailingScanScheduled = false;
    private int scanEpoch = 0;
    // Last foreground package seen via TYPE_WINDOW_STATE_CHANGED. Overlay
    // placement is gated on this so a batch that was started in Deepal cannot
    // recreate pills over another app after the user has already left.
    private volatile String activePackage = "";
    private static final long WATCHDOG_MS = 3000;
    private static final long FOREIGN_WINDOW_CLEAR_DELAY_MS = 500;
    private final Runnable watchdogScan = new Runnable() {
        @Override
        public void run() {
            if (translationEnabled) scanWindow();
            mainHandler.postDelayed(this, WATCHDOG_MS);
        }
    };
    // Delayed cancellable clear: app startup/scroll emits transient foreign
    // windows (SystemUI transitions, toasts). An instant clearAll on each one
    // wiped live overlays — they reappeared only after the next successful scan
    private final Runnable foreignClearRunnable = () -> {
        if (!translationEnabled) return;
        if (inlineManager != null) inlineManager.clearAll();
    };

    private void scheduleForeignClear() {
        mainHandler.removeCallbacks(foreignClearRunnable);
        mainHandler.postDelayed(foreignClearRunnable, FOREIGN_WINDOW_CLEAR_DELAY_MS);
    }

    private void cancelForeignClear() {
        mainHandler.removeCallbacks(foreignClearRunnable);
    }
    private final Runnable trailingScan = () -> {
        trailingScanScheduled = false;
        if (translationEnabled) scanWindow();
    };
    private android.widget.TextView toggleButton;
    private android.view.WindowManager toggleWm;
    // Drag state (T-53): finger position and window corner at DOWN. MOVE
    // places the window ABSOLUTELY from this anchor (updateViewLayout
    // applies async, so per-event deltas accumulated on the window would
    // drift); dragMoved separates a real drag from a tap; dragBoundW/H
    // freeze the screen bounds for the gesture (rotation mid-drag is
    // exotic — the next setup re-clamps).
    private float dragAnchorRawX, dragAnchorRawY;
    private int dragAnchorWinX, dragAnchorWinY;
    private boolean dragMoved;
    private int dragBoundW, dragBoundH;
    private ExecutorService translateExecutor;
    private final Runnable retryRunnable = this::retryOverlaysIfNeeded;
    private volatile long lastNotificationTime = 0;
    private static final Pattern HTML_PATTERN = Pattern.compile("<[^>]+>");

    @Override
    public void onServiceConnected() {
        Log.i(TAG, "Service started");
        instance = this;

        notificationManager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "Deepal Translate",
                NotificationManager.IMPORTANCE_LOW);
            notificationManager.createNotificationChannel(channel);
        }

        android.accessibilityservice.AccessibilityServiceInfo config =
            new android.accessibilityservice.AccessibilityServiceInfo();
        config.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED |
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED |
            AccessibilityEvent.TYPE_VIEW_FOCUSED |
            AccessibilityEvent.TYPE_VIEW_SCROLLED |
            AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED;
        config.feedbackType = android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_GENERIC;
        config.flags = android.accessibilityservice.AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS |
            android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS |
            android.accessibilityservice.AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS;
        config.notificationTimeout = 100;
        setServiceInfo(config);

        // Load the id map before the manager is built: the left-anchor lock
        // set, the per-id real font (decoupled sizing) and the step-4
        // alignment classifier are layout inputs; the empty-id gravity
        // facts (T-36a iter 3) feed the spec builders at scan time.
        loadViewProfiles();
        loadEmptyIdAlign();
        inlineManager = new InlineOverlayManager(this, startLockedIds,
            viewProfiles, alignClassifier);

        // T-52: the state decision lives in computeInitialState (pure,
        // unit-tested — see T-55); the markers: session_alive is set here
        // and cleared in onDestroy (clean stop removes it, unclean death
        // leaves it), app_opened_service_down is the activity's one-shot
        // flag consumed here and also cleared in onDestroy.
        prefs = getSharedPreferences("deepal", MODE_PRIVATE);
        boolean firstConnect = firstConnectThisProcess;
        firstConnectThisProcess = false;
        boolean appOpenedServiceDown = prefs.getBoolean("app_opened_service_down", false);
        if (appOpenedServiceDown) prefs.edit().remove("app_opened_service_down").apply();
        boolean prevSessionAlive = prefs.getBoolean("session_alive", false);
        boolean persistedEnabled = prefs.getBoolean("translation_enabled", false);
        translationEnabled = computeInitialState(firstConnect, prevSessionAlive,
            persistedEnabled, appOpenedServiceDown);
        if (translationEnabled != persistedEnabled) {
            // Only the T-52 reset can diverge (the function never flips
            // OFF->ON): the system restarted the service after an unclean
            // stop — persist the decision (idempotent: no delta, no write)
            prefs.edit().putBoolean("translation_enabled", translationEnabled).apply();
            Log.i(TAG, "Service restarted by system after unclean stop: "
                + "translation reset to OFF");
        }
        prefs.edit().putBoolean("session_alive", true).apply();

        if (translationEnabled) {
            updateNotification("Ready — open Deepal");
            setupToggleButton();
            updateToggleButtonAppearance();
        } else {
            updateNotification("Disabled");
        }

        loadDictionary();
        loadPersistentCache();
        translateExecutor = Executors.newSingleThreadExecutor();

        // Watchdog: some pages never fire accessibility events (fragments,
        // lazy-loaded content) — periodic rescan catches them
        mainHandler.postDelayed(watchdogScan, WATCHDOG_MS);

        retryOverlaysIfNeeded();
    }

    private void retryOverlaysIfNeeded() {
        if (!translationEnabled) return;
        if (!Settings.canDrawOverlays(this)) {
            mainHandler.postDelayed(retryRunnable, 2000);
            return;
        }
        if (toggleButton == null) {
            setupToggleButton();
        }
    }

    private static Map<String, String> newLruCache() {
        return new LinkedHashMap<String, String>(256, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
                return size() > CACHE_MAX_ENTRIES;
            }
        };
    }

    // Store under the raw form and the normalized one (when they differ) so
    // lookups hit regardless of which form the node carried
    private void cachePut(Map<String, String> cache, String k, String v) {
        synchronized (cacheLock) {
            cache.put(k, v);
            String n = normalizeForKey(k);
            if (n != null) cache.put(n, v);
        }
    }

    private String cacheGet(Map<String, String> cache, String k) {
        synchronized (cacheLock) {
            String v = cache.get(k);
            if (v == null) v = cache.get(normalizeForKey(k));
            return v;
        }
    }

    private int cacheSize(Map<String, String> cache) {
        synchronized (cacheLock) { return cache.size(); }
    }

    private void loadDictionary() {
        new Thread(() -> {
            for (int attempt = 1; attempt <= 3 && !dictLoaded; attempt++) {
                try {
                    Map<String, String> en = loadDictFromAssets("dict_zh_en.json");
                    Map<String, String> ru = loadDictFromAssets("dict_zh_ru.json");
                    Map<String, String> enN = buildNormalizedIndex(en);
                    Map<String, String> ruN = buildNormalizedIndex(ru);
                    dictEn = en;
                    dictRu = ru;
                    dictEnNorm = enN;
                    dictRuNorm = ruN;
                    // volatile write last: publishes the four maps above to
                    // readers that observe dictLoaded == true
                    dictLoaded = true;
                    Log.i(TAG, "Dictionary loaded: EN=" + dictEn.size() + " RU=" + dictRu.size());
                    updateNotification("Dict loaded: " + dictEn.size() + " entries");
                } catch (Exception e) {
                    Log.e(TAG, "Dictionary load failed (attempt " + attempt + "/3): " + e.getMessage());
                    try { Thread.sleep(1000); } catch (InterruptedException ie) { return; }
                }
            }
        }).start();
    }

    private void loadViewProfiles() {
        try {
            JSONObject obj = new JSONObject(readAll(
                getAssets().open("view_profiles.json")));
            Map<String, Integer> map = new HashMap<>();
            Set<String> locks = new HashSet<String>();
            // Step-4 alignment-class input sets (DESIGN.md «Шаг 4»): ids with
            // a DEFINITE single alignment flag. g:"center" without a p-inset
            // clash (a g+p id carries contradictory placement facts — it is
            // routed to MIXED, the px gates stay the decider until
            // decompile_ids.py resolves the id, step-4 debt). sl+g is the
            // same clash in the other direction; the audit tool
            // (tools/audit_profile_conflicts.py) reports both intersections.
            Set<String> centers = new HashSet<String>();
            Set<String> buttons = new HashSet<String>();
            Set<String> mixed = new HashSet<String>();
            java.util.Iterator<String> keys = obj.keys();
            while (keys.hasNext()) {
                String id = keys.next();
                org.json.JSONArray v = obj.getJSONArray(id);
                // [sp] | [sp|null, {g,p,fw,sl,btn,mx}] — sp is used later for
                // the decoupled font; sl marks ids with no horizontal-center
                // gravity in any layout (the left-anchor lock set).
                if (v.length() > 0 && !v.isNull(0)) {
                    map.put(id, (int) Math.round(v.getDouble(0)));
                }
                boolean sl = false, g = false, btn = false, mx = false;
                Boolean p = null;
                if (v.length() > 1 && v.get(1) instanceof org.json.JSONObject) {
                    org.json.JSONObject f = (org.json.JSONObject) v.get(1);
                    sl = f.optInt("sl", 0) == 1;
                    g = "center".equals(f.optString("g", null));
                    btn = f.optInt("btn", 0) == 1;
                    mx = f.optInt("mx", 0) == 1;
                    if (f.has("p")) p = Boolean.TRUE; // value unused: only
                }                                       // presence clashes with g
                if (sl) locks.add(id);
                if (ProfileAlign.isClash(sl, g, mx, btn, p != null)) {
                    mixed.add(id); // g↔p or sl+g contradiction: px fallback
                } else if (mx) {
                    mixed.add(id);
                } else if (btn) {
                    buttons.add(id);
                } else if (g) {
                    centers.add(id);
                }
            }
            viewProfiles = map;
            startLockedIds = locks;
            alignClassifier = ProfileAlign.of(locks, centers, buttons, mixed);
            Log.i(TAG, "View profiles loaded: " + map.size() + " ids, "
                + locks.size() + " start-locks, align=" + alignClassifier.size()
                + " (center " + alignClassifier.count(
                    ProfileAlign.AlignSource.PROFILE_CENTER)
                + ", start " + alignClassifier.count(
                    ProfileAlign.AlignSource.PROFILE_START)
                + ", btn " + alignClassifier.count(
                    ProfileAlign.AlignSource.PROFILE_BTN)
                + ", mixed " + alignClassifier.count(
                    ProfileAlign.AlignSource.MIXED) + ")");
        } catch (Exception e) {
            Log.e(TAG, "View profiles load failed (estimates stay active): "
                + e.getMessage());
        }
    }

    // T-36a iter 3 (DESIGN.md «КОНТРАКТ Т-36a итерации №3», 10-23): the
    // empty-id gravity facts. Separate asset from view_profiles.json because
    // its key is NOT a resource-id (it is empty by definition) — it is
    // "text|dpWxdpH", the node's text plus its density-normalized box, which
    // is what uniquely identifies a no-id TextView at runtime. Flat map,
    // "start" | "center" only; anything unparsable is dropped (a corrupt
    // entry must never crash the boot and never mis-gravity a node).
    private void loadEmptyIdAlign() {
        try {
            JSONObject obj = new JSONObject(readAll(
                getAssets().open("empty_id_align.json")));
            Map<String, String> align = new HashMap<>();
            JSONArray names = obj.names();
            if (names != null) {
                for (int i = 0; i < names.length(); i++) {
                    String k = names.getString(i);
                    String v = obj.optString(k, null);
                    // Only "text|dpWxdpH" keys with a definite align value;
                    // comment/metadata keys (e.g. "_comment") are skipped.
                    if (k == null || v == null || k.indexOf('|') < 0) continue;
                    if (!v.equals("start") && !v.equals("center")) continue;
                    align.put(k, v);
                }
            }
            emptyIdAlign = align;
            Log.i(TAG, "Empty-id align loaded: " + align.size() + " nodes");
        } catch (Exception e) {
            // Optional asset: without it every empty-id node keeps the
            // legacy length heuristic (iter 3 boundary, not a failure).
            Log.w(TAG, "Empty-id align load failed (heuristic stays active): "
                + e.getMessage());
        }
    }

    // Single centered-verdict (T-36a iter 3, DESIGN.md «КОНТРАКТ
    // Т-36a итерации №3»): for EMPTY-id nodes the baseline data fact
    // (empty_id_align.json) wins when present — the app's alignment, not the
    // length guess; un-annotated empty-id nodes and ALL id-carried nodes keep
    // the legacy length heuristic byte-for-byte (id-carried nodes never log,
    // never build a key: their alignment is the id profile's domain, DESIGN
    // «Граница id-профиля»). EMPTY-ID-FALLBACK is logged once per app
    // session per key (a 38-empty-id screen must not spam the logcat; the
    // line is the signal to add the screen to the baseline).
    // sourceText = the node's CJK text (the data key — the annotation is
    // keyed by the source, not the translation). displayText = what is
    // actually rendered (RU when translated, else CJK) — the legacy length
    // heuristic measures THIS, byte-for-byte as pre-iter-3.
    boolean resolveCentered(android.graphics.Rect bounds, String viewId,
            String sourceText, String displayText,
            float estTextSizeSp, float density) {
        if (sourceText == null) sourceText = "";
        if (displayText == null) displayText = "";
        boolean emptyId = viewId == null || viewId.length() == 0;
        if (emptyId && bounds != null && bounds.width() > 0) {
            // Key must byte-match the probe's exact_key(): sourceText + "|"
            // + halfDp(w) + "x" + halfDp(h) (the runtime's own density-
            // normalized box). A miss (text changed, box rescaled) is a
            // clean fall-through to the heuristic below.
            String key = sourceText + "|" + halfDp(bounds.width() / density)
                + "x" + halfDp(bounds.height() / density);
            String fact = emptyIdAlign.get(key);
            if (fact != null) return fact.equals("center");
            if (!emptyFallbackLogged.contains(key)) {
                emptyFallbackLogged.add(key);
                Log.i(TAG, "EMPTY-ID-FALLBACK: " + key);
            }
        }
        // Legacy length heuristic (pre-iter-3 shape, unchanged for every
        // id-carried node and every node the data does not annotate).
        return bounds != null && bounds.width() > 0
            && bounds.height() < 96 * density
            && displayText.length() * estTextSizeSp * density * 0.5f
                <= bounds.width() * 0.85f
            && !displayText.contains("\n");
    }

    // half-dp (half-unit) on the 2.25 calibration grid, Java-number formatted
    // (320 not 320.0) so the key byte-matches tools/_annotate_emptyid_align.py.
    private static String halfDp(float pxOverDensity) {
        double v = Math.round(pxOverDensity * 2) / 2.0;
        if (v == Math.floor(v)) return String.valueOf((long) v);
        return String.valueOf(v);
    }

    private Map<String, String> loadDictFromAssets(String filename) throws IOException {
        Map<String, String> dict = new HashMap<>();
        try {
            JSONObject obj = new JSONObject(readAll(getAssets().open(filename)));
            java.util.Iterator<String> keys = obj.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                dict.put(key, obj.getString(key));
            }
        } catch (JSONException e) {
            throw new IOException("JSON parse error: " + e.getMessage());
        }
        return dict;
    }

    private static String readAll(InputStream in) throws IOException {
        try (in; java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private void loadPersistentCache() {
        new Thread(() -> {
            try {
                java.io.File f = new java.io.File(getFilesDir(), CACHE_FILE);
                if (!f.exists()) return;
                JSONObject root = new JSONObject(readAll(new java.io.FileInputStream(f)));
                JSONObject en = root.optJSONObject("en");
                JSONObject ru = root.optJSONObject("ru");
                synchronized (cacheLock) {
                    if (en != null) {
                        java.util.Iterator<String> keys = en.keys();
                        while (keys.hasNext()) {
                            String k = keys.next();
                            cacheEn.put(k, en.getString(k));
                        }
                    }
                    if (ru != null) {
                        java.util.Iterator<String> keys = ru.keys();
                        while (keys.hasNext()) {
                            String k = keys.next();
                            cacheRu.put(k, ru.getString(k));
                        }
                    }
                    Log.i(TAG, "Persistent cache loaded: EN=" + cacheEn.size() + " RU=" + cacheRu.size());
                }
            } catch (Exception e) {
                Log.w(TAG, "Persistent cache load failed: " + e.getMessage());
            }
        }).start();
    }

    private void savePersistentCache() {
        try {
            JSONObject enJson;
            JSONObject ruJson;
            synchronized (cacheLock) {
                enJson = new JSONObject(cacheEn);
                ruJson = new JSONObject(cacheRu);
            }
            JSONObject root = new JSONObject();
            root.put("en", enJson);
            root.put("ru", ruJson);
            java.io.File dir = getFilesDir();
            java.io.File tmp = new java.io.File(dir, CACHE_FILE + ".tmp");
            java.io.File dst = new java.io.File(dir, CACHE_FILE);
            try (java.io.FileOutputStream os = new java.io.FileOutputStream(tmp)) {
                os.write(root.toString().getBytes(StandardCharsets.UTF_8));
            }
            if (dst.exists()) dst.delete();
            if (!tmp.renameTo(dst)) {
                Log.w(TAG, "Persistent cache rename failed");
            }
        } catch (Exception e) {
            Log.w(TAG, "Persistent cache save failed: " + e.getMessage());
        }
    }

    // Persisted drag position (T-53): window top-left corner in px,
    // absolute screen coords (Gravity.TOP|LEFT). Both -1 = never dragged
    // -> default top-right spot. Saved on every drag release so the spot
    // survives service restarts/reboots — T-52 reconnects happen often
    // and the button must not snap back to the corner every time.
    private static final String PREF_TOG_X = "toggle_x";
    private static final String PREF_TOG_Y = "toggle_y";

    private void setupToggleButton() {
        if (!Settings.canDrawOverlays(this)) {
            Log.w(TAG, "No overlay permission, skipping toggle button");
            return;
        }
        try {
            toggleWm = (android.view.WindowManager) getSystemService(WINDOW_SERVICE);
            android.util.DisplayMetrics dm = getResources().getDisplayMetrics();

            toggleButton = new android.widget.TextView(this);

            int size = (int)(40 * dm.density);
            android.view.WindowManager.LayoutParams params = new android.view.WindowManager.LayoutParams(
                size, size,
                android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                android.graphics.PixelFormat.TRANSLUCENT);
            // Absolute coords (TOP|LEFT): a drag rewrites params.x/y
            // directly; with the old TOP|END offsets the offset would have
            // to be re-derived on every move.
            params.gravity = android.view.Gravity.TOP | android.view.Gravity.LEFT;
            // T-51 class: without this the WM clamps any window whose top
            // is above the cutout band (y<153) and renders it lower than
            // requested — and a dragged button can be parked up there, so
            // the restored position would render offset from the drop spot.
            params.layoutInDisplayCutoutMode =
                android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;

            // Real screen: the service's resource context reports WINDOW
            // metrics (system bars subtracted — see realDisplaySize),
            // while the overlay lives in the full-display space.
            int[] screen = new int[2];
            realDisplaySize(screen);

            // Restored drag position, clamped to the CURRENT screen
            // (rotation / a larger screen in an older build). First run:
            // the former spot (20dp from the right edge, 120dp from top).
            int savedX = prefs.getInt(PREF_TOG_X, -1);
            int savedY = prefs.getInt(PREF_TOG_Y, -1);
            if (savedX < 0 || savedY < 0) {
                savedX = screen[0] - size - (int)(20 * dm.density);
                savedY = (int)(120 * dm.density);
            }
            params.x = Math.max(0, Math.min(savedX, screen[0] - size));
            params.y = Math.max(0, Math.min(savedY, screen[1] - size));

            // Drag + tap in one listener: a press moving beyond the slop
            // drags the window; a press that doesn't move is the former
            // click (toggle).
            final int slop = (int)(10 * dm.density);
            toggleButton.setOnTouchListener((v, ev) -> {
                switch (ev.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        dragAnchorRawX = ev.getRawX();
                        dragAnchorRawY = ev.getRawY();
                        dragAnchorWinX = params.x;
                        dragAnchorWinY = params.y;
                        dragMoved = false;
                        int[] b = new int[2];
                        realDisplaySize(b);
                        dragBoundW = b[0];
                        dragBoundH = b[1];
                        return true;
                    case android.view.MotionEvent.ACTION_MOVE: {
                        if (!dragMoved
                            && Math.abs(ev.getRawX() - dragAnchorRawX) < slop
                            && Math.abs(ev.getRawY() - dragAnchorRawY) < slop) {
                            return true;
                        }
                        dragMoved = true;
                        params.x = Math.max(0, Math.min(
                            dragAnchorWinX + (int)(ev.getRawX() - dragAnchorRawX),
                            dragBoundW - size));
                        params.y = Math.max(0, Math.min(
                            dragAnchorWinY + (int)(ev.getRawY() - dragAnchorRawY),
                            dragBoundH - size));
                        toggleWm.updateViewLayout(toggleButton, params);
                        return true;
                    }
                    case android.view.MotionEvent.ACTION_UP:
                    case android.view.MotionEvent.ACTION_CANCEL:
                        if (dragMoved) {
                            // Remember the spot (already clamped in MOVE)
                            prefs
                                .edit().putInt(PREF_TOG_X, params.x)
                                .putInt(PREF_TOG_Y, params.y).apply();
                        } else if (ev.getActionMasked() == android.view.MotionEvent.ACTION_UP) {
                            toggleTranslation();
                        }
                        return true;
                    default:
                        return false;
                }
            });

            toggleWm.addView(toggleButton, params);
        } catch (Exception e) {
            Log.e(TAG, "Toggle button failed: " + e.getMessage());
            // leave the guard able to re-create: a detached-but-non-null
            // toggleButton would never be re-added after a transient WM
            // failure (T-58 review)
            toggleButton = null;
        }
    }

    // The former click body (reached from a no-move touch on the draggable
    // button, T-53)
    private void toggleTranslation() {
        translationEnabled = !translationEnabled;
        updateToggleButtonAppearance();
        prefs
            .edit().putBoolean("translation_enabled", translationEnabled).apply();
        if (!translationEnabled) {
            mainHandler.post(() -> {
                if (inlineManager != null) inlineManager.clearAll();
            });
            updateNotification("Translation OFF");
        } else {
            updateNotification("Translation ON");
        }
    }

    private void updateToggleButtonAppearance() {
        if (toggleButton == null) return;
        toggleButton.setTextSize(10);
        toggleButton.setTextColor(0xFFFFFFFF);
        toggleButton.setGravity(android.view.Gravity.CENTER);
        int pad = (int)(8 * getResources().getDisplayMetrics().density);
        toggleButton.setPadding(pad, pad, pad, pad);
        int bgColor = translationEnabled ? 0xCC4CAF50 : 0xCC999999;
        android.graphics.drawable.GradientDrawable shape = new android.graphics.drawable.GradientDrawable();
        shape.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        shape.setCornerRadius(12 * getResources().getDisplayMetrics().density);
        shape.setColor(bgColor);
        toggleButton.setBackground(shape);
        toggleButton.setText(translationEnabled ? "ON" : "OFF");
    }

    private boolean updateNotification(String text) {
        if (notificationManager == null) return false;
        long now = System.currentTimeMillis();
        if (now - lastNotificationTime < 2000) return false;
        lastNotificationTime = now;
        Intent intent = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification notification = new Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Deepal Translate v" + BuildConfig.VERSION_NAME)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .setOngoing(true)
            .setContentIntent(pi)
            .build();

        notificationManager.notify(NOTIFICATION_ID, notification);
        return true;
    }

    private volatile String lastNotifText = "";

    private void updateNotificationOnce(String text) {
        if (text.equals(lastNotifText)) return;
        // consume the dedup key ONLY on a successful post: a throttled post
        // would otherwise swallow the status line forever (T-58 review)
        if (updateNotification(text)) lastNotifText = text;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || !translationEnabled) return;

        int type = event.getEventType();

        // Detect leaving target app — only clear when package actually changes
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            CharSequence pkg = event.getPackageName();
            if (pkg != null) {
                String packageName = pkg.toString();
                if (!packageName.equals(lastWindowPackage)) {
                    lastWindowPackage = packageName;
                    activePackage = packageName;
                    // Any foreground change invalidates in-flight API batches
                    // and scheduled follow-up scans: their bounds belong to
                    // the previous window and must not be placed elsewhere
                    scanEpoch++;

                    if (!isTargetPackage(packageName)) {
                        scheduleForeignClear();
                        return;
                    }
                    cancelForeignClear();
                    // New target window: content may render asynchronously —
                    // re-scan a few times to catch late-loaded text
                    int epoch = scanEpoch;
                    for (long delay : FOLLOW_UP_SCAN_DELAYS) {
                        mainHandler.postDelayed(() -> {
                            if (epoch != scanEpoch) return;
                            if (translationEnabled) scanWindow();
                        }, delay);
                    }
                }
            }
        }

        // Trailing debounce: the last event of a burst always triggers a scan
        long now = System.currentTimeMillis();
        if (now - lastScanTime >= DEBOUNCE_MS) {
            lastScanTime = now;
            mainHandler.removeCallbacks(trailingScan);
            trailingScanScheduled = false;
            mainHandler.post(this::scanWindow);
        } else if (!trailingScanScheduled) {
            trailingScanScheduled = true;
            mainHandler.postDelayed(trailingScan, DEBOUNCE_MS);
        }
    }

    // Whether overlays may be drawn over a window of this package
    private boolean isTargetPackage(String packageName) {
        if (packageName == null) return false;
        return prefs.getBoolean("scan_all", false)
            || packageName.equals("deepal.com.cn.app")
            || packageName.startsWith("deepal.com.cn.")
            || packageName.contains("changan");
    }

    private void scanWindow() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;

        String packageName = root.getPackageName() != null ?
            root.getPackageName().toString() : "";
        activePackage = packageName;

        int targetLang = prefs.getInt("target_lang", 0);
        boolean wordWrap = prefs.getBoolean("word_wrap", false);
        // T-41 (DESIGN.md): the "dark_overlay" pref is now the user's
        // "Translucent overlay" mode — ON = window alpha 0.8, OFF = 1.0.
        float overlayAlpha = prefs.getBoolean("dark_overlay", false)
            ? InlineOverlayManager.ALPHA_USER_TRANSPARENT : 1.0f;

        if (!isTargetPackage(packageName)) {
            root.recycle();
            return;
        }

        boolean packageChanged = !packageName.equals(lastPackage);
        lastPackage = packageName;

        List<TextNodeInfo> chineseNodes = new ArrayList<>();
        collectChineseNodes(root, chineseNodes);
        root.recycle();

        // T-43 (DESIGN.md, 10-27): a collapsing app-bar keeps BOTH title
        // TextViews in the a11y tree while the large one is only alpha-faded
        // (the app's layout_anim_appbar: tvBigTitle fades by alpha,
        // tvSmallTitle is visibility-animated; a11y exposes neither). The
        // two nodes carry the SAME source text and their on-screen rects
        // strictly overlap → two pills over one visible label ("Поделиться
        // ав" + "Поделиться авто" on the share page). Keep the node LATER in
        // traversal: the later sibling draws on top, i.e. is the visible one
        // (18sp small title while scrolled; in the expanded state
        // tvSmallTitle is absent from the tree, so nothing is dropped there).
        // STRICT overlap only (ox>0 && oy>0): touching edges (oy==0) keep
        // both — the settings_car collapser pair [388,153,572,266]/
        // [0,266,960,389] touches with oy=0 and both pills are legitimate.
        // Collection level (pre-model): the mirror is fed by the baseline
        // pills.json and is unaffected; gate 1 proved 0 strict-overlap
        // same-text pairs among all 171 baseline nodes (0-delta offline).
        // No new px constants: ox/oy are zero-threshold rect comparisons.
        if (chineseNodes.size() > 1) {
            List<TextNodeInfo> survivors = new ArrayList<>();
            for (int j = 0; j < chineseNodes.size(); j++) {
                TextNodeInfo b = chineseNodes.get(j);
                int drop = -1;
                for (int i = 0; i < survivors.size(); i++) {
                    TextNodeInfo a = survivors.get(i);
                    if (!a.text.equals(b.text)) continue;
                    int ox = Math.min(a.bounds.right, b.bounds.right)
                        - Math.max(a.bounds.left, b.bounds.left);
                    int oy = Math.min(a.bounds.bottom, b.bounds.bottom)
                        - Math.max(a.bounds.top, b.bounds.top);
                    if (ox > 0 && oy > 0) {
                        drop = i;
                        break;
                    }
                }
                if (drop >= 0) {
                    TextNodeInfo a = survivors.remove(drop);
                    if (!dedupLogged.contains(b.text)) {
                        dedupLogged.add(b.text);
                        Log.i(TAG, "TITLE-DEDUP: " + b.text
                            + " kept=" + (b.viewId != null ? b.viewId : "-")
                            + " dropped=" + (a.viewId != null ? a.viewId : "-"));
                    }
                }
                survivors.add(b);
            }
            chineseNodes.clear();
            chineseNodes.addAll(survivors);
        }

        if (chineseNodes.isEmpty()) {
            // Clear stale overlays only when the window actually changed and has
            // nothing to translate — delayed, so transient foreign windows during
            // app startup don't wipe live overlays. When there IS content,
            // reconcile() below swaps old→new atomically in one frame.
            if (packageChanged) scheduleForeignClear();
            updateNotificationOnce(packageName + ": no Chinese text");
            return;
        }
        cancelForeignClear();

        // On language change reconcile() swaps texts atomically — no clearAll
        // (cache is kept per-language)
        // Volatile flag read FIRST: it synchronizes-with the dict loader's
        // write, so the plain dictEn/dictRu reads that follow are guaranteed
        // to see the loaded maps. Capturing before the volatile read could
        // legally observe dictLoaded == true together with a stale empty map
        // (JMM ordering, T-58 review).
        final boolean dictReady = dictLoaded;
        final Map<String, String> dict = dictReady
            ? ((targetLang == 0) ? dictEn : dictRu) : null;
        final Map<String, String> normDict = dictReady
            ? ((targetLang == 0) ? dictEnNorm : dictRuNorm) : null;
        final Map<String, String> cache = (targetLang == 0) ? cacheEn : cacheRu;

        float density = getResources().getDisplayMetrics().density;

        // Two-pass lookup: pass 1 reads, pass 2 writes, so the lookups never
        // race the LRU eviction of a still-needing entry within this scan
        final String[] hits = new String[chineseNodes.size()];
        for (int i = 0; i < chineseNodes.size(); i++) {
            TextNodeInfo node = chineseNodes.get(i);
            String raw = node.text;
            String norm = normalizeForKey(raw);

            String result = dict != null ? dict.get(raw) : null;
            if (result == null && norm != null && dict != null) result = dict.get(norm);
            // tagged dict keys: a11y text arrives tag-stripped, consult the
            // normalized secondary index (T-58 review)
            if (result == null && normDict != null)
                result = normDict.get(raw.replaceAll("\\s+", " ").trim());
            if (result == null) {
                result = cacheGet(cache, raw);
                if (result == null && norm != null) result = cacheGet(cache, norm);
            }
            // legacy cache/API leftovers can still hold the literal brand
            if (result != null && raw.contains("深蓝")) result = fixBrand(result, targetLang == 0 ? "en" : "ru");
            hits[i] = result;
        }
        for (int i = 0; i < chineseNodes.size(); i++) {
            TextNodeInfo node = chineseNodes.get(i);
            if (hits[i] != null) cachePut(cache, node.text, hits[i]);
        }

        final List<TextNodeInfo> toTranslate = new ArrayList<>();
        final List<InlineOverlayManager.OverlaySpec> specs = new ArrayList<>();

        for (int i = 0; i < chineseNodes.size(); i++) {
            TextNodeInfo node = chineseNodes.get(i);
            String display = hits[i] != null ? hits[i] : node.text;

            // T-36a iter 3: empty-id nodes consult the baseline align data;
            // id-carried nodes and un-annotated nodes keep the legacy
            // length heuristic (DESIGN «Граница id-профиля»).
            boolean centered = resolveCentered(node.bounds, node.viewId,
                node.text, display, node.estimatedTextSize, density);

            specs.add(new InlineOverlayManager.OverlaySpec(
                node.bounds.left + "," + node.bounds.top,
                display, node.bounds.width(), node.bounds.height(),
                node.estimatedTextSize, node.darkZone, centered,
                estimateSourceWidth(node.text, node.estimatedTextSize, density),
                node.viewId, node.clickable));
            if (hits[i] == null) {
                toTranslate.add(node);
            }
        }

        final int epochAtScan = scanEpoch;
        mainHandler.post(() -> {
            if (!translationEnabled) return;
            // Either the foreground window changed while this reconcile was
            // posted (epoch bump on every package change) or the active
            // window is foreign now — never paint a stale window's text
            if (epochAtScan != scanEpoch) return;
            if (!isTargetPackage(activePackage)) return;
            inlineManager.reconcile(specs, wordWrap, overlayAlpha);
        });

        if (!toTranslate.isEmpty()) {
            synchronized (translateQueue) {
                for (TextNodeInfo node : toTranslate) {
                    // in-flight in the running batch -> its cache write lands
                    // at batch end; re-queueing now would translate twice
                    if (inFlight.contains(node.text)) continue;
                    // negative cache: respect the backoff of failed texts
                    Long after = retryAfter.get(node.text);
                    if (after != null && System.currentTimeMillis() < after) continue;
                    if (queuedTexts.add(node.text)) {
                        translateQueue.add(node);
                    }
                }
            }
            updateNotification("Translating " + toTranslate.size() + " new...");
            startBatchIfIdle(epochAtScan);
        }
    }

    // The embedded dictionary is keyed by the raw resource values (with HTML
    // tags). Accessibility text loses the tags on rich-text nodes, so lookup the
    // normalized form too and backfill the raw form on a hit
    private static String normalizeForKey(String s) {
        if (s == null || s.indexOf('<') < 0) return null;
        return HTML_PATTERN.matcher(s).replaceAll("").replaceAll("\\s+", " ").trim();
    }

    // Markup-stripped, whitespace-collapsed index of the tagged dict keys;
    // values are stripped too so pills never render raw <font>/<a> markup
    private static Map<String, String> buildNormalizedIndex(Map<String, String> src) {
        Map<String, String> out = new HashMap<>();
        for (Map.Entry<String, String> e : src.entrySet()) {
            String k = e.getKey();
            if (k == null || k.indexOf('<') < 0) continue;
            String nk = HTML_PATTERN.matcher(k).replaceAll("").replaceAll("\\s+", " ").trim();
            if (nk.isEmpty()) continue;
            String v = e.getValue() == null ? "" : e.getValue();
            out.put(nk, HTML_PATTERN.matcher(v).replaceAll("").trim());
        }
        return out;
    }

    private void collectChineseNodes(AccessibilityNodeInfo node, List<TextNodeInfo> result) {
        collectChineseNodes(node, result, 0);
    }

    // The service's resource context reports *window* metrics (status/nav bars
    // subtracted: 1935px here), while getBoundsInScreen uses the full-display
    // coordinate space (2142px). Culling against the window height wrongly
    // pruned the bottom navigation bar (探索/服务/爱车/商城/我的 at y≈2029+).
    // Real metrics come from the display itself.
    private void realDisplaySize(int[] out) {
        try {
            android.hardware.display.DisplayManager dm =
                (android.hardware.display.DisplayManager) getSystemService(DISPLAY_SERVICE);
            if (dm != null) {
                android.view.Display disp =
                    dm.getDisplay(android.view.Display.DEFAULT_DISPLAY);
                if (disp != null) {
                    android.util.DisplayMetrics m = new android.util.DisplayMetrics();
                    disp.getRealMetrics(m);
                    out[0] = m.widthPixels;
                    out[1] = m.heightPixels;
                    return;
                }
            }
        } catch (Throwable ignored) {
        }
        android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        out[0] = m.widthPixels;
        out[1] = m.heightPixels;
    }

    private void collectChineseNodes(AccessibilityNodeInfo node, List<TextNodeInfo> result, int depth) {
        int[] size = new int[2];
        realDisplaySize(size);
        collectChineseNodes(node, result, depth, size[0], size[1]);
    }

    private void collectChineseNodes(AccessibilityNodeInfo node, List<TextNodeInfo> result,
            int depth, int screenW, int screenH) {
        if (node == null || depth > 50) return;

        CharSequence text = node.getText();
        if (text != null && text.length() > 0) {
            String s = text.toString().trim();
            // Strip HTML tags before checking; single '>' (e.g. "金融试算 >") is kept
            String clean = HTML_PATTERN.matcher(s).replaceAll("").trim();
            if (isTranslatable(clean)) {
                float density = getResources().getDisplayMetrics().density;
                Rect bounds = new Rect();
                node.getBoundsInScreen(bounds);
                // Horizontally scrolling containers (the mall's tab strip,
                // ViewPagers) keep adjacent pages in the tree at off-screen
                // coordinates; their pills would poke out on both sides of the
                // current page. Nodes fully outside the screen are invisible
                // together with everything under them — skip the subtree.
                // (zero-size container bounds are ambiguous — never prune on them)
                if (bounds.width() > 0 && bounds.height() > 0
                        && (bounds.right <= 0 || bounds.left >= screenW
                            || bounds.bottom <= 0 || bounds.top >= screenH)) {
                    return;
                }
                // Pills are only built for nodes that sit fully inside the
                // screen. A node that only partly fits horizontally (a page
                // or tab sliding across the edge) is mid-animation; its pill
                // would anchor off-screen and stick out from the page edge.
                // Keep recursing either way — partially visible children may
                // settle on-screen and be picked up in the same scan.
                // Rects that are zero-sized or inverted (right<=left) are how a
                // horizontally-scrolling container reports its off-screen pages;
                // an inverted right (e.g. -960) trivially satisfies "right<=screenW"
                // and would leak off-screen nodes into the pill list, so require
                // a well-formed, positive-area rect as well.
                if (bounds.width() > 0 && bounds.height() > 0
                        && bounds.left >= 0 && bounds.right <= screenW) {
                    // Edge strip: a tab/page whose clipped node hugs the left
                    // or right screen edge and is only a sliver wide is the
                    // previous/next carousel item mid-slide; its pill would
                    // poke across the edge ("Спо…"). Legitimate wide left-edge
                    // labels (322px "Магазин «Чэюнь»") are unaffected.
                    boolean edgeStrip = bounds.width() < 120
                        && (bounds.left < 24 || bounds.right > screenW - 24);
                    // Floating bottom tab bar: content lists scroll underneath
                    // its translucent panel. Pills for that scrolled content
                    // read as dark smears behind the tab labels — only the
                    // labels themselves (short pure-CJK: 探索/服务/爱车/商城/我的)
                    // get pills in the band.
                    boolean navBand = bounds.top >= screenH - 150;
                    if (!edgeStrip && (!navBand || isTabLabel(clean))) {
                        float textSize = estimateTextSize(bounds, density);
                        boolean darkZone = isDarkZone(node, bounds, density);
                        // Capture the short resource id now — the node is
                        // recycled right after, and computeLayout wants it for
                        // id-keyed anchoring (density-independent page-header
                        // recognition; null for nodes without a view id).
                        String shortId = shortViewId(node.getViewIdResourceName());
                        result.add(new TextNodeInfo(clean, bounds, textSize,
                            darkZone, shortId, node.isClickable()));
                    }
                }
            }
        }

        int childCount = node.getChildCount();
        for (int i = 0; i < childCount; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                collectChineseNodes(child, result, depth + 1, screenW, screenH);
                child.recycle();
            }
        }
    }

    // Bottom tab-bar labels are 2-char pure CJK (探索/服务/爱车/商城/我的);
    // anything longer that reaches the nav band is scrolled content behind the
    // translucent panel, not a label
    private static boolean isTabLabel(String clean) {
        if (clean.length() == 0 || clean.length() > 6) return false;
        for (int i = 0; i < clean.length(); i++) {
            if (!isHan(clean.charAt(i))) return false;
        }
        return true;
    }

    // The CJK ratio is computed on the visible (tag-stripped) text so that
    // markup characters from <a>/<font> tags don't water it down below the
    // 30% threshold; raw keeps the length check (markup inflates length)
    private boolean isTranslatable(String clean) {
        if (clean == null || clean.length() < 2 || clean.length() > 200) return false;
        int chineseCount = 0;
        int totalNonSpace = 0;
        for (int i = 0; i < clean.length(); i++) {
            char c = clean.charAt(i);
            if (Character.isWhitespace(c)) continue;
            totalNonSpace++;
            if (isHan(c)) chineseCount++;
        }
        return totalNonSpace > 0 && (chineseCount * 100 / totalNonSpace) >= 30;
    }

    private static boolean isHan(char c) {
        return (c >= 0x4E00 && c <= 0x9FFF) ||
            (c >= 0x3400 && c <= 0x4DBF) ||
            (c >= 0xF900 && c <= 0xFAFF);
    }

    // An overlay reads as part of the UI (instead of a foreign box) when its
    // background blends with the surface behind the original text:
    // opaque dark over the top band / a toolbar, translucent scrim elsewhere
    private boolean isDarkZone(AccessibilityNodeInfo node, Rect bounds, float density) {
        if (bounds.top < 140 * density) return true;

        // Only check the nearest 3 parents, recycling nodes as we traverse
        AccessibilityNodeInfo parent = node.getParent();
        boolean toolbar = false;
        for (int levels = 0; parent != null && levels < 3 && !toolbar; levels++) {
            AccessibilityNodeInfo next = parent.getParent();
            toolbar = isToolbarLike(parent);
            parent.recycle();
            if (!toolbar) parent = next;
            else { recycleChain(next); parent = null; }
        }
        recycleChain(parent);

        return toolbar && bounds.top < 240 * density;
    }

    // Short id ("tvTopTitle") from a fully-qualified resource id
    // ("deepal.com.cn.app:id/tvTopTitle"); null when absent.
    private static String shortViewId(String viewIdResourceName) {
        if (viewIdResourceName == null) return null;
        int sep = viewIdResourceName.lastIndexOf('/');
        return sep >= 0 ? viewIdResourceName.substring(sep + 1) : viewIdResourceName;
    }

    private static boolean isToolbarLike(AccessibilityNodeInfo node) {
        String viewId = node.getViewIdResourceName();
        if (viewId != null) {
            String id = viewId.toLowerCase();
            if (id.contains("toolbar") || id.contains("appbar")) return true;
        }
        CharSequence className = node.getClassName();
        if (className == null) return false;
        String cn = className.toString();
        return cn.endsWith("Toolbar") || cn.endsWith("AppBarLayout");
    }

    private static void recycleChain(AccessibilityNodeInfo node) {
        while (node != null) {
            AccessibilityNodeInfo next = node.getParent();
            node.recycle();
            node = next;
        }
    }

    // Height-based font fallback (sp). The app's real per-id font is resolved
    // directly in InlineOverlayManager from the same profile map (ids with an
    // unambiguous declared sp win; everything else uses this estimate, which
    // also — and decisively — drives the shape class and est).
    private float estimateTextSize(Rect bounds, float density) {
        // A typical text line is ~1.5x the font size (leading included); 10-24sp
        float size = bounds.height() / density * (2f / 3f);
        return Math.max(10, Math.min(size, 24));
    }

    // Estimated on-screen width of the source CJK string at the given size.
    // CJK glyphs are ~1em wide, latin/digit glyphs ~0.55em. Row-container nodes
    // report container bounds, so the pill size caps to this text extent instead
    // of the whole container (a 4-char section title inside a 704px-wide row).
    private static int estimateSourceWidth(String text, float textSizeSp, float density) {
        if (text == null || text.isEmpty()) return 0;
        float em = Math.max(10, Math.min(textSizeSp, 24)) * density;
        float w = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            boolean wide =
                (c >= 0x1100 && c <= 0x115F) ||      // Hangul Jamo
                (c >= 0x2E80 && c <= 0xA4CF) ||      // CJK radicals .. Yi
                (c >= 0xAC00 && c <= 0xD7A3) ||      // Hangul syllables
                (c >= 0xF900 && c <= 0xFAFF) ||      // CJK compat ideographs
                (c >= 0xFE30 && c <= 0xFE4F) ||      // CJK compat forms
                (c >= 0xFF00 && c <= 0xFF60) ||      // fullwidth forms
                (c >= 0xD800 && c <= 0xDFFF);        // surrogates (CJK ext B+)
            w += wide ? em : em * 0.55f;
        }
        return Math.max(1, (int) (w + 0.5f));
    }

    private void startBatchIfIdle() {
        startBatchIfIdle(scanEpoch);
    }

    private void startBatchIfIdle(final int epoch) {
        if (translating) return;
        final List<TextNodeInfo> batch;
        synchronized (translateQueue) {
            if (translateQueue.isEmpty()) return;
            batch = new ArrayList<>(translateQueue);
            translateQueue.clear();
            queuedTexts.clear();
        }
        translating = true;
        for (TextNodeInfo n : batch) inFlight.add(n.text);

        int targetLang = prefs.getInt("target_lang", 0);
        final String langCode = (targetLang == 0) ? "en" : "ru";

        translateExecutor.submit(() -> {
            final Map<String, String> cache = (targetLang == 0) ? cacheEn : cacheRu;
            try {
                for (TextNodeInfo node : batch) {
                    if (Thread.currentThread().isInterrupted()) break;
                    try {
                        String result = translateText(node.text, langCode);
                        if (result == null || result.isEmpty())
                            throw new IOException("empty translation");
                        if (result != null && node.text.contains("深蓝")) {
                            result = fixBrand(result, langCode);
                        }
                        node.translated = result;
                        cachePut(cache, node.text, result);
                        translateCount++;
                        failCounts.remove(node.text);
                        retryAfter.remove(node.text);
                    } catch (Exception e) {
                        Log.e(TAG, "Translate error: " + e.getMessage());
                        // negative cache with escalating backoff (5 min
                        // doubling, cap 1 h): else the 3s watchdog re-queues
                        // the same failing text forever (T-58 review)
                        int n = failCounts.merge(node.text, 1, Integer::sum);
                        retryAfter.put(node.text, System.currentTimeMillis()
                            + Math.min(3600000L, 300000L * (1L << Math.min(4, n - 1))));
                    }
                }
                // LRU evicts the least-recently-used entries automatically —
                // no more full-cache reset that would drop fresh translations
            } finally {
                translating = false;
                for (TextNodeInfo n : batch) inFlight.remove(n.text);
                try {
                    savePersistentCache();
                } catch (Exception e) {
                    Log.w(TAG, "Cache save error: " + e.getMessage());
                }
                final List<TextNodeInfo> done = new ArrayList<>(batch);
                mainHandler.post(() -> {
                    if (!translationEnabled) return;
                    // Scroll/package change while the request was in flight:
                    // the fixed pre-request bounds are stale, don't place them
                    if (epoch != scanEpoch) return;
                    if (!isTargetPackage(activePackage)) return;
                    boolean ww = prefs.getBoolean("word_wrap", false);
                    // T-41: "dark_overlay" = translucent-mode flag → window alpha
                    float dk = prefs.getBoolean("dark_overlay", false)
                        ? InlineOverlayManager.ALPHA_USER_TRANSPARENT : 1.0f;
                    float density = getResources().getDisplayMetrics().density;
                    for (TextNodeInfo n : done) {
                        if (n.translated != null) {
                            // T-36a iter 3: same resolveCentered as the scan
                            // path (DESIGN «КОНТРАКТ Т-36a итерации №3»).
                            boolean centered = resolveCentered(n.bounds,
                                n.viewId, n.text, n.translated,
                                n.estimatedTextSize, density);
                            inlineManager.showTranslation(
                                n.bounds.left, n.bounds.top,
                                n.bounds.width(), n.bounds.height(),
                                n.translated, n.estimatedTextSize, n.darkZone, centered,
                                estimateSourceWidth(n.text, n.estimatedTextSize, density),
                                ww, dk, n.viewId, n.clickable);
                        }
                    }
                    startBatchIfIdle();
                });
                updateNotification(translateCount + " translated (cache: " + cacheSize(cache) + ")");
            }
        });
    }

    private String translateText(String text, String langCode) throws IOException {
        String out;
        try {
            out = translateGoogle(text, langCode);
        } catch (Exception e1) {
            try {
                out = translateAlternative(text, langCode);
            } catch (Exception e2) {
                throw new IOException("All APIs failed: " + e1.getMessage());
            }
        }
        // The general-purpose APIs render the brand 深蓝 literally
        // («тёмно-синий/глубокий синий/Dark/Deep Blue») in free user content,
        // where the dictionary cannot help. The dict already maps 深蓝 ->
        // Deepal, so inside this app every occurrence is the brand
        if (text.contains("深蓝") && out != null) out = fixBrand(out, langCode);
        return out;
    }

    // Matches every inflection of the literal brand renderings the generic
    // APIs produce for 深蓝 (темно-синый/темносиний/тёмно-синие/глубокий синий/
    // dark blue/deep blue). Only applied when the source text contains 深蓝,
    // where inside this app the color word is never the actual color.
    private static final java.util.regex.Pattern BRAND_RU = java.util.regex.Pattern.compile(
        "(?i)(?:т[её]мно\\s*[- ]?син[а-яё]{1,3}|глуб[оё]к[а-яё]{1,5}\\s+син[а-яё]{1,3}|dark[\\s\\-]+blue|deep[\\s\\-]+blue)");
    private static final java.util.regex.Pattern BRAND_EN = java.util.regex.Pattern.compile(
        "(?i)(?:dark[\\s\\-]+blue|deep[\\s\\-]+blue)");

    private static String fixBrand(String s, String langCode) {
        java.util.regex.Pattern p = (langCode == null || langCode.startsWith("ru"))
            ? BRAND_RU : BRAND_EN;
        java.util.regex.Matcher m = p.matcher(s);
        if (!m.find()) return s;
        return m.replaceAll("Deepal");
    }

    private String translateGoogle(String text, String langCode) throws IOException {
        String encoded = java.net.URLEncoder.encode(text, "UTF-8");
        String urlStr = "https://translate.googleapis.com/translate_a/single?" +
            "client=gtx&sl=zh-CN&tl=" + langCode + "&dt=t&q=" + encoded;

        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        try {
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0");

            int code = conn.getResponseCode();
            if (code != 200) throw new IOException("HTTP " + code);

            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) sb.append(line);
            }

            try {
                org.json.JSONArray arr = new org.json.JSONArray(sb.toString());
                org.json.JSONArray first = arr.getJSONArray(0);
                StringBuilder result = new StringBuilder();
                for (int i = 0; i < first.length(); i++) {
                    org.json.JSONArray pair = first.getJSONArray(i);
                    String translated = pair.optString(0, "");
                    if (!translated.isEmpty()) result.append(translated);
                }
                if (result.length() > 0) return result.toString();
            } catch (Exception e) {
                // fall through
            }
            throw new IOException("Parse error");
        } finally {
            conn.disconnect();
        }
    }

    private String translateAlternative(String text, String langCode) throws IOException {
        String encoded = java.net.URLEncoder.encode(text, "UTF-8");
        String urlStr = "https://api.mymemory.translated.net/get?q=" + encoded +
            "&langpair=zh-CN|" + langCode;

        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        try {
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0");

            int code = conn.getResponseCode();
            if (code != 200) throw new IOException("HTTP " + code);

            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) sb.append(line);
            }

            try {
                org.json.JSONObject obj = new org.json.JSONObject(sb.toString());
                org.json.JSONObject data = obj.getJSONObject("responseData");
                String result = data.getString("translatedText");
                if (result != null && !result.isEmpty()) return result;
            } catch (Exception e) {
                // fall through
            }
            throw new IOException("Parse error");
        } finally {
            conn.disconnect();
        }
    }

    @Override
    public void onInterrupt() {}

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        super.onTaskRemoved(rootIntent);
        translationEnabled = false;
        prefs
            .edit().putBoolean("translation_enabled", false).apply();
        if (inlineManager != null) inlineManager.clearAll();
        if (toggleButton != null && toggleWm != null) {
            try {
                toggleWm.removeViewImmediate(toggleButton);
                toggleButton = null;
            } catch (Exception e) {
                Log.w(TAG, "onTaskRemoved: remove toggle: " + e.getMessage());
            }
        }
    }

    public static void quit() {
        TranslationService s = instance;
        if (s == null) return;
        s.translationEnabled = false;
        s.prefs
            .edit().putBoolean("translation_enabled", false).apply();
        if (s.inlineManager != null) s.inlineManager.clearAll();
        if (s.toggleButton != null && s.toggleWm != null) {
            try {
                s.toggleWm.removeViewImmediate(s.toggleButton);
                s.toggleButton = null;
            } catch (Exception e) {
                Log.w(TAG, "quit: remove toggle: " + e.getMessage());
            }
        }
        s.disableSelf();
    }

    // Called from MainActivity.onResume: opening the app is the explicit
    // "turn translation back on" action (spec v2.10.2: «включён явно —
    // открытие приложения или кнопка»). T-52 state contract: after an
    // unclean service death (OS kill / reboot) the next connect resets
    // ON -> OFF — EXCEPT when the app itself was opened while the service
    // was down: the connect races this launch, so on instance==null we
    // write the one-shot app_opened_service_down flag that keeps that
    // connect's ON. While the service stays alive, ON persists across
    // service restarts — that is intentional, not sticky.
    public static void reactivate(android.content.Context ctx) {
        TranslationService s = instance;
        if (s == null) {
            ctx.getSharedPreferences("deepal", android.content.Context.MODE_PRIVATE)
                .edit().putBoolean("app_opened_service_down", true).apply();
            return;
        }
        if (!s.translationEnabled) {
            s.translationEnabled = true;
            s.prefs
                .edit().putBoolean("translation_enabled", true).apply();
        }
        s.updateNotification("Ready — open Deepal");
        if (s.toggleButton == null) {
            s.setupToggleButton();
        }
        s.updateToggleButtonAppearance();
    }

    public static void disableTranslation() {
        TranslationService s = instance;
        if (s == null) return;
        s.translationEnabled = false;
        s.prefs
            .edit().putBoolean("translation_enabled", false).apply();
        if (s.inlineManager != null) s.inlineManager.clearAll();
        if (s.toggleButton != null && s.toggleWm != null) {
            try {
                s.toggleWm.removeViewImmediate(s.toggleButton);
                s.toggleButton = null;
            } catch (Exception e) {
                Log.w(TAG, "disableTranslation: remove toggle: " + e.getMessage());
            }
        }
        // NOT calling disableSelf() — accessibility stays on
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        instance = null;
        // Clean stop: the persisted translation state may survive the
        // next connect (e.g. the user re-enabled the service in a11y
        // settings). An unclean death (kill/reboot) never reaches here,
        // so session_alive stays true and the next process's first
        // connect resets ON -> OFF (T-52).
        prefs
            .edit().putBoolean("session_alive", false)
            .remove("app_opened_service_down").apply();
        mainHandler.removeCallbacks(retryRunnable);
        mainHandler.removeCallbacks(trailingScan);
        mainHandler.removeCallbacks(watchdogScan);
        mainHandler.removeCallbacks(foreignClearRunnable);
        trailingScanScheduled = false;
        scanEpoch++;
        if (translateExecutor != null) {
            try {
                translateExecutor.submit(this::savePersistentCache);
                translateExecutor.shutdown();
            } catch (Exception e) {
                Log.w(TAG, "Cache save on destroy: " + e.getMessage());
            }
        }
        mainHandler.post(() -> {
            if (inlineManager != null) inlineManager.clearAll();
            if (toggleButton != null && toggleWm != null) {
                try { toggleWm.removeViewImmediate(toggleButton); } catch (Exception e) {
                    Log.w(TAG, "Destroy: remove toggle: " + e.getMessage());
                }
            }
        });
    }

    private static class TextNodeInfo {
        String text;
        Rect bounds;
        float estimatedTextSize;
        String translated;
        // Computed at collection time while the AccessibilityNodeInfo is still
        // valid (the node reference is not kept — it is recycled afterwards)
        boolean darkZone;
        // Short resource id (e.g. "tvTopTitle") or null — same validity window
        // as darkZone, used for id-keyed anchoring in the layout code.
        String viewId;
        // a11y isClickable() — same validity window. T-47: the semantic
        // "this node IS a drawn button" signal that gate (F2) consults
        // (a small stadium chip is clickable; a same-sized title label
        // is not — size alone cannot tell them apart, DESIGN T-47).
        boolean clickable;

        TextNodeInfo(String text, Rect bounds, float estimatedTextSize,
                     boolean darkZone, String viewId, boolean clickable) {
            this.text = text;
            this.bounds = bounds;
            this.estimatedTextSize = estimatedTextSize;
            this.darkZone = darkZone;
            this.viewId = viewId;
            this.clickable = clickable;
        }
    }
}
