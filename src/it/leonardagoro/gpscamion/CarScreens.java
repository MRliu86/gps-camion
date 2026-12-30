package it.leonardagoro.gpscamion;

import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import androidx.annotation.NonNull;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleEventObserver;
import androidx.car.app.AppManager;
import androidx.car.app.CarContext;
import androidx.car.app.Screen;
import androidx.car.app.SurfaceCallback;
import androidx.car.app.SurfaceContainer;
import androidx.car.app.model.Action;
import androidx.car.app.model.ActionStrip;
import androidx.car.app.model.CarColor;
import androidx.car.app.model.Distance;
import androidx.car.app.model.ItemList;
import androidx.car.app.model.ListTemplate;
import androidx.car.app.model.MessageTemplate;
import androidx.car.app.model.Row;
import androidx.car.app.model.SectionedItemList;
import androidx.car.app.model.Template;
import androidx.car.app.navigation.NavigationManager;
import androidx.car.app.navigation.NavigationManagerCallback;
import androidx.car.app.navigation.model.Destination;
import androidx.car.app.navigation.model.Maneuver;
import androidx.car.app.navigation.model.NavigationTemplate;
import androidx.car.app.navigation.model.RoutingInfo;
import androidx.car.app.navigation.model.Step;
import androidx.car.app.navigation.model.TravelEstimate;
import androidx.car.app.navigation.model.Trip;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import org.json.JSONArray;
import org.json.JSONObject;

final class CarUi {
    private CarUi() {}

    static String km(double value) {
        if (value <= 0) return "—";
        return value < 10 ? String.format(Locale.ITALY, "%.1f km", value)
                : String.format(Locale.ITALY, "%.0f km", value);
    }

    static String duration(double minutes) {
        if (minutes <= 0) return "—";
        long total = Math.round(minutes);
        long h = total / 60;
        long m = total % 60;
        return h > 0 ? h + " h " + String.format(Locale.ITALY, "%02d", m)
                : m + " min";
    }

    static String time(long millis) {
        if (millis <= 0) return "—";
        return new SimpleDateFormat("HH:mm", Locale.ITALY).format(new Date(millis));
    }

    static String dateTime(long millis) {
        if (millis <= 0) return "—";
        return new SimpleDateFormat("EEE dd/MM HH:mm", Locale.ITALY).format(new Date(millis));
    }

    static Row row(String title, String text, Runnable click) {
        Row.Builder builder = new Row.Builder().setTitle(title);
        if (text != null && text.length() > 0) builder.addText(text);
        if (click != null) builder.setOnClickListener(click::run);
        return builder.build();
    }

    static Action action(String title, Runnable click) {
        return new Action.Builder().setTitle(title)
                .setOnClickListener(click::run).build();
    }

    static boolean isStale(JSONObject state) {
        long updatedAt = (long) CarState.num(state, "updatedAt", 0);
        return updatedAt <= 0 || System.currentTimeMillis() - updatedAt > 15 * 60 * 1000L;
    }

    static void openPhone(CarContext context, String destination) {
        try {
            if (destination != null && destination.trim().length() > 0) {
                CarState.prefs(context).edit()
                        .putString(CarState.KEY_PENDING_DESTINATION, destination.trim())
                        .apply();
            }
            Intent intent = new Intent(context, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            if (destination != null) intent.putExtra("car_destination", destination);
            context.startActivity(intent);
        } catch (Exception ignored) {}
    }
}

final class MainCarScreen extends Screen {
    MainCarScreen(@NonNull CarContext context) { super(context); }

    @NonNull
    @Override
    public Template onGetTemplate() {
        JSONObject state = CarState.read(getCarContext());
        String destination = CarState.str(state, "destination", "");
        String next = CarState.str(state, "next", "Calcola il percorso sul telefono");
        double remainKm = CarState.num(state, "remainKm", CarState.num(state, "km", 0));
        long eta = (long) CarState.num(state, "etaMs", 0);
        boolean stale = CarUi.isStale(state);
        double driveLeft = stale ? 0 : CarState.num(state, "driveLeftMin", 0);

        ItemList.Builder main = new ItemList.Builder();
        main.addItem(CarUi.row(
                destination.length() > 0 ? "🧭 Navigazione: " + destination : "🧭 Navigazione",
                (stale ? "Dati telefono non aggiornati · " : "") + next + (remainKm > 0 ? " · " + CarUi.km(remainKm) + " restanti" : "")
                        + (eta > 0 ? " · arrivo " + CarUi.time(eta) : ""),
                () -> getScreenManager().push(new NavigationCarScreen(getCarContext()))));
        main.addItem(CarUi.row("☕ Pause, riposi e soste",
                driveLeft > 0 ? "Guida prima della pausa: " + CarUi.duration(driveLeft)
                        : "Piano pause e luoghi sosta dal telefono",
                () -> getScreenManager().push(new PauseCarScreen(getCarContext()))));
        main.addItem(CarUi.row("📍 Destinazioni",
                "Casa, Lavoro, preferiti e recenti",
                () -> getScreenManager().push(new DestinationsCarScreen(getCarContext()))));
        main.addItem(CarUi.row("🔄 Aggiorna dal telefono",
                "Rilegge percorso, ETA e pause condivisi",
                this::invalidate));

        ItemList.Builder quick = new ItemList.Builder();
        JSONArray favorites = CarState.arr(state, "favorites");
        int shown = 0;
        for (int i = 0; i < favorites.length() && shown < 4; i++) {
            JSONObject fav = favorites.optJSONObject(i);
            if (fav == null) continue;
            String name = CarState.str(fav, "name", "Preferito");
            String addr = CarState.str(fav, "addr", "");
            if (addr.length() == 0) continue;
            quick.addItem(CarUi.row("⭐ " + name, addr,
                    () -> getScreenManager().push(new DestinationCarScreen(getCarContext(), name, addr))));
            shown++;
        }
        if (shown == 0) {
            quick.addItem(CarUi.row("Nessun preferito condiviso",
                    "Imposta Casa e Lavoro nelle Impostazioni del telefono", null));
        }

        return new ListTemplate.Builder()
                .setTitle("GPS Camion")
                .setHeaderAction(Action.APP_ICON)
                .addSectionedList(SectionedItemList.create(main.build(), "Viaggio"))
                .addSectionedList(SectionedItemList.create(quick.build(), "Rapidi"))
                .build();
    }
}

final class NavigationCarScreen extends Screen implements SurfaceCallback {
    private static NavigationCarScreen current;
    private SurfaceContainer surfaceContainer;
    private boolean navigationAnnounced = false;
    private String lastAnnouncedSignature = "";

    NavigationCarScreen(@NonNull CarContext context) {
        super(context);
        getLifecycle().addObserver((LifecycleEventObserver) (owner, event) -> {
            if (event == Lifecycle.Event.ON_CREATE || event == Lifecycle.Event.ON_START) {
                current = this;
                registerCallbacks();
            } else if (event == Lifecycle.Event.ON_DESTROY && current == this) {
                current = null;
                unregisterCallbacks();
            }
        });
    }

    private void registerCallbacks() {
        try {
            AppManager appManager = getCarContext().getCarService(AppManager.class);
            if (appManager != null) appManager.setSurfaceCallback(this);
        } catch (Exception ignored) {}
        try {
            NavigationManager manager = getCarContext().getCarService(NavigationManager.class);
            if (manager != null) {
                manager.setNavigationManagerCallback(new NavigationManagerCallback() {
                    @Override public void onStopNavigation() {
                        CarState.update(getCarContext(), "navigating", false);
                        navigationAnnounced = false;
                        lastAnnouncedSignature = "";
                        try { manager.navigationEnded(); } catch (Exception ignored) {}
                        invalidate();
                    }
                });
            }
        } catch (Exception ignored) {}
    }

    private void unregisterCallbacks() {
        try {
            AppManager appManager = getCarContext().getCarService(AppManager.class);
            if (appManager != null) appManager.setSurfaceCallback(null);
        } catch (Exception ignored) {}
        try {
            NavigationManager manager = getCarContext().getCarService(NavigationManager.class);
            if (manager != null) manager.clearNavigationManagerCallback();
        } catch (Exception ignored) {}
        surfaceContainer = null;
    }

    @NonNull
    @Override
    public Template onGetTemplate() {
        JSONObject state = CarState.read(getCarContext());
        String destination = CarState.str(state, "destination", "");
        if (destination.length() == 0) {
            return new MessageTemplate.Builder(
                    "Calcola prima il percorso su GPS Camion sul telefono, poi torna qui: vedrai prossima indicazione, km restanti, ETA e pause.")
                    .setTitle("🧭 Navigazione")
                    .setHeaderAction(Action.BACK)
                    .addAction(CarUi.action("Destinazioni",
                            () -> getScreenManager().push(new DestinationsCarScreen(getCarContext()))))
                    .addAction(CarUi.action("Aggiorna", this::invalidate))
                    .build();
        }

        if (CarUi.isStale(state)) {
            return new MessageTemplate.Builder(
                    "Dati del telefono non aggiornati da oltre 15 minuti. Apri GPS Camion sul telefono, calcola o riprendi il percorso, poi premi Aggiorna.")
                    .setTitle("🧭 Navigazione")
                    .setHeaderAction(Action.BACK)
                    .addAction(CarUi.action("Aggiorna", this::invalidate))
                    .addAction(CarUi.action("Destinazioni",
                            () -> getScreenManager().push(new DestinationsCarScreen(getCarContext()))))
                    .build();
        }

        String next = CarState.str(state, "next", "Continua sul percorso");
        double remainKm = Math.max(0.1, CarState.num(state, "remainKm", CarState.num(state, "km", 0.1)));
        double nextMeters = CarState.num(state, "nextDistM", 0);
        double remainMin = CarState.num(state, "remainMin", CarState.num(state, "min", 0));
        long eta = (long) CarState.num(state, "etaMs",
                System.currentTimeMillis() + (long) (remainMin * 60000));
        if (eta <= 0) eta = System.currentTimeMillis() + (long) (remainMin * 60000);

        Step step = new Step.Builder(next)
                .setManeuver(new Maneuver.Builder(maneuverType(next)).build())
                .setRoad(destination)
                .build();
        Distance stepDistance = nextMeters > 0
                ? Distance.create(nextMeters, Distance.UNIT_METERS)
                : Distance.create(remainKm, Distance.UNIT_KILOMETERS_P1);
        RoutingInfo routing = new RoutingInfo.Builder()
                .setCurrentStep(step, stepDistance)
                .build();
        TravelEstimate estimate = new TravelEstimate.Builder(
                Distance.create(remainKm, Distance.UNIT_KILOMETERS_P1),
                androidx.car.app.model.DateTimeWithZone.create(eta, TimeZone.getDefault()))
                .setRemainingTimeSeconds(Math.max(0, Math.round(remainMin * 60)))
                .build();

        scheduleAnnounceTrip(state, destination, step, estimate);

        ActionStrip actions = new ActionStrip.Builder()
                .addAction(CarUi.action("☕ Pause",
                        () -> getScreenManager().push(new PauseCarScreen(getCarContext()))))
                .addAction(CarUi.action("📍 Destinazioni",
                        () -> getScreenManager().push(new DestinationsCarScreen(getCarContext()))))
                .addAction(CarUi.action("🔄 Aggiorna", () -> { invalidate(); drawSurface(); }))
                .build();

        return new NavigationTemplate.Builder()
                .setNavigationInfo(routing)
                .setDestinationTravelEstimate(estimate)
                .setActionStrip(actions)
                .setBackgroundColor(CarColor.createCustom(0xFF0A2540, 0xFF071827))
                .build();
    }

    private int maneuverType(String text) {
        String t = text == null ? "" : text.toLowerCase(Locale.ITALY);
        if (t.contains("destinazione") || t.contains("arrivo")) return Maneuver.TYPE_DESTINATION;
        if (t.contains("rotonda")) return Maneuver.TYPE_ROUNDABOUT_ENTER_AND_EXIT_CCW;
        if (t.contains("sinistra")) return Maneuver.TYPE_TURN_NORMAL_LEFT;
        if (t.contains("destra")) return Maneuver.TYPE_TURN_NORMAL_RIGHT;
        if (t.contains("parti")) return Maneuver.TYPE_DEPART;
        return Maneuver.TYPE_STRAIGHT;
    }

    private void scheduleAnnounceTrip(JSONObject state, String destination,
            Step step, TravelEstimate estimate) {
        boolean navigating = state.optBoolean("navigating", false);
        String signature = navigating + "|" + destination + "|"
                + CarState.str(state, "next", "") + "|"
                + Math.round(CarState.num(state, "remainKm", 0) * 10) + "|"
                + Math.round(CarState.num(state, "nextDistM", 0) / 50.0);
        if (signature.equals(lastAnnouncedSignature)) return;
        lastAnnouncedSignature = signature;
        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                NavigationManager manager = getCarContext().getCarService(NavigationManager.class);
                if (manager == null) return;
                if (!navigating) {
                    if (navigationAnnounced) {
                        manager.navigationEnded();
                        navigationAnnounced = false;
                    }
                    return;
                }
                Trip trip = new Trip.Builder()
                        .addDestination(new Destination.Builder()
                                .setName(destination)
                                .setAddress(destination)
                                .build(), estimate)
                        .addStep(step, estimate)
                        .setCurrentRoad(CarState.str(state, "next", "Percorso GPS Camion"))
                        .build();
                manager.updateTrip(trip);
                if (!navigationAnnounced) {
                    manager.navigationStarted();
                    navigationAnnounced = true;
                }
            } catch (Exception ignored) {}
        });
    }

    @Override public void onSurfaceAvailable(@NonNull SurfaceContainer container) {
        surfaceContainer = container;
        drawSurface();
    }

    @Override public void onVisibleAreaChanged(@NonNull Rect visibleArea) { drawSurface(); }
    @Override public void onStableAreaChanged(@NonNull Rect stableArea) { drawSurface(); }

    @Override public void onSurfaceDestroyed(@NonNull SurfaceContainer container) {
        if (surfaceContainer == container) surfaceContainer = null;
    }

    private void drawSurface() {
        SurfaceContainer container = surfaceContainer;
        if (container == null || container.getSurface() == null || !container.getSurface().isValid()) return;
        Canvas canvas = null;
        try {
            canvas = container.getSurface().lockCanvas(null);
            if (canvas == null) return;
            int width = Math.max(1, container.getWidth());
            int height = Math.max(1, container.getHeight());
            canvas.drawColor(Color.rgb(7, 24, 39));

            JSONObject state = CarState.read(getCarContext());
            JSONArray coords = CarState.arr(state, "routeCoords");
            Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
            grid.setColor(Color.argb(55, 120, 180, 230));
            grid.setStrokeWidth(2f);
            for (int x = 0; x < width; x += Math.max(70, width / 8)) canvas.drawLine(x, 0, x, height, grid);
            for (int y = 0; y < height; y += Math.max(70, height / 6)) canvas.drawLine(0, y, width, y, grid);

            if (coords.length() >= 2) {
                double minLat = 90, maxLat = -90, minLon = 180, maxLon = -180;
                for (int i = 0; i < coords.length(); i++) {
                    JSONArray p = coords.optJSONArray(i);
                    if (p == null || p.length() < 2) continue;
                    double lon = p.optDouble(0), lat = p.optDouble(1);
                    minLat = Math.min(minLat, lat); maxLat = Math.max(maxLat, lat);
                    minLon = Math.min(minLon, lon); maxLon = Math.max(maxLon, lon);
                }
                double latSpan = Math.max(0.001, maxLat - minLat);
                double lonSpan = Math.max(0.001, maxLon - minLon);
                float padX = width * 0.12f, padY = height * 0.16f;
                Path path = new Path();
                float firstX = 0, firstY = 0, lastX = 0, lastY = 0;
                boolean started = false;
                for (int i = 0; i < coords.length(); i++) {
                    JSONArray p = coords.optJSONArray(i);
                    if (p == null || p.length() < 2) continue;
                    float x = padX + (float) ((p.optDouble(0) - minLon) / lonSpan) * (width - padX * 2);
                    float y = height - padY - (float) ((p.optDouble(1) - minLat) / latSpan) * (height - padY * 2);
                    if (!started) { path.moveTo(x, y); firstX = x; firstY = y; started = true; }
                    else path.lineTo(x, y);
                    lastX = x; lastY = y;
                }
                Paint routePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                routePaint.setStyle(Paint.Style.STROKE);
                routePaint.setStrokeCap(Paint.Cap.ROUND);
                routePaint.setStrokeJoin(Paint.Join.ROUND);
                routePaint.setStrokeWidth(Math.max(10f, width * 0.012f));
                routePaint.setColor(Color.rgb(21, 101, 255));
                canvas.drawPath(path, routePaint);

                Paint marker = new Paint(Paint.ANTI_ALIAS_FLAG);
                marker.setColor(Color.rgb(18, 128, 92));
                canvas.drawCircle(firstX, firstY, Math.max(12f, width * 0.016f), marker);
                marker.setColor(Color.rgb(230, 57, 70));
                canvas.drawCircle(lastX, lastY, Math.max(14f, width * 0.018f), marker);
                marker.setColor(Color.WHITE);
                canvas.drawCircle(lastX, lastY, Math.max(5f, width * 0.007f), marker);
            }

            Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
            text.setColor(Color.WHITE);
            text.setTextSize(Math.max(24f, width * 0.032f));
            text.setFakeBoldText(true);
            String destination = CarState.str(state, "destination", "GPS Camion");
            canvas.drawText("GPS Camion", width * 0.05f, height * 0.12f, text);
            text.setFakeBoldText(false);
            text.setTextSize(Math.max(20f, width * 0.026f));
            canvas.drawText(destination, width * 0.05f, height * 0.19f, text);
        } catch (Exception ignored) {
        } finally {
            try {
                if (canvas != null) container.getSurface().unlockCanvasAndPost(canvas);
            } catch (Exception ignored) {}
        }
    }
}

final class PauseCarScreen extends Screen {
    PauseCarScreen(@NonNull CarContext context) { super(context); }

    @NonNull
    @Override
    public Template onGetTemplate() {
        JSONObject state = CarState.read(getCarContext());
        ItemList.Builder list = new ItemList.Builder();
        double driveLeft = CarUi.isStale(state) ? 0 : CarState.num(state, "driveLeftMin", 0);
        list.addItem(CarUi.row("⏱️ Guida prima della pausa",
                driveLeft > 0 ? CarUi.duration(driveLeft) + " residue prima della pausa 45"
                        : "Calcola piano e tachigrafo sul telefono",
                null));
        JSONArray stops = CarState.arr(state, "stops");
        if (stops.length() == 0) {
            list.addItem(CarUi.row("Nessuna sosta pianificata condivisa",
                    "In Viaggio premi “Calcola orari, pause e riposi”", null));
        } else {
            for (int i = 0; i < Math.min(4, stops.length()); i++) {
                JSONObject stop = stops.optJSONObject(i);
                if (stop == null) continue;
                String title = CarState.str(stop, "title", "Sosta");
                String detail = CarState.str(stop, "detail", "");
                String place = CarState.str(stop, "place", "");
                String address = CarState.str(stop, "address", place);
                list.addItem(CarUi.row(title,
                        detail + (place.length() > 0 ? " · " + place : ""),
                        address.length() > 0
                                ? () -> getScreenManager().push(
                                        new DestinationCarScreen(getCarContext(), title, address))
                                : null));
            }
        }
        list.addItem(CarUi.row("🔄 Aggiorna", "Rilegge pause e soste dal telefono", this::invalidate));
        return new ListTemplate.Builder()
                .setTitle("☕ Pause e soste")
                .setHeaderAction(Action.BACK)
                .setSingleList(list.build())
                .build();
    }
}

final class DestinationsCarScreen extends Screen {
    DestinationsCarScreen(@NonNull CarContext context) { super(context); }

    @NonNull
    @Override
    public Template onGetTemplate() {
        JSONObject state = CarState.read(getCarContext());
        ItemList.Builder favorites = new ItemList.Builder();
        JSONArray favs = CarState.arr(state, "favorites");
        int shown = 0;
        for (int i = 0; i < favs.length() && shown < 6; i++) {
            JSONObject fav = favs.optJSONObject(i);
            if (fav == null) continue;
            String name = CarState.str(fav, "name", "Preferito");
            String addr = CarState.str(fav, "addr", "");
            if (addr.length() == 0) continue;
            favorites.addItem(CarUi.row("⭐ " + name, addr,
                    () -> getScreenManager().push(new DestinationCarScreen(getCarContext(), name, addr))));
            shown++;
        }
        if (shown == 0) favorites.addItem(CarUi.row("Nessun preferito",
                "Imposta Casa e Lavoro sul telefono", null));

        ItemList.Builder recent = new ItemList.Builder();
        JSONArray recents = CarState.arr(state, "recent");
        int recentShown = 0;
        for (int i = 0; i < recents.length() && recentShown < 6; i++) {
            String addr = recents.optString(i, "");
            if (addr.length() == 0) continue;
            recent.addItem(CarUi.row("🕘 " + addr, "Destinazione recente",
                    () -> getScreenManager().push(new DestinationCarScreen(getCarContext(), addr, addr))));
            recentShown++;
        }
        if (recentShown == 0) recent.addItem(CarUi.row("Nessuna destinazione recente",
                "Calcola un percorso sul telefono", null));

        return new ListTemplate.Builder()
                .setTitle("📍 Destinazioni")
                .setHeaderAction(Action.BACK)
                .addSectionedList(SectionedItemList.create(favorites.build(), "Casa, Lavoro e preferiti"))
                .addSectionedList(SectionedItemList.create(recent.build(), "Recenti"))
                .build();
    }
}

final class DestinationCarScreen extends Screen {
    private final String name;
    private final String address;

    DestinationCarScreen(@NonNull CarContext context, String name, String address) {
        super(context);
        this.name = name == null ? "Destinazione" : name;
        this.address = address == null ? "" : address;
    }

    @NonNull
    @Override
    public Template onGetTemplate() {
        return new MessageTemplate.Builder(address)
                .setTitle("📍 " + name)
                .setHeaderAction(Action.BACK)
                .addAction(CarUi.action("Imposta sul telefono", () -> {
                    CarState.prefs(getCarContext()).edit()
                            .putString(CarState.KEY_PENDING_DESTINATION, address)
                            .apply();
                    CarUi.openPhone(getCarContext(), address);
                }))
                .addAction(CarUi.action("Navigazione", () ->
                        getScreenManager().push(new NavigationCarScreen(getCarContext()))))
                .build();
    }
}
