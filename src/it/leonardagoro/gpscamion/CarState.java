package it.leonardagoro.gpscamion;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;

final class CarState {
    static final String PREFS = "gps_car_state";
    static final String KEY_STATE = "state_json";
    static final String KEY_PENDING_DESTINATION = "pending_destination";

    private CarState() {}

    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static JSONObject read(Context context) {
        try {
            String raw = prefs(context).getString(KEY_STATE, "{}");
            return new JSONObject(raw == null || raw.length() == 0 ? "{}" : raw);
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    static void clear(Context context) {
        prefs(context).edit().clear().apply();
    }

    static void write(Context context, String json) {
        if (json == null) return;
        prefs(context).edit().putString(KEY_STATE, json).apply();
    }

    static void update(Context context, String key, Object value) {
        try {
            JSONObject state = read(context);
            state.put(key, value);
            state.put("updatedAt", System.currentTimeMillis());
            write(context, state.toString());
        } catch (Exception ignored) {}
    }

    static String str(JSONObject obj, String key, String fallback) {
        if (obj == null) return fallback;
        String value = obj.optString(key, fallback);
        return value == null || value.length() == 0 ? fallback : value;
    }

    static double num(JSONObject obj, String key, double fallback) {
        return obj == null ? fallback : obj.optDouble(key, fallback);
    }

    static JSONArray arr(JSONObject obj, String key) {
        JSONArray value = obj == null ? null : obj.optJSONArray(key);
        return value == null ? new JSONArray() : value;
    }
}
