package com.example.rikua;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.MapView;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import java.util.Locale;
import java.util.Map;

public class PilihLokasiMapsActivity extends AppCompatActivity
        implements OnMapReadyCallback {

    public static final String EXTRA_LATITUDE = "sarana_latitude";
    public static final String EXTRA_LONGITUDE = "sarana_longitude";
    public static final String EXTRA_INITIAL_LATITUDE = "initial_latitude";
    public static final String EXTRA_INITIAL_LONGITUDE = "initial_longitude";
    public static final String EXTRA_CAMERA_LATITUDE = "camera_latitude";
    public static final String EXTRA_CAMERA_LONGITUDE = "camera_longitude";

    private static final String STATE_SELECTED_LATITUDE = "selected_latitude";
    private static final String STATE_SELECTED_LONGITUDE = "selected_longitude";
    private static final long MAP_LOAD_TIMEOUT_MS = 15000L;
    private static final long LOCATION_TIMEOUT_MS = 20000L;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private MapView mapView;
    private GoogleMap googleMap;
    private Marker selectedMarker;
    private LatLng selectedLocation;
    private TextView tvMapStatus;
    private TextView tvCoordinates;
    private TextView tvLocationMessage;
    private MaterialButton btnConfirmLocation;
    private LocationManager locationManager;
    private LocationListener activeLocationListener;
    private boolean mapViewInitialized;
    private boolean mapReady;
    private boolean mapLoaded;

    private final Runnable mapLoadTimeout = () -> {
        mapView.setVisibility(View.GONE);
        tampilkanStatusPeta(R.string.maps_picker_load_failed);
    };
    private final Runnable locationTimeout = () -> {
        stopLocationUpdates();
        tvLocationMessage.setText(R.string.maps_picker_location_timeout);
    };

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestMultiplePermissions(),
                    this::onLocationPermissionResult);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setResult(RESULT_CANCELED);
        setContentView(R.layout.activity_pilih_lokasi_maps);

        mapView = findViewById(R.id.map_view);
        tvMapStatus = findViewById(R.id.tv_map_status);
        tvCoordinates = findViewById(R.id.tv_selected_coordinates);
        tvLocationMessage = findViewById(R.id.tv_location_message);
        btnConfirmLocation = findViewById(R.id.btn_confirm_location);
        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);

        MaterialToolbar toolbar = findViewById(R.id.toolbar_maps_picker);
        toolbar.setNavigationOnClickListener(v -> finish());
        findViewById(R.id.btn_use_my_location).setOnClickListener(v -> ambilLokasiPerangkat());
        btnConfirmLocation.setOnClickListener(v -> konfirmasiLokasi());

        pulihkanLokasiTerpilih(savedInstanceState);
        tampilkanKoordinatTerpilih();

        if (!BuildConfig.MAPS_API_KEY_CONFIGURED) {
            mapView.setVisibility(View.GONE);
            tampilkanStatusPeta(R.string.maps_picker_key_missing);
            perbaruiStatusKonfirmasi();
            return;
        }

        if (!adaKoneksiInternet()) {
            tampilkanStatusPeta(R.string.maps_picker_no_connection);
        } else {
            tampilkanStatusPeta(R.string.maps_picker_map_loading);
        }

        try {
            mapView.onCreate(savedInstanceState);
            mapViewInitialized = true;
            mapView.getMapAsync(this);
            mainHandler.postDelayed(mapLoadTimeout, MAP_LOAD_TIMEOUT_MS);
        } catch (RuntimeException e) {
            Log.e("PilihLokasiMaps", "MapView gagal diinisialisasi.", e);
            mapView.setVisibility(View.GONE);
            tampilkanStatusPeta(R.string.maps_picker_load_failed);
        }
    }

    private void pulihkanLokasiTerpilih(Bundle savedInstanceState) {
        double latitude = savedInstanceState == null
                ? getIntent().getDoubleExtra(EXTRA_INITIAL_LATITUDE, Double.NaN)
                : savedInstanceState.getDouble(
                        STATE_SELECTED_LATITUDE, Double.NaN);
        double longitude = savedInstanceState == null
                ? getIntent().getDoubleExtra(EXTRA_INITIAL_LONGITUDE, Double.NaN)
                : savedInstanceState.getDouble(
                        STATE_SELECTED_LONGITUDE, Double.NaN);
        if (GeoCoordinates.isValid(latitude, longitude)) {
            selectedLocation = new LatLng(latitude, longitude);
        }
    }

    private void onLocationPermissionResult(Map<String, Boolean> permissions) {
        if (hasLocationPermission()) {
            ambilLokasiPerangkat();
        } else {
            tvLocationMessage.setText(R.string.maps_picker_permission_denied);
        }
    }

    private void ambilLokasiPerangkat() {
        boolean fineGranted = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        boolean coarseGranted = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        if (!fineGranted && !coarseGranted) {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
            return;
        }

        String provider = fineGranted
                ? LocationManager.GPS_PROVIDER : LocationManager.NETWORK_PROVIDER;
        try {
            if (locationManager == null || !locationManager.isProviderEnabled(provider)) {
                tvLocationMessage.setText(R.string.maps_picker_location_services_disabled);
                tawarkanPengaturanLokasi();
                return;
            }

            stopLocationUpdates();
            tvLocationMessage.setText(R.string.maps_picker_location_not_found);
            activeLocationListener = new LocationListener() {
                @Override
                public void onLocationChanged(Location location) {
                    stopLocationUpdates();
                    if (GeoCoordinates.isValid(
                            location.getLatitude(), location.getLongitude())) {
                        pilihTitik(new LatLng(
                                location.getLatitude(), location.getLongitude()), true);
                        tvLocationMessage.setText(R.string.maps_picker_tap_hint);
                    } else {
                        tvLocationMessage.setText(R.string.maps_picker_location_not_found);
                    }
                }

                @Override
                public void onProviderEnabled(String providerName) {
                }

                @Override
                public void onProviderDisabled(String providerName) {
                    stopLocationUpdates();
                    tvLocationMessage.setText(
                            R.string.maps_picker_location_services_disabled);
                }

                @Override
                public void onStatusChanged(String providerName, int status, Bundle extras) {
                }
            };
            locationManager.requestSingleUpdate(
                    provider, activeLocationListener, Looper.getMainLooper());
            mainHandler.postDelayed(locationTimeout, LOCATION_TIMEOUT_MS);
        } catch (SecurityException e) {
            stopLocationUpdates();
            tvLocationMessage.setText(R.string.maps_picker_location_error);
        } catch (IllegalArgumentException e) {
            stopLocationUpdates();
            tvLocationMessage.setText(R.string.maps_picker_location_not_found);
        }
    }

    private void tawarkanPengaturanLokasi() {
        new AlertDialog.Builder(this)
                .setMessage(R.string.maps_picker_location_services_disabled)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.maps_picker_open_location_settings,
                        (dialog, which) -> {
                            try {
                                startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
                            } catch (RuntimeException e) {
                                tvLocationMessage.setText(
                                        R.string.maps_picker_location_error);
                            }
                        })
                .show();
    }

    private void stopLocationUpdates() {
        mainHandler.removeCallbacks(locationTimeout);
        if (activeLocationListener != null && locationManager != null) {
            locationManager.removeUpdates(activeLocationListener);
            activeLocationListener = null;
        }
    }

    private boolean hasLocationPermission() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean adaKoneksiInternet() {
        ConnectivityManager manager =
                (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        Network network = manager == null ? null : manager.getActiveNetwork();
        NetworkCapabilities capabilities = network == null || manager == null
                ? null : manager.getNetworkCapabilities(network);
        return capabilities != null
                && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    @Override
    public void onMapReady(GoogleMap map) {
        googleMap = map;
        mapReady = true;
        map.getUiSettings().setZoomControlsEnabled(true);
        map.getUiSettings().setCompassEnabled(true);
        map.setOnMapClickListener(point -> pilihTitik(point, true));

        if (selectedLocation != null) {
            pilihTitik(selectedLocation, false);
        } else {
            double latitude = getIntent().getDoubleExtra(
                    EXTRA_CAMERA_LATITUDE, Double.NaN);
            double longitude = getIntent().getDoubleExtra(
                    EXTRA_CAMERA_LONGITUDE, Double.NaN);
            if (GeoCoordinates.isValid(latitude, longitude)) {
                map.moveCamera(CameraUpdateFactory.newLatLngZoom(
                        new LatLng(latitude, longitude), 12f));
            }
        }

        map.setOnMapLoadedCallback(() -> {
            mapLoaded = true;
            mainHandler.removeCallbacks(mapLoadTimeout);
            mapView.setVisibility(View.VISIBLE);
            tvMapStatus.setVisibility(View.GONE);
            perbaruiStatusKonfirmasi();
        });
        perbaruiStatusKonfirmasi();
    }

    private void pilihTitik(LatLng point, boolean animate) {
        if (!GeoCoordinates.isValid(point.latitude, point.longitude)) {
            tvLocationMessage.setText(R.string.maps_picker_confirm_error);
            return;
        }
        selectedLocation = point;
        if (googleMap != null) {
            if (selectedMarker == null) {
                selectedMarker = googleMap.addMarker(new MarkerOptions()
                        .position(point)
                        .title(getString(R.string.maps_picker_marker_title)));
            } else {
                selectedMarker.setPosition(point);
            }
            if (animate) {
                googleMap.animateCamera(
                        CameraUpdateFactory.newLatLngZoom(point, 16f));
            } else {
                googleMap.moveCamera(
                        CameraUpdateFactory.newLatLngZoom(point, 16f));
            }
        }
        tvCoordinates.setText(formatCoordinates(point));
        tvLocationMessage.setText(R.string.maps_picker_tap_hint);
        perbaruiStatusKonfirmasi();
    }

    private void tampilkanKoordinatTerpilih() {
        if (selectedLocation == null) {
            tvCoordinates.setText(R.string.maps_picker_coordinates_unselected);
            tvLocationMessage.setText(R.string.maps_picker_coordinates_empty);
            return;
        }
        tvCoordinates.setText(formatCoordinates(selectedLocation));
        tvLocationMessage.setText(R.string.maps_picker_tap_hint);
    }

    private String formatCoordinates(LatLng point) {
        return String.format(Locale.US, getString(R.string.maps_picker_coordinates),
                point.latitude, point.longitude);
    }

    private void tampilkanStatusPeta(int messageRes) {
        tvMapStatus.setText(messageRes);
        tvMapStatus.setVisibility(View.VISIBLE);
    }

    private void perbaruiStatusKonfirmasi() {
        btnConfirmLocation.setEnabled(mapReady && mapLoaded && selectedLocation != null);
    }

    private void konfirmasiLokasi() {
        if (selectedLocation == null
                || !GeoCoordinates.isValid(
                        selectedLocation.latitude, selectedLocation.longitude)) {
            tvLocationMessage.setText(R.string.maps_picker_confirm_error);
            return;
        }
        Intent result = new Intent();
        result.putExtra(EXTRA_LATITUDE, selectedLocation.latitude);
        result.putExtra(EXTRA_LONGITUDE, selectedLocation.longitude);
        setResult(RESULT_OK, result);
        finish();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (mapViewInitialized) {
            mapView.onStart();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mapViewInitialized) {
            mapView.onResume();
        }
    }

    @Override
    protected void onPause() {
        if (mapViewInitialized) {
            mapView.onPause();
        }
        super.onPause();
    }

    @Override
    protected void onStop() {
        if (mapViewInitialized) {
            mapView.onStop();
        }
        super.onStop();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        if (selectedLocation != null) {
            outState.putDouble(STATE_SELECTED_LATITUDE, selectedLocation.latitude);
            outState.putDouble(STATE_SELECTED_LONGITUDE, selectedLocation.longitude);
        }
        if (mapViewInitialized) {
            mapView.onSaveInstanceState(outState);
        }
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        stopLocationUpdates();
        mainHandler.removeCallbacks(mapLoadTimeout);
        if (mapViewInitialized) {
            mapView.onDestroy();
        }
        super.onDestroy();
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        if (mapViewInitialized) {
            mapView.onLowMemory();
        }
    }
}
