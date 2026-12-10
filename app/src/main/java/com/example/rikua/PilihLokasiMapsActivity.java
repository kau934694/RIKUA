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
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import org.maplibre.android.annotations.Marker;
import org.maplibre.android.annotations.MarkerOptions;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;

import java.util.Locale;
import java.util.Map;

public class PilihLokasiMapsActivity extends AppCompatActivity
        implements MapLibreMap.OnMapClickListener {

    private static final String TAG = "RikuaMap";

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
    private static final double KUA_LATITUDE = -7.0986391;
    private static final double KUA_LONGITUDE = 109.316585;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private MapView mapView;
    private MapLibreMap mapLibreMap;
    private Marker selectedMarker;
    private LatLng selectedLocation;
    private TextView tvMapStatus;
    private TextView tvLatitude;
    private TextView tvLongitude;
    private TextView tvLocationMessage;
    private View mapStatusPanel;
    private ProgressBar progressMap;
    private MaterialButton btnRetryMap;
    private MaterialButton btnConfirmLocation;
    private LocationManager locationManager;
    private LocationListener activeLocationListener;
    private boolean mapViewInitialized;
    private boolean mapReady;
    private boolean mapLoaded;

    private final MapView.OnDidFailLoadingMapListener mapFailureListener =
            this::onMapFailure;

    private final MapView.OnDidFinishLoadingStyleListener styleFinishedListener = () -> {
        Log.d(TAG, "style selesai dimuat, mapLoaded=" + mapLoaded);
        if (!isFinishing() && !isDestroyed() && !mapLoaded && mapLibreMap != null) {
            petaBerhasilDimuat();
        }
    };

    private final Runnable mapLoadTimeout = () -> {
        Log.e(TAG, "timeout pemuatan peta, mapLoaded=" + mapLoaded);
        if (!mapLoaded) {
            tampilkanStatusPeta(pesanKegagalanPeta(), true);
        }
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
        MapLibreConfig.initialize(this);
        setResult(RESULT_CANCELED);
        setContentView(R.layout.activity_pilih_lokasi_maps);

        mapView = findViewById(R.id.map_view);
        mapStatusPanel = findViewById(R.id.map_status_panel);
        tvMapStatus = findViewById(R.id.tv_map_status);
        tvLatitude = findViewById(R.id.tv_latitude);
        tvLongitude = findViewById(R.id.tv_longitude);
        tvLocationMessage = findViewById(R.id.tv_location_message);
        progressMap = findViewById(R.id.progress_map);
        btnRetryMap = findViewById(R.id.btn_retry_map);
        btnConfirmLocation = findViewById(R.id.btn_confirm_location);
        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);

        MaterialToolbar toolbar = findViewById(R.id.toolbar_maps_picker);
        terapkanWindowInsets(toolbar, findViewById(R.id.panel_bawah));
        toolbar.setNavigationOnClickListener(v -> finish());
        findViewById(R.id.btn_use_my_location).setOnClickListener(v -> ambilLokasiPerangkat());
        btnConfirmLocation.setOnClickListener(v -> konfirmasiLokasi());
        btnRetryMap.setOnClickListener(v -> muatUlangPeta());

        pulihkanLokasiTerpilih(savedInstanceState);
        tampilkanKoordinatTerpilih();

        try {
            mapView.addOnDidFailLoadingMapListener(mapFailureListener);
            mapView.addOnDidFinishLoadingStyleListener(styleFinishedListener);
            mapView.onCreate(savedInstanceState);
            mapViewInitialized = true;
            tampilkanStatusMemuatPeta();
            mapView.getMapAsync(this::onMapReady);
            mainHandler.postDelayed(mapLoadTimeout, MAP_LOAD_TIMEOUT_MS);
        } catch (RuntimeException e) {
            Log.e(TAG, "gagal inisialisasi MapView", e);
            tampilkanStatusPeta(R.string.maps_picker_load_failed, true);
        }
    }

    /**
     * Memberi jarak pada toolbar (status bar) dan panel bawah (tombol navigasi)
     * agar layout tidak tertutup bar sistem pada mode edge-to-edge.
     */
    private void terapkanWindowInsets(View toolbar, View panelBawah) {
        final View root = findViewById(R.id.root_maps_picker);
        final int toolbarPaddingTop = toolbar.getPaddingTop();
        final int panelPaddingBottom = panelBawah.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout());
            toolbar.setPadding(
                    toolbar.getPaddingLeft(),
                    toolbarPaddingTop + bars.top,
                    toolbar.getPaddingRight(),
                    toolbar.getPaddingBottom());
            panelBawah.setPadding(
                    panelBawah.getPaddingLeft(),
                    panelBawah.getPaddingTop(),
                    panelBawah.getPaddingRight(),
                    panelPaddingBottom + bars.bottom);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(root);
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

        try {
            String provider = pilihProviderLokasi(fineGranted);
            if (provider == null) {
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

    private String pilihProviderLokasi(boolean fineGranted) {
        if (locationManager == null) {
            return null;
        }
        if (fineGranted && locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            return LocationManager.GPS_PROVIDER;
        }
        if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            return LocationManager.NETWORK_PROVIDER;
        }
        return null;
    }

    /**
     * Hanya sebagai petunjuk untuk memilih teks pesan setelah peta gagal.
     * Tidak dipakai untuk memblokir pemuatan peta, dan tidak memakai
     * NET_CAPABILITY_VALIDATED yang sering bernilai false walau internet jalan.
     */
    private boolean adaKoneksiInternet() {
        ConnectivityManager manager =
                (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        if (manager == null) {
            return false;
        }
        Network network = manager.getActiveNetwork();
        NetworkCapabilities capabilities = network == null
                ? null : manager.getNetworkCapabilities(network);
        return capabilities != null
                && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private int pesanKegagalanPeta() {
        return adaKoneksiInternet()
                ? R.string.maps_picker_load_failed
                : R.string.maps_picker_no_connection;
    }

    @Override
    public boolean onMapClick(@androidx.annotation.NonNull LatLng point) {
        pilihTitik(point, true);
        return true;
    }

    private void onMapReady(MapLibreMap map) {
        mapLibreMap = map;
        mapReady = true;
        map.getUiSettings().setCompassEnabled(true);
        map.addOnMapClickListener(this);
        muatStylePeta();
    }

    private void muatStylePeta() {
        mapLoaded = false;
        mainHandler.removeCallbacks(mapLoadTimeout);
        perbaruiStatusKonfirmasi();
        tampilkanStatusMemuatPeta();

        if (mapLibreMap == null) {
            mapView.getMapAsync(this::onMapReady);
        } else {
            bersihkanPenanda();
            mapLibreMap.setStyle(MapLibreConfig.STYLE_URL, style -> {
                Log.d(TAG, "callback setStyle terpanggil, mapLoaded=" + mapLoaded);
                if (!isFinishing() && !isDestroyed() && !mapLoaded) {
                    petaBerhasilDimuat();
                }
            });
        }
        mainHandler.postDelayed(mapLoadTimeout, MAP_LOAD_TIMEOUT_MS);
    }

    private void muatUlangPeta() {
        try {
            if (!mapViewInitialized) {
                mapView.onCreate(null);
                mapViewInitialized = true;
            }
            muatStylePeta();
        } catch (RuntimeException e) {
            Log.e(TAG, "gagal memuat ulang peta", e);
            tampilkanStatusPeta(R.string.maps_picker_load_failed, true);
        }
    }

    private void petaBerhasilDimuat() {
        mapLoaded = true;
        mainHandler.removeCallbacks(mapLoadTimeout);
        if (selectedLocation != null) {
            pilihTitik(selectedLocation, false);
        } else {
            mapLibreMap.moveCamera(CameraUpdateFactory.newLatLngZoom(
                    pusatKameraAwal(), 12f));
        }
        mapStatusPanel.setVisibility(View.GONE);
        perbaruiStatusKonfirmasi();
    }

    private LatLng pusatKameraAwal() {
        double latitude = getIntent().getDoubleExtra(
                EXTRA_CAMERA_LATITUDE, KUA_LATITUDE);
        double longitude = getIntent().getDoubleExtra(
                EXTRA_CAMERA_LONGITUDE, KUA_LONGITUDE);
        if (!GeoCoordinates.isValid(latitude, longitude)) {
            return new LatLng(KUA_LATITUDE, KUA_LONGITUDE);
        }
        return new LatLng(latitude, longitude);
    }

    private void onMapFailure(String errorMessage) {
        Log.e(TAG, "onMapFailure: " + errorMessage + " | mapLoaded=" + mapLoaded);
        if (mapLoaded) {
            // Peta sudah tampil. Error sekunder (misalnya satu tile gagal)
            // tidak boleh menimpa peta yang sudah berhasil dimuat.
            return;
        }
        tampilkanStatusPeta(pesanKegagalanPeta(), true);
    }

    private void pilihTitik(LatLng point, boolean animate) {
        double latitude = point.getLatitude();
        double longitude = point.getLongitude();
        if (!GeoCoordinates.isValid(latitude, longitude)) {
            tvLocationMessage.setText(R.string.maps_picker_confirm_error);
            return;
        }
        selectedLocation = point;
        if (mapLibreMap != null && mapLoaded) {
            if (selectedMarker == null) {
                selectedMarker = mapLibreMap.addMarker(new MarkerOptions()
                        .position(point)
                        .title(getString(R.string.maps_picker_marker_title)));
            } else {
                selectedMarker.setPosition(point);
            }
            if (animate) {
                mapLibreMap.animateCamera(
                        CameraUpdateFactory.newLatLngZoom(point, 16f));
            } else {
                mapLibreMap.moveCamera(
                        CameraUpdateFactory.newLatLngZoom(point, 16f));
            }
        }
        tampilkanKoordinat(point);
        tvLocationMessage.setText(R.string.maps_picker_tap_hint);
        perbaruiStatusKonfirmasi();
    }

    private void tampilkanKoordinatTerpilih() {
        if (selectedLocation == null) {
            tvLatitude.setText(R.string.maps_picker_coordinate_unselected);
            tvLongitude.setText(R.string.maps_picker_coordinate_unselected);
            tvLocationMessage.setText(R.string.maps_picker_coordinates_empty);
            return;
        }
        tampilkanKoordinat(selectedLocation);
        tvLocationMessage.setText(R.string.maps_picker_tap_hint);
    }

    private void tampilkanKoordinat(LatLng point) {
        tvLatitude.setText(String.format(
                Locale.US, getString(R.string.maps_picker_coordinate_value),
                point.getLatitude()));
        tvLongitude.setText(String.format(
                Locale.US, getString(R.string.maps_picker_coordinate_value),
                point.getLongitude()));
    }

    private void tampilkanStatusMemuatPeta() {
        progressMap.setVisibility(View.VISIBLE);
        btnRetryMap.setVisibility(View.GONE);
        tvMapStatus.setText(R.string.maps_picker_map_loading);
        mapStatusPanel.setVisibility(View.VISIBLE);
    }

    private void tampilkanStatusPeta(int messageRes, boolean retryable) {
        mainHandler.removeCallbacks(mapLoadTimeout);
        mapLoaded = false;
        progressMap.setVisibility(View.GONE);
        btnRetryMap.setVisibility(retryable ? View.VISIBLE : View.GONE);
        tvMapStatus.setText(messageRes);
        mapStatusPanel.setVisibility(View.VISIBLE);
        perbaruiStatusKonfirmasi();
    }

    private void bersihkanPenanda() {
        if (selectedMarker != null && mapLibreMap != null) {
            mapLibreMap.removeMarker(selectedMarker);
            selectedMarker = null;
        }
    }

    private void perbaruiStatusKonfirmasi() {
        btnConfirmLocation.setEnabled(
                mapReady && mapLoaded && selectedLocation != null);
    }

    private void konfirmasiLokasi() {
        if (selectedLocation == null
                || !GeoCoordinates.isValid(
                        selectedLocation.getLatitude(), selectedLocation.getLongitude())) {
            tvLocationMessage.setText(R.string.maps_picker_confirm_error);
            return;
        }
        Intent result = new Intent();
        result.putExtra(EXTRA_LATITUDE, selectedLocation.getLatitude());
        result.putExtra(EXTRA_LONGITUDE, selectedLocation.getLongitude());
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
            outState.putDouble(STATE_SELECTED_LATITUDE, selectedLocation.getLatitude());
            outState.putDouble(STATE_SELECTED_LONGITUDE, selectedLocation.getLongitude());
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
            mapView.removeOnDidFailLoadingMapListener(mapFailureListener);
            mapView.removeOnDidFinishLoadingStyleListener(styleFinishedListener);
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