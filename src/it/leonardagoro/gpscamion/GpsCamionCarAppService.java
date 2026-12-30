package it.leonardagoro.gpscamion;

import android.content.Intent;
import android.net.Uri;
import androidx.annotation.NonNull;
import androidx.car.app.CarAppService;
import androidx.car.app.Screen;
import androidx.car.app.Session;
import androidx.car.app.validation.HostValidator;

public class GpsCamionCarAppService extends CarAppService {
    @NonNull
    @Override
    public HostValidator createHostValidator() {
        return new HostValidator.Builder(this)
                .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample)
                .build();
    }

    @NonNull
    @Override
    public Session onCreateSession() {
        return new Session() {
            @NonNull
            @Override
            public Screen onCreateScreen(@NonNull Intent intent) {
                saveNavigateIntent(intent);
                return new MainCarScreen(getCarContext());
            }

            @Override
            public void onNewIntent(@NonNull Intent intent) {
                saveNavigateIntent(intent);
            }
        };
    }

    private void saveNavigateIntent(Intent intent) {
        try {
            Uri data = intent == null ? null : intent.getData();
            if (data == null) return;
            String destination = null;
            if ("geo".equalsIgnoreCase(data.getScheme())) {
                destination = data.getQueryParameter("q");
                if (destination == null || destination.length() == 0) {
                    destination = data.getSchemeSpecificPart();
                }
            }
            if (destination != null && destination.trim().length() > 0) {
                CarState.prefs(this).edit()
                        .putString(CarState.KEY_PENDING_DESTINATION, destination.trim())
                        .apply();
            }
        } catch (Exception ignored) {}
    }
}
