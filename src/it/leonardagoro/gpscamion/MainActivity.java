package it.leonardagoro.gpscamion;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.net.Uri;
import android.media.AudioAttributes;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.Manifest;
import android.content.pm.PackageManager;
import android.content.SharedPreferences;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Handler;
import android.os.Looper;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceResponse;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private WebView web;
    private ValueCallback<Uri[]> fileCallback;
    private static final int FILE_REQ = 42;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private boolean ttsFailed = false;
    private String pendingTtsText = null;
    private float pendingTtsRate = 0.97f;
    private float pendingTtsPitch = 1.08f;
    private String selectedVoiceName = "";
    private boolean pageFinished = false;
    private static final int LOCATION_REQ = 7;
    private LocationManager locationManager;
    private LocationListener locationListener;
    private String pendingLocationMode = "";
    private boolean pendingLocationContinuous = false;
    private boolean locationUpdatesActive = false;
    private boolean locationFixReceived = false;
    private boolean awaitingLocationSettings = false;
    private final Handler locationHandler = new Handler(Looper.getMainLooper());
    private Runnable locationTimeoutRunnable;

    public class Bridge {
        @JavascriptInterface
        public String locationStatus() {
            try {
                JSONObject o = new JSONObject();
                o.put("granted", hasLocationPermission());
                o.put("fine", checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                        == PackageManager.PERMISSION_GRANTED);
                o.put("gpsEnabled", isLocationEnabled());
                o.put("permanentDenied", isPermanentLocationDenied());
                return o.toString();
            } catch (Exception e) {
                return "{\"granted\":false,\"gpsEnabled\":false}";
            }
        }

        @JavascriptInterface
        public void requestLocation(String mode, boolean continuous) {
            runOnUiThread(() -> startNativeLocation(mode, continuous));
        }

        @JavascriptInterface
        public void stopLocation() {
            runOnUiThread(() -> stopNativeLocation(true));
        }

        @JavascriptInterface
        public void openAppSettings() {
            runOnUiThread(() -> {
                awaitingLocationSettings = true;
                try {
                    Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + getPackageName()));
                    startActivity(intent);
                } catch (Exception e) {
                    try { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
                    catch (Exception ignored) { }
                }
            });
        }

        @JavascriptInterface
        public void openLocationSettings() {
            runOnUiThread(() -> {
                awaitingLocationSettings = true;
                try {
                    startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
                } catch (Exception e) {
                    try { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
                    catch (Exception ignored) { }
                }
            });
        }

        @JavascriptInterface
        public void googlePlacesSearch(String apiKey, String bodyJson, String fieldMask, String callbackId) {
            new Thread(() -> {
                String payload;
                HttpURLConnection conn = null;
                try {
                    URL url = new URL("https://places.googleapis.com/v1/places:searchText");
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("POST");
                    conn.setConnectTimeout(15000);
                    conn.setReadTimeout(20000);
                    conn.setDoOutput(true);
                    conn.setRequestProperty("Content-Type", "application/json");
                    conn.setRequestProperty("X-Goog-Api-Key", apiKey == null ? "" : apiKey);
                    conn.setRequestProperty("X-Goog-FieldMask", fieldMask == null ? "" : fieldMask);
                    byte[] body = (bodyJson == null ? "{}" : bodyJson).getBytes(StandardCharsets.UTF_8);
                    try (OutputStream out = conn.getOutputStream()) { out.write(body); }
                    int code = conn.getResponseCode();
                    InputStream in = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
                    StringBuilder sb = new StringBuilder();
                    if (in != null) {
                        try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                            String line;
                            while ((line = br.readLine()) != null) sb.append(line);
                        }
                    }
                    payload = sb.length() > 0 ? sb.toString()
                            : "{\"error\":{\"message\":\"Google Places HTTP " + code + "\"}}";
                } catch (Exception e) {
                    payload = "{\"error\":{\"message\":\"Google Places non raggiungibile: controlla rete e chiave.\"}}";
                } finally {
                    if (conn != null) conn.disconnect();
                }
                String js = "window.__googlePlacesCb&&window.__googlePlacesCb("
                        + JSONObject.quote(callbackId == null ? "" : callbackId) + ","
                        + JSONObject.quote(payload) + ")";
                runOnUiThread(() -> web.evaluateJavascript(js, null));
            }).start();
        }

        @JavascriptInterface
        public String speakNative(String text, double rate, double pitch) {
            return speakNativeInternal(text, (float) rate, (float) pitch);
        }

        @JavascriptInterface
        public void stopSpeaking() {
            stopSpeakingInternal();
        }

        @JavascriptInterface
        public String voiceStatus() {
            if (ttsReady) return "ready:" + selectedVoiceName;
            if (ttsFailed) return "unavailable";
            return "init";
        }

        @JavascriptInterface
        public void openTtsSettings() {
            runOnUiThread(() -> {
                String[] actions = {
                    "com.android.settings.TTS_SETTINGS",
                    Settings.ACTION_VOICE_INPUT_SETTINGS,
                    Settings.ACTION_SETTINGS
                };
                for (String action : actions) {
                    try {
                        Intent intent = new Intent(action);
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(intent);
                        return;
                    } catch (Exception ignored) {
                    }
                }
            });
        }

        @JavascriptInterface
        public void saveCarState(String json) {
            CarState.write(MainActivity.this, json);
        }

        @JavascriptInterface
        public void setNavigationActive(boolean active) {
            runOnUiThread(() -> {
                try {
                    Intent intent = new Intent(MainActivity.this,
                            NavigationForegroundService.class);
                    if (active) {
                        if (!hasLocationPermission()) return;
                        if (Build.VERSION.SDK_INT >= 33
                                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                                        != PackageManager.PERMISSION_GRANTED) {
                            requestPermissions(new String[]{
                                    Manifest.permission.POST_NOTIFICATIONS}, 8);
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            startForegroundService(intent);
                        } else {
                            startService(intent);
                        }
                    } else {
                        stopService(intent);
                    }
                } catch (Exception ignored) {
                }
            });
        }

        @JavascriptInterface
        public void clearLocalData() {
            CarState.clear(MainActivity.this);
            runOnUiThread(() -> {
                try {
                    if (web != null) {
                        web.clearCache(true);
                        web.clearHistory();
                        web.clearFormData();
                    }
                    android.webkit.WebStorage.getInstance().deleteAllData();
                    android.webkit.CookieManager.getInstance().removeAllCookies(null);
                } catch (Exception ignored) {
                }
            });
        }

        @JavascriptInterface
        public String saveTextFile(String fileName, String content) {
            try {
                String safeName = fileName == null ? "gps-camion-dati.json"
                        : fileName.replaceAll("[^A-Za-z0-9._-]", "_");
                byte[] bytes = (content == null ? "" : content)
                        .getBytes(StandardCharsets.UTF_8);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues values = new ContentValues();
                    values.put(MediaStore.Downloads.DISPLAY_NAME, safeName);
                    values.put(MediaStore.Downloads.MIME_TYPE, "application/json");
                    values.put(MediaStore.Downloads.RELATIVE_PATH,
                            Environment.DIRECTORY_DOWNLOADS);
                    Uri uri = getContentResolver().insert(
                            MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                    if (uri == null) return "error";
                    try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                        if (out == null) return "error";
                        out.write(bytes);
                    }
                    return uri.toString();
                }
                java.io.File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (dir == null) return "error";
                if (!dir.exists()) dir.mkdirs();
                java.io.File file = new java.io.File(dir, safeName);
                try (java.io.FileOutputStream out = new java.io.FileOutputStream(file)) {
                    out.write(bytes);
                }
                return file.getAbsolutePath();
            } catch (Exception e) {
                return "error";
            }
        }

        @JavascriptInterface
        public void printPage() {
            runOnUiThread(() -> {
                PrintManager pm = (PrintManager) getSystemService(PRINT_SERVICE);
                PrintDocumentAdapter adapter = web.createPrintDocumentAdapter("Foglio viaggio");
                pm.print("Foglio viaggio", adapter, new PrintAttributes.Builder().build());
            });
        }
    }


    private boolean hasLocationPermission() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasFineLocationPermission() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private LocationManager getLocationManager() {
        if (locationManager == null) {
            locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        }
        return locationManager;
    }

    private boolean isProviderEnabled(String provider) {
        try {
            LocationManager lm = getLocationManager();
            return lm != null && lm.isProviderEnabled(provider);
        } catch (Exception e) {
            return false;
        }
    }

    private boolean isLocationEnabled() {
        try {
            LocationManager lm = getLocationManager();
            if (lm == null) return false;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                return lm.isLocationEnabled();
            }
            return isProviderEnabled(LocationManager.GPS_PROVIDER)
                    || isProviderEnabled(LocationManager.NETWORK_PROVIDER);
        } catch (Exception e) {
            return false;
        }
    }

    private SharedPreferences locationPrefs() {
        return getSharedPreferences("gps_camion_location", MODE_PRIVATE);
    }

    private boolean isPermanentLocationDenied() {
        if (hasLocationPermission()) return false;
        if (!locationPrefs().getBoolean("permission_requested", false)) return false;
        return !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)
                && !shouldShowRequestPermissionRationale(
                        Manifest.permission.ACCESS_COARSE_LOCATION);
    }

    private void sendLocationStatus(String status, String mode, boolean permanent) {
        try {
            JSONObject o = new JSONObject();
            o.put("status", status);
            o.put("mode", mode == null ? "" : mode);
            o.put("permanent", permanent);
            o.put("granted", hasLocationPermission());
            o.put("gpsEnabled", isLocationEnabled());
            String js = "window.__nativeLocationStatus&&window.__nativeLocationStatus("
                    + JSONObject.quote(o.toString()) + ")";
            runOnUiThread(() -> { if (web != null) web.evaluateJavascript(js, null); });
        } catch (Exception ignored) { }
    }

    private void sendLocationError(String code, String mode, boolean permanent) {
        try {
            JSONObject o = new JSONObject();
            o.put("code", code);
            o.put("mode", mode == null ? "" : mode);
            o.put("permanent", permanent);
            o.put("granted", hasLocationPermission());
            o.put("gpsEnabled", isLocationEnabled());
            String js = "window.__nativeLocationError&&window.__nativeLocationError("
                    + JSONObject.quote(o.toString()) + ")";
            runOnUiThread(() -> { if (web != null) web.evaluateJavascript(js, null); });
        } catch (Exception ignored) { }
    }

    private void sendNativeLocation(Location location, String mode, boolean lastKnown) {
        if (location == null) return;
        try {
            JSONObject o = new JSONObject();
            o.put("lat", location.getLatitude());
            o.put("lon", location.getLongitude());
            o.put("speed", location.hasSpeed() ? location.getSpeed() : JSONObject.NULL);
            o.put("accuracy", location.hasAccuracy() ? location.getAccuracy() : JSONObject.NULL);
            o.put("bearing", location.hasBearing() ? location.getBearing() : JSONObject.NULL);
            o.put("time", location.getTime());
            o.put("provider", location.getProvider() == null ? "" : location.getProvider());
            o.put("mode", mode == null ? "" : mode);
            o.put("lastKnown", lastKnown);
            String js = "window.__nativeLocation&&window.__nativeLocation("
                    + JSONObject.quote(o.toString()) + ")";
            runOnUiThread(() -> { if (web != null) web.evaluateJavascript(js, null); });
        } catch (Exception ignored) { }
    }

    private Location bestLastKnownLocation() {
        if (!hasLocationPermission()) return null;
        Location best = null;
        String[] providers = {
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
        };
        for (String provider : providers) {
            try {
                Location candidate = getLocationManager().getLastKnownLocation(provider);
                if (candidate == null) continue;
                if (best == null) {
                    best = candidate;
                    continue;
                }
                long ageDiff = candidate.getTime() - best.getTime();
                float candidateAccuracy = candidate.hasAccuracy()
                        ? candidate.getAccuracy() : Float.MAX_VALUE;
                float bestAccuracy = best.hasAccuracy() ? best.getAccuracy() : Float.MAX_VALUE;
                if (ageDiff > 30000 || (Math.abs(ageDiff) <= 30000
                        && candidateAccuracy < bestAccuracy)) {
                    best = candidate;
                }
            } catch (SecurityException | IllegalArgumentException ignored) {
            }
        }
        return best;
    }

    private void startNativeLocation(String mode, boolean continuous) {
        pendingLocationMode = mode == null || mode.length() == 0 ? "once" : mode;
        pendingLocationContinuous = continuous;
        locationFixReceived = false;
        if (!hasLocationPermission()) {
            locationPrefs().edit().putBoolean("permission_requested", true).apply();
            sendLocationStatus("permission_requested", pendingLocationMode, false);
            requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            }, LOCATION_REQ);
            return;
        }
        beginNativeLocationUpdates();
    }

    private void beginNativeLocationUpdates() {
        if (!hasLocationPermission()) {
            sendLocationError("permission_denied", pendingLocationMode,
                    isPermanentLocationDenied());
            return;
        }
        if (!isLocationEnabled()) {
            sendLocationError("gps_off", pendingLocationMode, false);
            return;
        }
        stopNativeLocation(false);
        LocationManager lm = getLocationManager();
        if (lm == null) {
            sendLocationError("unavailable", pendingLocationMode, false);
            return;
        }
        final String mode = pendingLocationMode;
        final boolean continuous = pendingLocationContinuous;
        locationListener = new LocationListener() {
            @Override
            public void onLocationChanged(Location location) {
                locationFixReceived = true;
                cancelLocationTimeout();
                sendNativeLocation(location, mode, false);
                if (!continuous) stopNativeLocation(true);
            }

            @Override
            public void onProviderDisabled(String provider) {
                if (!isLocationEnabled()) {
                    sendLocationError("gps_off", mode, false);
                }
            }

            @Override
            public void onProviderEnabled(String provider) {
                sendLocationStatus("searching", mode, false);
            }

            @Override
            public void onStatusChanged(String provider, int status, Bundle extras) { }
        };
        boolean registered = false;
        try {
            if (hasFineLocationPermission()
                    && isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,
                        continuous ? 1000L : 0L, continuous ? 2f : 0f,
                        locationListener, Looper.getMainLooper());
                registered = true;
            }
        } catch (SecurityException | IllegalArgumentException ignored) { }
        try {
            if (isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER,
                        continuous ? 1000L : 0L, continuous ? 2f : 0f,
                        locationListener, Looper.getMainLooper());
                registered = true;
            }
        } catch (SecurityException | IllegalArgumentException ignored) { }
        if (!registered) {
            sendLocationError(isLocationEnabled() ? "unavailable" : "gps_off", mode, false);
            return;
        }
        locationUpdatesActive = true;
        sendLocationStatus("searching", mode, false);
        Location last = bestLastKnownLocation();
        if (last != null && System.currentTimeMillis() - last.getTime() <= 120000L) {
            locationFixReceived = true;
            sendNativeLocation(last, mode, true);
            if (!continuous && System.currentTimeMillis() - last.getTime() <= 30000L) {
                stopNativeLocation(true);
                return;
            }
        }
        scheduleLocationTimeout(mode, continuous);
    }

    private void scheduleLocationTimeout(final String mode, final boolean continuous) {
        cancelLocationTimeout();
        locationTimeoutRunnable = () -> {
            if (!locationFixReceived) {
                sendLocationError("timeout", mode, false);
                if (!continuous) stopNativeLocation(true);
                // In navigazione continuiamo ad ascoltare: alla prima fix parte davvero.
            }
        };
        locationHandler.postDelayed(locationTimeoutRunnable, 20000L);
    }

    private void cancelLocationTimeout() {
        if (locationTimeoutRunnable != null) {
            locationHandler.removeCallbacks(locationTimeoutRunnable);
            locationTimeoutRunnable = null;
        }
    }

    private void stopNativeLocation(boolean clearPending) {
        cancelLocationTimeout();
        try {
            if (locationManager != null && locationListener != null) {
                locationManager.removeUpdates(locationListener);
            }
        } catch (Exception ignored) { }
        locationListener = null;
        locationUpdatesActive = false;
        if (clearPending) {
            pendingLocationMode = "";
            pendingLocationContinuous = false;
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != LOCATION_REQ) return;
        if (hasLocationPermission()) {
            if (pendingLocationMode != null && pendingLocationMode.length() > 0) {
                beginNativeLocationUpdates();
            }
        } else {
            sendLocationError("permission_denied", pendingLocationMode,
                    isPermanentLocationDenied());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (awaitingLocationSettings) {
            awaitingLocationSettings = false;
            if (pendingLocationMode != null && pendingLocationMode.length() > 0
                    && hasLocationPermission() && isLocationEnabled()) {
                beginNativeLocationUpdates();
            }
        }
    }

    private void initTts() {
        try {
            tts = new TextToSpeech(this, status -> {
                if (status != TextToSpeech.SUCCESS || tts == null) {
                    ttsReady = false;
                    ttsFailed = true;
                    notifyTtsProblem("Motore vocale Android non disponibile.");
                    return;
                }
                configureTts();
            });
        } catch (Exception e) {
            ttsReady = false;
            ttsFailed = true;
        }
    }

    private void configureTts() {
        try {
            int lang = tts.setLanguage(Locale.ITALY);
            if (lang == TextToSpeech.LANG_MISSING_DATA || lang == TextToSpeech.LANG_NOT_SUPPORTED) {
                // Prova italiano generico prima di dichiarare la voce non disponibile.
                lang = tts.setLanguage(Locale.ITALIAN);
            }
            if (lang == TextToSpeech.LANG_MISSING_DATA || lang == TextToSpeech.LANG_NOT_SUPPORTED) {
                ttsReady = false;
                ttsFailed = true;
                notifyTtsProblem("Voce italiana non installata sul telefono.");
                return;
            }
            Voice chosen = chooseItalianFemaleVoice();
            if (chosen != null) {
                int voiceResult = tts.setVoice(chosen);
                if (voiceResult == TextToSpeech.SUCCESS) selectedVoiceName = chosen.getName();
            }
            if (selectedVoiceName == null || selectedVoiceName.length() == 0) {
                Voice current = tts.getVoice();
                selectedVoiceName = current == null ? "voce italiana predefinita" : current.getName();
            }
            tts.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build());
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String utteranceId) { }
                @Override public void onDone(String utteranceId) { }
                @Override public void onError(String utteranceId) {
                    notifyTtsProblem("La voce del navigatore non è riuscita a parlare.");
                }
                @Override public void onError(String utteranceId, int errorCode) {
                    notifyTtsProblem("La voce del navigatore non è riuscita a parlare.");
                }
            });
            ttsReady = true;
            ttsFailed = false;
            if (pendingTtsText != null && pendingTtsText.trim().length() > 0) {
                String text = pendingTtsText;
                float rate = pendingTtsRate;
                float pitch = pendingTtsPitch;
                pendingTtsText = null;
                speakNow(text, rate, pitch);
            }
        } catch (Exception e) {
            ttsReady = false;
            ttsFailed = true;
            notifyTtsProblem("Motore vocale Android non disponibile.");
        }
    }

    private Voice chooseItalianFemaleVoice() {
        try {
            Set<Voice> voices = tts.getVoices();
            if (voices == null || voices.isEmpty()) return null;
            Voice best = null;
            int bestScore = Integer.MIN_VALUE;
            for (Voice voice : voices) {
                if (voice == null || voice.getLocale() == null) continue;
                Locale locale = voice.getLocale();
                if (!"it".equalsIgnoreCase(locale.getLanguage())) continue;
                StringBuilder hay = new StringBuilder();
                hay.append(voice.getName() == null ? "" : voice.getName()).append(' ');
                if (voice.getFeatures() != null) {
                    for (String feature : voice.getFeatures()) hay.append(feature).append(' ');
                }
                String text = hay.toString().toLowerCase(Locale.ROOT);
                int score = 100;
                if ("IT".equalsIgnoreCase(locale.getCountry())) score += 25;
                boolean female = text.contains("female") || text.contains("feminine")
                        || text.contains("woman") || text.contains("donna")
                        || text.contains("femminile") || text.contains("-f")
                        || text.contains("_f") || text.contains("f00");
                boolean male = text.contains("male") || text.contains("masculine")
                        || text.contains("man-") || text.contains("uomo")
                        || text.contains("maschile") || text.contains("-m")
                        || text.contains("_m") || text.contains("m00");
                if (female) score += 90;
                if (male && !female) score -= 90;
                if (!voice.isNetworkConnectionRequired()) score += 18;
                score += Math.max(0, voice.getQuality()) / 12;
                score -= Math.max(0, voice.getLatency()) / 80;
                if (score > bestScore) {
                    bestScore = score;
                    best = voice;
                }
            }
            return best;
        } catch (Exception e) {
            return null;
        }
    }

    private String speakNativeInternal(String text, float rate, float pitch) {
        final String clean = text == null ? "" : text.trim();
        if (clean.length() == 0) return "empty";
        final float safeRate = Math.max(0.65f, Math.min(1.35f, rate <= 0 ? 0.97f : rate));
        final float safePitch = Math.max(0.75f, Math.min(1.35f, pitch <= 0 ? 1.08f : pitch));
        if (ttsFailed || tts == null) return "unavailable";
        if (!ttsReady) {
            pendingTtsText = clean;
            pendingTtsRate = safeRate;
            pendingTtsPitch = safePitch;
            return "init";
        }
        runOnUiThread(() -> speakNow(clean, safeRate, safePitch));
        return "ok";
    }

    private void speakNow(String text, float rate, float pitch) {
        try {
            if (tts == null || !ttsReady) return;
            tts.setSpeechRate(rate);
            tts.setPitch(pitch);
            Bundle params = new Bundle();
            params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f);
            int result = tts.speak(text, TextToSpeech.QUEUE_FLUSH, params,
                    "gps-camion-" + System.currentTimeMillis());
            if (result == TextToSpeech.ERROR) {
                notifyTtsProblem("La voce del navigatore non è riuscita a parlare.");
            }
        } catch (Exception e) {
            notifyTtsProblem("La voce del navigatore non è riuscita a parlare.");
        }
    }

    private void stopSpeakingInternal() {
        pendingTtsText = null;
        runOnUiThread(() -> {
            try { if (tts != null) tts.stop(); } catch (Exception ignored) { }
        });
    }

    private void notifyTtsProblem(String message) {
        runOnUiThread(() -> {
            try {
                if (web != null) {
                    web.evaluateJavascript("window.__ttsProblem&&window.__ttsProblem("
                            + JSONObject.quote(message) + ")", null);
                }
            } catch (Exception ignored) { }
        });
    }


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        initTts();
        web = new WebView(this);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setGeolocationEnabled(true);
        s.setSupportMultipleWindows(true);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        web.addJavascriptInterface(new Bridge(), "AndroidBridge");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                return handleExternal(url);
            }

            @Override
            @SuppressWarnings("deprecation")
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleExternal(url);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                pageFinished = true;
                injectPendingCarDestination();
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onGeolocationPermissionsShowPrompt(String origin,
                    GeolocationPermissions.Callback callback) {
                boolean trusted = origin != null
                        && (origin.startsWith("file:///android_asset/")
                        || "file://".equals(origin));
                callback.invoke(origin, trusted, false);
            }

            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog,
                    boolean isUserGesture, android.os.Message resultMsg) {
                WebView popup = new WebView(MainActivity.this);
                popup.setWebViewClient(new WebViewClient() {
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView popupView,
                            WebResourceRequest request) {
                        handleExternal(request.getUrl().toString());
                        popupView.destroy();
                        return true;
                    }

                    @Override
                    @SuppressWarnings("deprecation")
                    public boolean shouldOverrideUrlLoading(WebView popupView, String url) {
                        handleExternal(url);
                        popupView.destroy();
                        return true;
                    }
                });
                WebView.WebViewTransport transport =
                        (WebView.WebViewTransport) resultMsg.obj;
                transport.setWebView(popup);
                resultMsg.sendToTarget();
                return true;
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                Intent intent = params.createIntent();
                try {
                    startActivityForResult(intent, FILE_REQ);
                } catch (Exception e) {
                    fileCallback = null;
                    Toast.makeText(MainActivity.this, "Nessuna app per scegliere foto", Toast.LENGTH_SHORT).show();
                    return false;
                }
                return true;
            }
        });
        if (savedInstanceState != null) web.restoreState(savedInstanceState);
        else web.loadUrl("file:///android_asset/index.html");
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String destination = intent == null ? null : intent.getStringExtra("car_destination");
        if (destination != null && destination.trim().length() > 0) {
            CarState.prefs(this).edit()
                    .putString(CarState.KEY_PENDING_DESTINATION, destination.trim())
                    .apply();
        }
        if (pageFinished) injectPendingCarDestination();
    }

    private void injectPendingCarDestination() {
        try {
            String destination = CarState.prefs(this)
                    .getString(CarState.KEY_PENDING_DESTINATION, "");
            if (destination == null || destination.trim().length() == 0 || web == null) return;
            CarState.prefs(this).edit().remove(CarState.KEY_PENDING_DESTINATION).apply();
            String js = "try{setAddr('to'," + JSONObject.quote(destination.trim())
                    + ");go('home');calcRoute();}catch(e){}";
            web.evaluateJavascript(js, null);
        } catch (Exception ignored) {}
    }

    private boolean handleExternal(String url) {
        try {
            if (url == null || url.length() == 0) return true;
            if (url.startsWith("file:///android_asset/") || "about:blank".equals(url)) {
                return false;
            }
            if (url.startsWith("intent://")) {
                Intent intent = Intent.parseUri(url, Intent.URI_INTENT_SCHEME);
                try {
                    startActivity(intent);
                } catch (Exception e) {
                    Toast.makeText(this,
                            "App navigatore non trovata: le coordinate sono state copiate come riserva.",
                            Toast.LENGTH_LONG).show();
                }
                return true;
            }
            Uri uri = Uri.parse(url);
            String scheme = uri.getScheme();
            if ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)
                    || "tel".equalsIgnoreCase(scheme) || "mailto".equalsIgnoreCase(scheme)
                    || "geo".equalsIgnoreCase(scheme)) {
                startActivity(new Intent(Intent.ACTION_VIEW, uri));
                return true;
            }
            Toast.makeText(this, "Collegamento non consentito.", Toast.LENGTH_SHORT).show();
            return true;
        } catch (Exception e) {
            Toast.makeText(this, "Impossibile aprire il collegamento esterno.",
                    Toast.LENGTH_SHORT).show();
            return true;
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_REQ && fileCallback != null) {
            Uri[] result = null;
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                result = new Uri[]{data.getData()};
            }
            fileCallback.onReceiveValue(result);
            fileCallback = null;
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        web.saveState(outState);
    }

    @Override
    protected void onDestroy() {
        stopNativeLocation(true);
        try {
            stopService(new Intent(this, NavigationForegroundService.class));
        } catch (Exception ignored) { }
        try {
            if (tts != null) {
                tts.stop();
                tts.shutdown();
            }
        } catch (Exception ignored) { }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (web == null) {
            super.onBackPressed();
            return;
        }
        web.evaluateJavascript(
                "window.__gpsBack ? window.__gpsBack() : false",
                value -> {
                    if (!"true".equals(value)) {
                        if (web.canGoBack()) web.goBack();
                        else MainActivity.super.onBackPressed();
                    }
                });
    }
}
