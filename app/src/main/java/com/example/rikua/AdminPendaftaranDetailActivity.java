package com.example.rikua;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.example.rikua.databinding.ActivityAdminPendaftaranDetailBinding;
import com.google.android.material.button.MaterialButton;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminPendaftaranDetailActivity extends AppCompatActivity {
    public static final String EXTRA_TIKET = "admin_pendaftaran_tiket";
    public static final String EXTRA_STATUS = "admin_pendaftaran_status";
    public static final String EXTRA_TANGGAL_DAFTAR = "admin_pendaftaran_tanggal_daftar";
    public static final String EXTRA_NAMA_SUAMI = "admin_pendaftaran_nama_suami";
    public static final String EXTRA_NAMA_ISTRI = "admin_pendaftaran_nama_istri";
    public static final String EXTRA_TANGGAL_AKAD = "admin_pendaftaran_tanggal_akad";
    public static final String EXTRA_WAKTU_AKAD = "admin_pendaftaran_waktu_akad";
    public static final String EXTRA_LOKASI = "admin_pendaftaran_lokasi";

    private static final String TAG = "AdminPendaftaranDetail";
    private static final int TIMEOUT_MILLIS = 15000;
    private static final int REQUEST_WRITE_DOWNLOADS = 3101;

    private static final class PdfDownload {
        private final Uri uri;
        private final String filename;

        private PdfDownload(Uri uri, String filename) {
            this.uri = uri;
            this.filename = filename;
        }
    }

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Locale localeId = Locale.forLanguageTag("id-ID");

    private ActivityAdminPendaftaranDetailBinding binding;
    private SessionManager sessionManager;
    private String tiket;
    private String statusPendaftaran;
    private boolean dapatSahkan;
    private boolean sedangMengubah;
    private boolean sedangMengunduh;
    private boolean dihancurkan;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);
        if (!penjagaSesiAdmin()) {
            return;
        }

        binding = ActivityAdminPendaftaranDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        tiket = nilaiExtra(EXTRA_TIKET);

        binding.btnKembali.setOnClickListener(v -> finish());
        binding.btnRetry.setOnClickListener(v -> muatDetail());
        binding.btnUnduhSemuaBerkas.setOnClickListener(v -> unduhSemuaBerkas());
        binding.btnMulaiPemeriksaan.setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle(R.string.admin_detail_mulai_periksa)
                        .setMessage(R.string.admin_detail_konfirmasi_periksa)
                        .setNegativeButton(R.string.admin_detail_batal, null)
                        .setPositiveButton(R.string.admin_detail_mulai_periksa,
                                (dialog, which) -> kirimAksi("mulai_pemeriksaan", 0, null))
                        .show());
        binding.btnTolak.setOnClickListener(v ->
                tampilkanDialogCatatan(
                        R.string.admin_detail_alasan_tolak,
                        R.string.admin_detail_alasan_hint,
                        "tolak",
                        0
                ));
        binding.btnSahkan.setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle(R.string.admin_detail_sahkan)
                        .setMessage(R.string.admin_detail_konfirmasi_sahkan)
                        .setNegativeButton(R.string.admin_detail_batal, null)
                        .setPositiveButton(R.string.admin_detail_sahkan,
                                (dialog, which) -> kirimAksi("sahkan_lengkap", 0, null))
                        .show());

        if (tiket.isEmpty()) {
            tampilkanError(getString(R.string.admin_pendaftaran_detail_tidak_valid), false);
        } else {
            binding.tvKodeTiket.setText(tiket);
            muatDetail();
        }
    }

    private boolean penjagaSesiAdmin() {
        String role = sessionManager.getRole();
        boolean admin = role != null && "admin".equalsIgnoreCase(role.trim());
        if (sessionManager.isSessionValid() && admin) {
            return true;
        }

        sessionManager.clearSession();
        Toast.makeText(this, R.string.admin_akun_ditolak, Toast.LENGTH_SHORT).show();
        Intent intent = new Intent(this, AdminLoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
        return false;
    }

    private String nilaiExtra(String key) {
        String value = getIntent().getStringExtra(key);
        return value == null ? "" : value.trim();
    }

    private void muatDetail() {
        if (dihancurkan || tiket == null || tiket.isEmpty()) {
            return;
        }
        tampilkanMemuat();
        executor.execute(() -> {
            HttpURLConnection connection = null;
            try {
                String encodedTicket = URLEncoder.encode(tiket, "UTF-8");
                URL url = new URL(ApiConfig.ADMIN_PENDAFTARAN_DETAIL
                        + "?kode_tiket=" + encodedTicket);
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(TIMEOUT_MILLIS);
                connection.setReadTimeout(TIMEOUT_MILLIS);
                connection.setRequestProperty("Accept", "application/json");
                connection.setRequestProperty(
                        "Authorization",
                        "Bearer " + sessionManager.getToken()
                );

                int responseCode = connection.getResponseCode();
                String responseBody = bacaRespons(connection, responseCode >= 400);
                if (responseCode == HttpURLConnection.HTTP_UNAUTHORIZED) {
                    runOnUiThread(this::akhiriSesi);
                    return;
                }
                if (responseCode == HttpURLConnection.HTTP_FORBIDDEN) {
                    runOnUiThread(() -> tampilkanError(
                            getString(R.string.admin_akses_ditolak), false));
                    return;
                }
                if (responseCode != HttpURLConnection.HTTP_OK) {
                    throw new IOException(pesanServer(responseBody,
                            getString(R.string.admin_detail_error)));
                }

                JSONObject root = new JSONObject(responseBody);
                if (!root.optBoolean("success", false)) {
                    throw new IOException(pesanServer(responseBody,
                            getString(R.string.admin_detail_error)));
                }
                JSONObject data = root.optJSONObject("data");
                if (data == null) {
                    throw new JSONException("Data detail tidak tersedia.");
                }
                runOnUiThread(() -> tampilkanDetail(data));
            } catch (Exception e) {
                android.util.Log.e(TAG, "Gagal memuat detail: "
                        + e.getClass().getSimpleName());
                runOnUiThread(() -> tampilkanError(
                        e instanceof IOException && e.getMessage() != null
                                ? e.getMessage()
                                : getString(R.string.admin_detail_error),
                        true
                ));
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    private void tampilkanMemuat() {
        binding.panelLoading.setVisibility(View.VISIBLE);
        binding.panelError.setVisibility(View.GONE);
        binding.scrollDetail.setVisibility(View.GONE);
        binding.actionBar.setVisibility(View.GONE);
    }

    private void tampilkanError(String pesan, boolean dapatCobaLagi) {
        if (binding == null || dihancurkan) {
            return;
        }
        binding.panelLoading.setVisibility(View.GONE);
        binding.panelError.setVisibility(View.VISIBLE);
        binding.scrollDetail.setVisibility(View.GONE);
        binding.actionBar.setVisibility(View.GONE);
        binding.tvError.setText(pesan);
        binding.btnRetry.setVisibility(dapatCobaLagi ? View.VISIBLE : View.GONE);
    }

    private void tampilkanDetail(JSONObject data) {
        if (binding == null || dihancurkan) {
            return;
        }

        JSONObject registration = data.optJSONObject("pendaftaran");
        JSONObject applicants = data.optJSONObject("calon");
        JSONArray parties = data.optJSONArray("pihak_terkait");
        JSONArray documents = data.optJSONArray("dokumen");
        JSONArray history = data.optJSONArray("riwayat");
        if (registration == null || applicants == null) {
            tampilkanError(getString(R.string.admin_detail_error), true);
            return;
        }

        statusPendaftaran = nilai(registration, "status");
        dapatSahkan = data.optBoolean("can_approve", false);

        binding.tvKodeTiket.setText(nilaiAtauKosong(
                nilai(registration, "kode_tiket")));
        binding.tvStatus.setText(labelStatus(statusPendaftaran));
        terapkanWarnaStatus(binding.tvStatus, statusPendaftaran);
        binding.tvTanggalDaftar.setText(getString(
                R.string.admin_detail_tanggal_pengajuan,
                nilaiAtauKosong(formatTanggal(nilai(registration, "tanggal_daftar")))
        ));
        tampilkanCalon(applicants.optJSONObject("suami"),
                binding.tvNamaSuami, binding.tvDataSuami);
        tampilkanCalon(applicants.optJSONObject("istri"),
                binding.tvNamaIstri, binding.tvDataIstri);
        tampilkanJadwal(registration);
        tampilkanPihak(parties);
        tampilkanDokumen(documents);
        tampilkanRiwayat(history);
        aturAksi();

        binding.panelLoading.setVisibility(View.GONE);
        binding.panelError.setVisibility(View.GONE);
        binding.scrollDetail.setVisibility(View.VISIBLE);
    }

    private void tampilkanCalon(JSONObject calon, TextView namaView, TextView dataView) {
        if (calon == null) {
            namaView.setText(R.string.admin_detail_data_kosong);
            dataView.setText("");
            return;
        }

        namaView.setText(nilaiAtauKosong(nilai(calon, "nama_lengkap")));
        List<String> rows = new ArrayList<>();
        tambahBaris(rows, R.string.admin_detail_nik, nilai(calon, "nik"));

        String tempatLahir = nilai(calon, "tempat_lahir");
        String tanggalLahir = formatTanggal(nilai(calon, "tanggal_lahir"));
        String lahir = gabungkan(tempatLahir, tanggalLahir, ", ");
        tambahBaris(rows, R.string.admin_detail_lahir, lahir);
        tambahBaris(rows, R.string.admin_detail_agama, nilai(calon, "agama"));
        tambahBaris(rows, R.string.admin_detail_pekerjaan, nilai(calon, "pekerjaan"));
        tambahBaris(rows, R.string.admin_detail_pendidikan,
                nilai(calon, "pendidikan_terakhir"));
        tambahBaris(rows, R.string.admin_detail_status_perkawinan,
                labelStatus(nilai(calon, "status_perkawinan")));
        tambahBaris(rows, R.string.admin_detail_alamat, nilai(calon, "alamat"));
        tambahBaris(rows, R.string.admin_detail_telepon, nilai(calon, "no_hp"));
        dataView.setText(rows.isEmpty()
                ? getString(R.string.admin_detail_data_kosong)
                : android.text.TextUtils.join("\n", rows));
    }

    private void tambahBaris(List<String> rows, int labelResource, String value) {
        if (value == null || value.trim().isEmpty()) {
            return;
        }
        rows.add(getString(labelResource) + ": " + value.trim());
    }

    private void tampilkanJadwal(JSONObject registration) {
        String dateTime = nilai(registration, "tanggal_akad");
        if (dateTime.isEmpty()) {
            binding.tvTanggalAkad.setText(R.string.admin_detail_jadwal_kosong);
            binding.tvWaktuAkad.setText("");
        } else {
            String[] parts = dateTime.split(" ", 2);
            binding.tvTanggalAkad.setText(getString(
                    R.string.admin_detail_tanggal_akad,
                    formatTanggal(parts[0])
            ));
            binding.tvWaktuAkad.setText(parts.length > 1
                    ? getString(R.string.admin_detail_waktu_akad,
                            formatWaktu(parts[1]))
                    : "");
        }

        String location = nilai(registration, "lokasi_akad");
        binding.tvLokasiAkad.setText(location.isEmpty()
                ? ""
                : getString(R.string.admin_detail_lokasi_akad, location));
    }

    private void tampilkanPihak(JSONArray parties) {
        binding.containerPihak.removeAllViews();
        if (parties == null || parties.length() == 0) {
            tambahTeks(binding.containerPihak,
                    getString(R.string.admin_detail_pihak_kosong),
                    14, R.color.text_muted, false);
            return;
        }

        for (int i = 0; i < parties.length(); i++) {
            JSONObject party = parties.optJSONObject(i);
            if (party == null) {
                continue;
            }
            String role = labelPeran(nilai(party, "peran"));
            String name = nilaiAtauKosong(nilai(party, "nama_lengkap"));
            List<String> details = new ArrayList<>();
            tambahBaris(details, R.string.admin_detail_nik, nilai(party, "nik"));
            tambahBaris(details, R.string.admin_detail_hubungan, nilai(party, "hubungan"));
            String text = role + ": " + name;
            if (!details.isEmpty()) {
                text += "\n" + android.text.TextUtils.join("\n", details);
            }
            tambahTeks(binding.containerPihak, text, 14,
                    R.color.text_secondary, false);
            if (i < parties.length() - 1) {
                tambahPemisah(binding.containerPihak);
            }
        }
    }

    private void tampilkanDokumen(JSONArray documents) {
        binding.containerDokumen.removeAllViews();
        if (documents == null || documents.length() == 0) {
            tambahTeks(binding.containerDokumen,
                    getString(R.string.admin_detail_dokumen_kosong),
                    14, R.color.text_muted, false);
            return;
        }

        boolean editable = dokumenDapatDiperiksa();
        for (int i = 0; i < documents.length(); i++) {
            JSONObject document = documents.optJSONObject(i);
            if (document == null) {
                continue;
            }

            View item = getLayoutInflater().inflate(
                    R.layout.item_admin_detail_dokumen,
                    binding.containerDokumen,
                    false
            );
            TextView title = item.findViewById(R.id.tv_doc_title);
            TextView required = item.findViewById(R.id.tv_doc_required);
            TextView status = item.findViewById(R.id.tv_doc_status);
            TextView note = item.findViewById(R.id.tv_doc_note);
            TextView date = item.findViewById(R.id.tv_doc_date);
            MaterialButton preview = item.findViewById(R.id.btn_doc_preview);
            MaterialButton verify = item.findViewById(R.id.btn_doc_verify);
            MaterialButton repair = item.findViewById(R.id.btn_doc_repair);
            ViewGroup actionRow = item.findViewById(R.id.row_doc_actions);

            String documentName = nilai(document, "nama_dokumen");
            String documentStatus = nilai(document, "status");
            int documentId = document.optInt("id_dokumen", 0);
            boolean hasFile = documentId > 0;
            boolean isRequired = document.optBoolean("wajib_untuk_pendaftaran", false);

            title.setText(nilaiAtauKosong(documentName));
            required.setText(isRequired
                    ? R.string.admin_detail_wajib
                    : R.string.admin_detail_tidak_wajib);
            status.setText(labelStatus(documentStatus));
            terapkanWarnaStatus(status, documentStatus);

            String correctionNote = nilai(document, "catatan");
            if (!correctionNote.isEmpty()) {
                note.setText(correctionNote);
                note.setVisibility(View.VISIBLE);
            }

            String uploadedAt = nilai(document, "uploaded_at");
            if (hasFile && !uploadedAt.isEmpty()) {
                date.setText(getString(
                        R.string.admin_detail_tanggal_unggah,
                        formatTanggalWaktu(uploadedAt)
                ));
            } else {
                date.setVisibility(View.GONE);
            }

            preview.setVisibility(hasFile ? View.VISIBLE : View.GONE);
            preview.setOnClickListener(v -> bukaDokumen(documentId, preview));
            boolean canReview = editable && hasFile
                    && ("terunggah".equals(documentStatus)
                    || "diverifikasi".equals(documentStatus));
            actionRow.setVisibility(canReview ? View.VISIBLE : View.GONE);
            verify.setVisibility("terunggah".equals(documentStatus)
                    ? View.VISIBLE : View.GONE);
            verify.setOnClickListener(v ->
                    new AlertDialog.Builder(this)
                            .setTitle(R.string.admin_detail_verifikasi)
                            .setMessage(getString(
                                    R.string.admin_detail_konfirmasi_verifikasi,
                                    nilaiAtauKosong(documentName)
                            ))
                            .setNegativeButton(R.string.admin_detail_batal, null)
                            .setPositiveButton(R.string.admin_detail_verifikasi,
                                    (dialog, which) -> kirimAksi(
                                            "verifikasi_dokumen",
                                            documentId,
                                            null
                                    ))
                            .show());
            repair.setOnClickListener(v ->
                    tampilkanDialogCatatan(
                            R.string.admin_detail_catatan_perbaikan,
                            R.string.admin_detail_catatan_hint,
                            "minta_perbaikan",
                            documentId
                    ));

            binding.containerDokumen.addView(item);
        }
    }

    private void unduhSemuaBerkas() {
        if (dihancurkan || sedangMengunduh) {
            return;
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
                && ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                    new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},
                    REQUEST_WRITE_DOWNLOADS
            );
            return;
        }

        sedangMengunduh = true;
        tampilkanStatusPdf(true, getString(R.string.admin_detail_pdf_memproses), false);
        executor.execute(() -> unduhPdfDiLatar());
    }

    private void unduhPdfDiLatar() {
        HttpURLConnection connection = null;
        Uri savedUri = null;
        try {
            String encodedTicket = URLEncoder.encode(tiket, "UTF-8");
            URL url = new URL(ApiConfig.ADMIN_PENDAFTARAN_PDF
                    + "?kode_tiket=" + encodedTicket);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(TIMEOUT_MILLIS);
            connection.setReadTimeout(120000);
            connection.setRequestProperty("Accept", "application/pdf, application/json");
            connection.setRequestProperty(
                    "Authorization",
                    "Bearer " + sessionManager.getToken()
            );

            int responseCode = connection.getResponseCode();
            if (responseCode == HttpURLConnection.HTTP_UNAUTHORIZED) {
                runOnUiThread(this::akhiriSesi);
                return;
            }
            if (responseCode == HttpURLConnection.HTTP_FORBIDDEN) {
                throw new IOException(getString(R.string.admin_akses_ditolak));
            }
            if (responseCode != HttpURLConnection.HTTP_OK) {
                String body = bacaRespons(connection, true);
                throw new IOException(pesanServer(
                        body,
                        getString(R.string.admin_detail_pdf_gagal)
                ));
            }

            String mime = connection.getContentType();
            if (mime != null && mime.contains(";")) {
                mime = mime.substring(0, mime.indexOf(';')).trim();
            }
            if (!"application/pdf".equals(mime)) {
                throw new IOException(getString(R.string.admin_detail_pdf_gagal));
            }

            String filename = namaFilePdfUnduhan();
            PdfDownload downloadedPdf;
            try (InputStream input = connection.getInputStream()) {
                downloadedPdf = simpanPdfDiDownloads(input, filename);
            }
            savedUri = downloadedPdf.uri;
            String savedFilename = downloadedPdf.filename;
            Uri completedUri = savedUri;
            runOnUiThread(() -> {
                sedangMengunduh = false;
                tampilkanStatusPdf(
                        false,
                        getString(R.string.admin_detail_pdf_tersimpan, savedFilename),
                        false
                );
                tampilkanPilihanPdf(completedUri, savedFilename);
            });
        } catch (IOException | SecurityException e) {
            if (savedUri != null) {
                getContentResolver().delete(savedUri, null, null);
            }
            android.util.Log.e(TAG, "PDF pendaftaran gagal diunduh: "
                    + e.getClass().getSimpleName());
            runOnUiThread(() -> {
                sedangMengunduh = false;
                String message = e instanceof IOException && e.getMessage() != null
                        ? e.getMessage()
                        : getString(R.string.admin_detail_pdf_gagal);
                tampilkanStatusPdf(false, message, true);
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            });
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private PdfDownload simpanPdfDiDownloads(InputStream input, String filename)
            throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, filename);
            values.put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf");
            values.put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    Environment.DIRECTORY_DOWNLOADS + "/RIKUA"
            );
            values.put(MediaStore.MediaColumns.IS_PENDING, 1);

            Uri uri = getContentResolver().insert(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    values
            );
            if (uri == null) {
                throw new IOException(getString(R.string.admin_detail_pdf_gagal));
            }

            try {
                OutputStream output = getContentResolver().openOutputStream(uri);
                if (output == null) {
                    throw new IOException(getString(R.string.admin_detail_pdf_gagal));
                }
                try (OutputStream target = output) {
                    salinStream(input, target);
                }
                values.clear();
                values.put(MediaStore.MediaColumns.IS_PENDING, 0);
                if (getContentResolver().update(uri, values, null, null) <= 0) {
                    throw new IOException(getString(R.string.admin_detail_pdf_gagal));
                }
                return new PdfDownload(uri, filename);
            } catch (IOException | SecurityException e) {
                getContentResolver().delete(uri, null, null);
                throw e;
            }
        }

        File directory = new File(
                Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_DOWNLOADS
                ),
                "RIKUA"
        );
        if (!directory.exists() && !directory.mkdirs()) {
            throw new IOException(getString(R.string.admin_detail_pdf_gagal));
        }
        File file = buatFilePdfUnik(directory, filename);
        try (OutputStream output = new FileOutputStream(file)) {
            salinStream(input, output);
        } catch (IOException | SecurityException e) {
            if (file.exists() && !file.delete()) {
                android.util.Log.w(TAG, "Berkas PDF sementara tidak dapat dibersihkan.");
            }
            throw e;
        }
        try {
            Uri uri = FileProvider.getUriForFile(
                    this,
                    getPackageName() + ".fileprovider",
                    file
            );
            return new PdfDownload(uri, file.getName());
        } catch (IllegalArgumentException | SecurityException e) {
            if (file.exists() && !file.delete()) {
                android.util.Log.w(TAG, "Berkas PDF sementara tidak dapat dibersihkan.");
            }
            throw e;
        }
    }

    private File buatFilePdfUnik(File directory, String filename) throws IOException {
        String base = filename.substring(0, filename.length() - 4);
        File file = new File(directory, filename);
        int suffix = 2;
        while (!file.createNewFile()) {
            file = new File(directory, base + "_" + suffix + ".pdf");
            suffix++;
        }
        return file;
    }

    private void salinStream(InputStream input, OutputStream output) throws IOException {
        byte[] buffer = new byte[8192];
        int count;
        while ((count = input.read(buffer)) != -1) {
            output.write(buffer, 0, count);
        }
        output.flush();
    }

    private String namaFilePdfUnduhan() {
        String safeTicket = tiket.replaceAll("[^A-Za-z0-9._-]", "_");
        return (safeTicket.isEmpty() ? "pendaftaran" : safeTicket) + ".pdf";
    }

    private void tampilkanStatusPdf(boolean loading, String message, boolean error) {
        if (binding == null || dihancurkan) {
            return;
        }
        binding.rowPdfStatus.setVisibility(message.isEmpty() ? View.GONE : View.VISIBLE);
        binding.progressPdf.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.tvPdfStatus.setText(message);
        binding.tvPdfStatus.setTextColor(ContextCompat.getColor(
                this,
                error ? R.color.md3_error : R.color.text_secondary
        ));
        binding.btnUnduhSemuaBerkas.setEnabled(!loading);
    }

    private void tampilkanPilihanPdf(Uri uri, String filename) {
        if (binding == null || dihancurkan) {
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.admin_detail_pdf_tersimpan_title)
                .setMessage(getString(R.string.admin_detail_pdf_tersimpan, filename))
                .setPositiveButton(R.string.admin_detail_pdf_buka,
                        (dialog, which) -> bukaPdf(uri))
                .setNeutralButton(R.string.admin_detail_pdf_bagikan,
                        (dialog, which) -> bagikanPdf(uri))
                .setNegativeButton(R.string.admin_detail_batal, null)
                .show();
    }

    private void bukaPdf(Uri uri) {
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, "application/pdf");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(
                    intent,
                    getString(R.string.admin_detail_pdf_buka)
            ));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(
                    this,
                    R.string.admin_detail_pdf_buka_gagal,
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void bagikanPdf(Uri uri) {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("application/pdf");
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.setClipData(ClipData.newUri(getContentResolver(), "RIKUA PDF", uri));
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(
                    intent,
                    getString(R.string.admin_detail_pdf_bagikan)
            ));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(
                    this,
                    R.string.admin_detail_pdf_buka_gagal,
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQUEST_WRITE_DOWNLOADS) {
            return;
        }
        if (grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            unduhSemuaBerkas();
        } else {
            tampilkanStatusPdf(
                    false,
                    getString(R.string.admin_detail_pdf_izin_gagal),
                    true
            );
        }
    }

    private void tampilkanRiwayat(JSONArray history) {
        binding.containerRiwayat.removeAllViews();
        if (history == null || history.length() == 0) {
            tambahTeks(binding.containerRiwayat,
                    getString(R.string.admin_detail_riwayat_kosong),
                    14, R.color.text_muted, false);
            return;
        }

        for (int i = 0; i < history.length(); i++) {
            JSONObject event = history.optJSONObject(i);
            if (event == null) {
                continue;
            }

            String title = labelAksi(nilai(event, "aksi"));
            String documentName = nilai(event, "nama_dokumen");
            if (!documentName.isEmpty()) {
                title += ": " + documentName;
            }
            String actor = nilaiAtauKosong(nilai(event, "nama_aktor"));
            String occurredAt = nilai(event, "terjadi_pada");
            String meta = getString(
                    R.string.admin_detail_riwayat_aktor,
                    actor,
                    formatTanggalWaktu(occurredAt)
            );

            tambahTeks(binding.containerRiwayat, title, 15,
                    R.color.text_primary, true);
            tambahTeks(binding.containerRiwayat, meta, 13,
                    R.color.text_muted, false);

            String registrationBefore = nilai(event, "status_pendaftaran_sebelum");
            String registrationAfter = nilai(event, "status_pendaftaran_sesudah");
            if (!registrationBefore.isEmpty() && !registrationAfter.isEmpty()) {
                tambahTeks(binding.containerRiwayat, getString(
                        R.string.admin_detail_status_berubah,
                        labelStatus(registrationBefore),
                        labelStatus(registrationAfter)
                ), 13, R.color.text_secondary, false);
            }

            String documentBefore = nilai(event, "status_dokumen_sebelum");
            String documentAfter = nilai(event, "status_dokumen_sesudah");
            if (!documentBefore.isEmpty() && !documentAfter.isEmpty()) {
                tambahTeks(binding.containerRiwayat, getString(
                        R.string.admin_detail_status_berubah,
                        labelStatus(documentBefore),
                        labelStatus(documentAfter)
                ), 13, R.color.text_secondary, false);
            }

            String note = nilai(event, "catatan");
            if (!note.isEmpty()) {
                tambahTeks(binding.containerRiwayat, note, 14,
                        R.color.text_secondary, false);
            }
            if (i < history.length() - 1) {
                tambahPemisah(binding.containerRiwayat);
            }
        }
    }

    private void tambahTeks(
            LinearLayout container,
            String text,
            int textSize,
            int colorResource,
            boolean bold
    ) {
        TextView view = new TextView(this);
        view.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        view.setText(text);
        view.setTextSize(textSize);
        view.setTextColor(ContextCompat.getColor(this, colorResource));
        view.setGravity(Gravity.START);
        if (bold) {
            view.setTypeface(view.getTypeface(), android.graphics.Typeface.BOLD);
        }
        view.setPadding(0, 3, 0, 3);
        container.addView(view);
    }

    private void tambahPemisah(LinearLayout container) {
        View divider = new View(this);
        float density = getResources().getDisplayMetrics().density;
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                Math.round(density)
        );
        params.topMargin = Math.round(12 * density);
        params.bottomMargin = Math.round(12 * density);
        divider.setLayoutParams(params);
        divider.setBackgroundColor(ContextCompat.getColor(this, R.color.divider));
        container.addView(divider);
    }

    private void aturAksi() {
        boolean terminal = "lengkap".equals(statusPendaftaran)
                || "ditolak".equals(statusPendaftaran);
        boolean dapatDitinjau = "dikirim".equals(statusPendaftaran)
                || "diperiksa".equals(statusPendaftaran)
                || "perlu_perbaikan".equals(statusPendaftaran)
                || "dijadwalkan".equals(statusPendaftaran);

        binding.btnMulaiPemeriksaan.setVisibility(
                "dikirim".equals(statusPendaftaran)
                        || "perlu_perbaikan".equals(statusPendaftaran)
                        ? View.VISIBLE : View.GONE
        );
        binding.actionBar.setVisibility(dapatDitinjau ? View.VISIBLE : View.GONE);
        binding.btnTolak.setEnabled(dapatDitinjau && !terminal);
        binding.btnSahkan.setEnabled(dapatSahkan && dapatDitinjau && !terminal);

        if (terminal) {
            binding.tvCatatanStatus.setText(R.string.admin_detail_hint_selesai);
            binding.tvCatatanStatus.setVisibility(View.VISIBLE);
        } else if (dapatSahkan) {
            binding.tvActionHint.setText(R.string.admin_detail_hint_siap);
            binding.tvCatatanStatus.setVisibility(View.GONE);
        } else if ("dijadwalkan".equals(statusPendaftaran)) {
            binding.tvActionHint.setText(R.string.admin_detail_hint_jadwal);
            binding.tvCatatanStatus.setVisibility(View.GONE);
        } else if (dapatDitinjau) {
            binding.tvActionHint.setText(R.string.admin_detail_hint_sahkan);
            binding.tvCatatanStatus.setVisibility(View.GONE);
        } else {
            binding.actionBar.setVisibility(View.GONE);
            binding.tvCatatanStatus.setText(R.string.admin_detail_hint_belum_dikirim);
            binding.tvCatatanStatus.setVisibility(View.VISIBLE);
        }
    }

    private boolean dokumenDapatDiperiksa() {
        return "diperiksa".equals(statusPendaftaran)
                || "dijadwalkan".equals(statusPendaftaran);
    }

    private void tampilkanDialogCatatan(
            int titleResource,
            int hintResource,
            String action,
            int documentId
    ) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int sidePadding = getResources().getDimensionPixelSize(R.dimen.page_gutter);
        form.setPadding(sidePadding, 8, sidePadding, 0);

        TextView label = new TextView(this);
        label.setText(titleResource);
        label.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        label.setTextSize(14);

        EditText input = new EditText(this);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setMinLines(3);
        input.setMaxLines(6);
        input.setHint(hintResource);
        input.setTextSize(16);
        input.setPadding(12, 12, 12, 12);

        form.addView(label);
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        inputParams.topMargin = Math.round(
                8 * getResources().getDisplayMetrics().density);
        form.addView(input, inputParams);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(titleResource)
                .setView(form)
                .setNegativeButton(R.string.admin_detail_batal, null)
                .setPositiveButton(R.string.admin_detail_kirim, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String note = input.getText().toString().trim();
                    if (note.isEmpty()) {
                        input.setError(getString(R.string.admin_detail_catatan_wajib));
                        input.requestFocus();
                        return;
                    }
                    dialog.dismiss();
                    kirimAksi(action, documentId, note);
                }));
        dialog.show();
    }

    private void kirimAksi(String action, int documentId, String note) {
        if (sedangMengubah || dihancurkan) {
            return;
        }
        sedangMengubah = true;
        binding.tvActionHint.setText(R.string.admin_detail_menyimpan);
        binding.btnMulaiPemeriksaan.setEnabled(false);
        binding.btnTolak.setEnabled(false);
        binding.btnSahkan.setEnabled(false);

        executor.execute(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection)
                        new URL(ApiConfig.ADMIN_PENDAFTARAN_AKSI).openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(TIMEOUT_MILLIS);
                connection.setReadTimeout(TIMEOUT_MILLIS);
                connection.setDoOutput(true);
                connection.setRequestProperty("Accept", "application/json");
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                connection.setRequestProperty(
                        "Authorization",
                        "Bearer " + sessionManager.getToken()
                );

                JSONObject payload = new JSONObject();
                payload.put("kode_tiket", tiket);
                payload.put("aksi", action);
                if (documentId > 0) {
                    payload.put("id_dokumen", documentId);
                }
                if (note != null) {
                    payload.put("catatan", note);
                }
                try (java.io.OutputStream output = connection.getOutputStream()) {
                    output.write(payload.toString().getBytes(StandardCharsets.UTF_8));
                }

                int responseCode = connection.getResponseCode();
                String body = bacaRespons(connection, responseCode >= 400);
                if (responseCode == HttpURLConnection.HTTP_UNAUTHORIZED) {
                    runOnUiThread(this::akhiriSesi);
                    return;
                }
                if (responseCode == HttpURLConnection.HTTP_FORBIDDEN) {
                    throw new IOException(getString(R.string.admin_akses_ditolak));
                }
                JSONObject response = new JSONObject(body);
                if (responseCode != HttpURLConnection.HTTP_OK
                        || !response.optBoolean("success", false)) {
                    throw new IOException(pesanServer(body,
                            getString(R.string.admin_detail_gagal)));
                }

                String message = response.optString(
                        "message",
                        getString(R.string.admin_detail_berhasil)
                );
                runOnUiThread(() -> {
                    sedangMengubah = false;
                    Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                    muatDetail();
                });
            } catch (Exception e) {
                android.util.Log.e(TAG, "Aksi gagal: "
                        + e.getClass().getSimpleName());
                runOnUiThread(() -> {
                    sedangMengubah = false;
                    aturAksi();
                    Toast.makeText(
                            this,
                            e instanceof IOException && e.getMessage() != null
                                    ? e.getMessage()
                                    : getString(R.string.admin_detail_gagal),
                            Toast.LENGTH_LONG
                    ).show();
                });
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    private void bukaDokumen(int documentId, MaterialButton button) {
        if (sedangMengubah || documentId <= 0) {
            return;
        }
        button.setEnabled(false);
        button.setText(R.string.admin_detail_mengunduh);
        executor.execute(() -> {
            HttpURLConnection connection = null;
            try {
                String url = ApiConfig.ADMIN_PENDAFTARAN_FILE
                        + "?id_dokumen=" + documentId;
                connection = (HttpURLConnection) new URL(url).openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(TIMEOUT_MILLIS);
                connection.setReadTimeout(TIMEOUT_MILLIS);
                connection.setRequestProperty(
                        "Authorization",
                        "Bearer " + sessionManager.getToken()
                );

                int responseCode = connection.getResponseCode();
                if (responseCode == HttpURLConnection.HTTP_UNAUTHORIZED) {
                    runOnUiThread(this::akhiriSesi);
                    return;
                }
                if (responseCode == HttpURLConnection.HTTP_FORBIDDEN) {
                    throw new IOException(getString(R.string.admin_akses_ditolak));
                }
                if (responseCode != HttpURLConnection.HTTP_OK) {
                    throw new IOException(getString(R.string.admin_detail_file_gagal));
                }

                String mime = connection.getContentType();
                if (mime != null && mime.contains(";")) {
                    mime = mime.substring(0, mime.indexOf(';')).trim();
                }
                if (!"application/pdf".equals(mime)
                        && !"image/jpeg".equals(mime)
                        && !"image/png".equals(mime)) {
                    throw new IOException(getString(R.string.admin_detail_file_gagal));
                }

                File directory = new File(getCacheDir(), "admin-review-documents");
                if (!directory.exists() && !directory.mkdirs()) {
                    throw new IOException(getString(R.string.admin_detail_file_gagal));
                }
                String extension = "application/pdf".equals(mime) ? ".pdf"
                        : ("image/png".equals(mime) ? ".png" : ".jpg");
                File file = new File(directory, "document_" + documentId + extension);
                try (InputStream input = connection.getInputStream();
                     FileOutputStream output = new FileOutputStream(file)) {
                    byte[] buffer = new byte[8192];
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        output.write(buffer, 0, count);
                    }
                }

                Uri uri = FileProvider.getUriForFile(
                        this,
                        getPackageName() + ".fileprovider",
                        file
                );
                Intent intent = new Intent(Intent.ACTION_VIEW);
                intent.setDataAndType(uri, mime);
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                runOnUiThread(() -> {
                    button.setEnabled(true);
                    button.setText(R.string.admin_detail_buka_dokumen);
                    try {
                        startActivity(Intent.createChooser(intent,
                                getString(R.string.admin_detail_buka_dokumen)));
                    } catch (ActivityNotFoundException e) {
                        Toast.makeText(this, R.string.admin_detail_buka_gagal,
                                Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Exception e) {
                android.util.Log.e(TAG, "Dokumen gagal dibuka: "
                        + e.getClass().getSimpleName());
                runOnUiThread(() -> {
                    button.setEnabled(true);
                    button.setText(R.string.admin_detail_buka_dokumen);
                    Toast.makeText(
                            this,
                            e instanceof IOException && e.getMessage() != null
                                    ? e.getMessage()
                                    : getString(R.string.admin_detail_file_gagal),
                            Toast.LENGTH_LONG
                    ).show();
                });
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    private String bacaRespons(HttpURLConnection connection, boolean error) throws IOException {
        InputStream input = error ? connection.getErrorStream() : connection.getInputStream();
        if (input == null) {
            return "";
        }
        StringBuilder response = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }
        }
        return response.toString();
    }

    private String pesanServer(String body, String fallback) {
        try {
            JSONObject response = new JSONObject(body);
            String message = response.optString("message", "").trim();
            return message.isEmpty() ? fallback : message;
        } catch (JSONException e) {
            return fallback;
        }
    }

    private void akhiriSesi() {
        if (dihancurkan) {
            return;
        }
        sessionManager.clearSession();
        Toast.makeText(this, R.string.admin_akun_ditolak, Toast.LENGTH_SHORT).show();
        Intent intent = new Intent(this, AdminLoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private String nilai(JSONObject object, String key) {
        if (object == null || object.isNull(key)) {
            return "";
        }
        String value = object.optString(key, "");
        return "null".equalsIgnoreCase(value) ? "" : value.trim();
    }

    private String nilaiAtauKosong(String value) {
        return value == null || value.trim().isEmpty()
                ? getString(R.string.admin_detail_data_kosong)
                : value.trim();
    }

    private String labelStatus(String status) {
        if (status == null || status.trim().isEmpty()) {
            return getString(R.string.admin_pendaftaran_status_tidak_tersedia);
        }
        switch (status) {
            case "dikirim":
                return "Dikirim";
            case "diperiksa":
                return "Diperiksa";
            case "perlu_perbaikan":
                return "Perlu perbaikan";
            case "diverifikasi":
                return "Diverifikasi";
            case "belum_diunggah":
                return "Belum diunggah";
            case "terunggah":
                return "Terunggah";
            case "dijadwalkan":
                return "Dijadwalkan";
            case "lengkap":
                return "Lengkap";
            case "ditolak":
                return "Ditolak";
            case "draf":
                return "Draf";
            default:
                String label = status.replace('_', ' ');
                return label.substring(0, 1).toUpperCase(localeId) + label.substring(1);
        }
    }

    private String labelPeran(String role) {
        switch (role) {
            case "wali":
                return "Wali nikah";
            case "saksi_1":
                return "Saksi pertama";
            case "saksi_2":
                return "Saksi kedua";
            default:
                return labelStatus(role);
        }
    }

    private String labelAksi(String action) {
        switch (action) {
            case "pendaftaran_dikirim":
                return "Pendaftaran dikirim";
            case "dokumen_diunggah":
                return "Dokumen diunggah";
            case "pemeriksaan_dimulai":
                return "Pemeriksaan dimulai";
            case "verifikasi_dokumen":
                return "Dokumen diverifikasi";
            case "minta_perbaikan":
                return "Perbaikan diminta";
            case "pendaftaran_disahkan":
                return "Pendaftaran disahkan";
            case "pendaftaran_ditolak":
                return "Pendaftaran ditolak";
            default:
                return labelStatus(action);
        }
    }

    private String formatTanggal(String value) {
        if (value == null || value.trim().isEmpty()) {
            return "";
        }
        Date parsed = parseTanggal(value, "yyyy-MM-dd");
        if (parsed == null) {
            parsed = parseTanggal(value, "yyyy-MM-dd HH:mm:ss");
        }
        if (parsed == null) {
            return value;
        }
        return new SimpleDateFormat("d MMMM yyyy", localeId).format(parsed);
    }

    private String formatWaktu(String value) {
        Date parsed = parseTanggal(value, "HH:mm:ss");
        if (parsed == null) {
            parsed = parseTanggal(value, "HH:mm");
        }
        if (parsed == null) {
            return value;
        }
        return new SimpleDateFormat("HH.mm 'WIB'", localeId).format(parsed);
    }

    private String formatTanggalWaktu(String value) {
        if (value == null || value.trim().isEmpty()) {
            return getString(R.string.admin_detail_data_kosong);
        }
        Date parsed = parseTanggal(value, "yyyy-MM-dd HH:mm:ss");
        if (parsed == null) {
            parsed = parseTanggal(value, "yyyy-MM-dd'T'HH:mm:ss");
        }
        if (parsed == null) {
            parsed = parseTanggal(value, "yyyy-MM-dd");
        }
        return parsed == null
                ? value
                : new SimpleDateFormat("d MMM yyyy, HH.mm", localeId).format(parsed);
    }

    private Date parseTanggal(String value, String pattern) {
        SimpleDateFormat parser = new SimpleDateFormat(pattern, Locale.US);
        parser.setLenient(false);
        parser.setTimeZone(TimeZone.getTimeZone("Asia/Jakarta"));
        try {
            return parser.parse(value);
        } catch (ParseException e) {
            return null;
        }
    }

    private String gabungkan(String left, String right, String separator) {
        if (left.isEmpty()) {
            return right;
        }
        if (right.isEmpty()) {
            return left;
        }
        return left + separator + right;
    }

    private void terapkanWarnaStatus(TextView view, String status) {
        int background;
        int foreground;
        switch (status == null ? "" : status) {
            case "dikirim":
                background = R.color.badge_teal_bg;
                foreground = R.color.badge_teal_text;
                break;
            case "diperiksa":
            case "dijadwalkan":
                background = R.color.badge_blue_bg;
                foreground = R.color.badge_blue_text;
                break;
            case "perlu_perbaikan":
                background = R.color.badge_amber_bg;
                foreground = R.color.badge_amber_text;
                break;
            case "diverifikasi":
            case "lengkap":
                background = R.color.badge_emerald_bg;
                foreground = R.color.badge_emerald_text;
                break;
            case "ditolak":
                background = R.color.badge_rose_bg;
                foreground = R.color.badge_rose_text;
                break;
            default:
                background = R.color.status_offline_bg;
                foreground = R.color.status_offline_text;
                break;
        }
        view.setBackgroundTintList(ColorStateList.valueOf(
                ContextCompat.getColor(this, background)));
        view.setTextColor(ContextCompat.getColor(this, foreground));
    }

    @Override
    protected void onDestroy() {
        dihancurkan = true;
        executor.shutdownNow();
        binding = null;
        super.onDestroy();
    }
}
