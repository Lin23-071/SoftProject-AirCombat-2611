package edu.hitsz.aircraftwar2026.cloud;

import android.content.Context;
import android.content.SharedPreferences;
import edu.hitsz.aircraftwar2026.network.CloudEndpoint;

public final class CloudSettings {
    public static final String DEFAULT_ORIGIN = "http://10.0.2.2:8080";
    private CloudSettings() { }
    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext().getSharedPreferences("cloud_settings", Context.MODE_PRIVATE);
    }
    public static CloudEndpoint endpoint(Context context) {
        try { return CloudEndpoint.parse(preferences(context).getString("origin", DEFAULT_ORIGIN)); }
        catch (IllegalArgumentException error) { return CloudEndpoint.parse(DEFAULT_ORIGIN); }
    }
    public static boolean automatic(Context context) {
        return preferences(context).getBoolean("automatic_new_scores", false);
    }
    public static void save(Context context, CloudEndpoint endpoint, boolean automatic) {
        preferences(context).edit().putString("origin", endpoint.origin)
                .putBoolean("automatic_new_scores", automatic).apply();
    }
}
