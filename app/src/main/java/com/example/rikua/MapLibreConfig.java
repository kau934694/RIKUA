    package com.example.rikua;

    import android.content.Context;

    import org.maplibre.android.MapLibre;

    final class MapLibreConfig {

        static final String STYLE_URL = "https://tiles.openfreemap.org/styles/liberty";

        private MapLibreConfig() {
        }

        static void initialize(Context context) {
            if (!MapLibre.hasInstance()) {
                MapLibre.getInstance(context.getApplicationContext());
            }
        }
    }
