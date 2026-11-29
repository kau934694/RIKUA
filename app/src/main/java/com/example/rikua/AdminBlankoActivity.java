package com.example.rikua;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminBlankoActivity extends AppCompatActivity {
    private static final int MAX_PDF_BYTES = 10 * 1024 * 1024;

    private SessionManager sessionManager;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<AdminBlankoItem> semua = new ArrayList<>();
    private AdminBlankoAdapter adapter;
    private String filterKategori = null;
    private String pdfBase64;
    private String pdfNama;

    private final ActivityResultLauncher<String> pilihPdf =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null) return;
                try {
                    String mime = getContentResolver().getType(uri);
                    if (uri.getLastPathSegment() == null
                            || (!"application/pdf".equals(mime)
                            && !uri.toString().toLowerCase(Locale.ROOT).endsWith(".pdf"))) {
                        throw new IllegalArgumentException(getString(R.string.admin_blanko_pdf_format));
                    }
                    byte[] data;
                    try (InputStream input = getContentResolver().openInputStream(uri)) {
                        if (input == null) throw new IllegalArgumentException(getString(R.string.admin_blanko_pdf_format));
                        java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
                        byte[] buffer = new byte[8192];
                        int read;
                        while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
                        data = output.toByteArray();
                    }
                    if (data.length > MAX_PDF_BYTES) {
                        throw new IllegalArgumentException(getString(R.string.admin_blanko_pdf_ukuran));
                    }
                    if (data.length < 5
                            || data[0] != '%' || data[1] != 'P'
                            || data[2] != 'D' || data[3] != 'F'
                            || data[4] != '-') {
                        throw new IllegalArgumentException(getString(R.string.admin_blanko_pdf_format));
                    }
                    pdfBase64 = android.util.Base64.encodeToString(data, android.util.Base64.NO_WRAP);
                    pdfNama = uri.getLastPathSegment();
                    updatePdfStatus(pdfNama);
                } catch (Exception e) {
                    Toast.makeText(this,
                            e.getMessage() != null ? e.getMessage() : getString(R.string.admin_blanko_pdf_format),
                            Toast.LENGTH_LONG).show();
                }
            });

    private TextView pdfStatusView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sessionManager = new SessionManager(this);
        if (!penjagaSesiAdmin()) return;
        setContentView(R.layout.activity_admin_blanko);

        adapter = new AdminBlankoAdapter(new AdminBlankoAdapter.ActionListener() {
            @Override public void onEdit(AdminBlankoItem item) { bukaForm(item); }
            @Override public void onDelete(AdminBlankoItem item) { konfirmasiHapus(item); }
        });
        androidx.recyclerview.widget.RecyclerView rv = findViewById(R.id.rv_blanko_admin);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        findViewById(R.id.btn_kembali_blanko).setOnClickListener(v -> finish());
        findViewById(R.id.btn_tambah_blanko).setOnClickListener(v -> bukaForm(null));
        findViewById(R.id.btn_coba_lagi_blanko).setOnClickListener(v -> muatBlanko());
        ((EditText) findViewById(R.id.et_cari_blanko)).addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { terapkanFilter(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        muatBlanko();
    }

    private boolean penjagaSesiAdmin() {
        String role = sessionManager.getRole();
        if (sessionManager.isSessionValid()
                && role != null && "admin".equalsIgnoreCase(role.trim())) {
            return true;
        }
        sessionManager.clearSession();
        Intent intent = new Intent(this, AdminLoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
        return false;
    }

    private void muatBlanko() {
        tampilkanLoading();
        executor.execute(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(ApiConfig.ADMIN_GET_BLANKO).openConnection();
                connection.setRequestMethod("GET");
                connection.setUseCaches(false);
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(15000);
                connection.setRequestProperty("Accept", "application/json");
                connection.setRequestProperty("Authorization", "Bearer " + sessionManager.getToken());
                int code = connection.getResponseCode();
                String response = bacaRespons(connection, code >= 400);
                JSONObject json = new JSONObject(response);
                if (code == 401) { runOnUiThread(this::kelolaSesiTidakValid); return; }
                if (code == 403) {
                    runOnUiThread(() -> tampilkanAksesDitolak(json.optString("message",
                            getString(R.string.admin_akses_ditolak))));
                    return;
                }
                if (code < 200 || code >= 300 || !json.optBoolean("success", false)) {
                    throw new Exception(json.optString("message", getString(R.string.admin_blanko_gagal)));
                }
                List<AdminBlankoItem> hasil = new ArrayList<>();
                JSONArray data = json.optJSONArray("data");
                if (data != null) {
                    for (int i = 0; i < data.length(); i++) {
                        JSONObject row = data.optJSONObject(i);
                        if (row == null) continue;
                        hasil.add(new AdminBlankoItem(
                                row.optInt("id_blanko"),
                                row.optString("kode_formulir"),
                                row.optString("nama_formulir"),
                                row.optString("deskripsi"),
                                row.optString("ukuran_file", "-"),
                                row.optString("kategori_syarat", "Wajib"),
                                row.optString("file_url"),
                                row.optString("versi")));
                    }
                }
                runOnUiThread(() -> tampilkanHasil(hasil));
            } catch (Exception e) {
                runOnUiThread(() -> tampilkanError(e.getMessage()));
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    private void tampilkanHasil(List<AdminBlankoItem> hasil) {
        semua.clear();
        semua.addAll(hasil);
        findViewById(R.id.layout_loading_blanko).setVisibility(View.GONE);
        findViewById(R.id.layout_error_blanko).setVisibility(View.GONE);
        findViewById(R.id.layout_empty_blanko).setVisibility(View.GONE);
        findViewById(R.id.rv_blanko_admin).setVisibility(View.VISIBLE);
        ((TextView) findViewById(R.id.tv_jumlah_blanko)).setText(
                getString(R.string.admin_blanko_jumlah, semua.size()));
        siapkanFilterKategori();
        terapkanFilter();
    }

    private void siapkanFilterKategori() {
        ChipGroup group = findViewById(R.id.chip_group_blanko);
        String selected = filterKategori;
        group.removeAllViews();
        LinkedHashSet<String> kategori = new LinkedHashSet<>();
        for (AdminBlankoItem item : semua) {
            if (item.getKategori() != null && !item.getKategori().trim().isEmpty()) {
                kategori.add(item.getKategori().trim());
            }
        }
        TambahChip(group, null, getString(R.string.admin_blanko_filter_semua),
                selected == null);
        for (String value : kategori) {
            TambahChip(group, value, value, value.equals(selected));
        }
    }

    private void TambahChip(ChipGroup group, String value, String label, boolean checked) {
        Chip chip = new Chip(this);
        chip.setText(label);
        chip.setCheckable(true);
        chip.setChecked(checked);
        chip.setMinimumHeight((int) (44 * getResources().getDisplayMetrics().density));
        chip.setOnCheckedChangeListener((button, isChecked) -> {
            if (isChecked) {
                filterKategori = value;
                terapkanFilter();
            }
        });
        group.addView(chip);
    }

    private void terapkanFilter() {
        String query = ((EditText) findViewById(R.id.et_cari_blanko)).getText()
                .toString().trim().toLowerCase(Locale.ROOT);
        List<AdminBlankoItem> hasil = new ArrayList<>();
        for (AdminBlankoItem item : semua) {
            boolean cocokKategori = filterKategori == null
                    || filterKategori.equalsIgnoreCase(item.getKategori());
            boolean cocokCari = query.isEmpty()
                    || item.getNama().toLowerCase(Locale.ROOT).contains(query)
                    || item.getKode().toLowerCase(Locale.ROOT).contains(query);
            if (cocokKategori && cocokCari) hasil.add(item);
        }
        adapter.submitList(hasil);
        boolean kosong = hasil.isEmpty();
        findViewById(R.id.layout_empty_blanko).setVisibility(kosong ? View.VISIBLE : View.GONE);
        findViewById(R.id.rv_blanko_admin).setVisibility(kosong ? View.GONE : View.VISIBLE);
    }

    private void bukaForm(AdminBlankoItem item) {
        View form = LayoutInflater.from(this).inflate(R.layout.dialog_admin_blanko, null);
        TextView title = form.findViewById(R.id.tv_form_blanko_title);
        EditText kode = form.findViewById(R.id.et_kode_blanko);
        EditText nama = form.findViewById(R.id.et_nama_blanko);
        EditText deskripsi = form.findViewById(R.id.et_deskripsi_blanko);
        EditText kategori = form.findViewById(R.id.et_kategori_blanko);
        pdfStatusView = form.findViewById(R.id.tv_file_blanko);
        MaterialButton pilih = form.findViewById(R.id.btn_pilih_pdf_blanko);
        MaterialButton batal = form.findViewById(R.id.btn_batal_form_blanko);
        MaterialButton simpan = form.findViewById(R.id.btn_simpan_blanko);
        View progress = form.findViewById(R.id.progress_simpan_blanko);
        pdfBase64 = null;
        pdfNama = null;

        if (item != null) {
            title.setText(R.string.admin_blanko_edit_judul);
            kode.setText(item.getKode());
            nama.setText(item.getNama());
            deskripsi.setText(item.getDeskripsi());
            kategori.setText(item.getKategori());
            pdfStatusView.setText(item.getFilePdf().trim().isEmpty()
                    ? getString(R.string.admin_blanko_file_belum)
                    : item.getFilePdf());
        }

        BottomSheetDialog dialog = new BottomSheetDialog(this);
        dialog.setContentView(form);
        dialog.setCancelable(false);
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnShowListener(ignored ->
                dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED));
        form.findViewById(R.id.btn_tutup_form_blanko).setOnClickListener(v -> dialog.dismiss());
        batal.setOnClickListener(v -> dialog.dismiss());
        pilih.setOnClickListener(v -> pilihPdf.launch("application/pdf"));
        simpan.setOnClickListener(v -> {
            String kodeValue = kode.getText().toString().trim();
            String namaValue = nama.getText().toString().trim();
            if (kodeValue.isEmpty() || namaValue.isEmpty()
                    || (item == null && pdfBase64 == null)) {
                Toast.makeText(this, R.string.admin_blanko_validasi, Toast.LENGTH_LONG).show();
                return;
            }
            JSONObject body = new JSONObject();
            try {
                if (item != null) body.put("id_blanko", item.getId());
                body.put("kode_formulir", kodeValue);
                body.put("nama_formulir", namaValue);
                body.put("deskripsi", deskripsi.getText().toString().trim());
                body.put("kategori_syarat", kategori.getText().toString().trim());
                if (pdfBase64 != null) {
                    body.put("pdf_base64", pdfBase64);
                    body.put("pdf_nama", pdfNama);
                }
            } catch (Exception e) {
                Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                return;
            }
            simpan.setEnabled(false);
            progress.setVisibility(View.VISIBLE);
            String endpoint = item == null
                    ? ApiConfig.ADMIN_CREATE_BLANKO
                    : ApiConfig.ADMIN_UPDATE_BLANKO;
            kirimBlanko(endpoint, body, success -> runOnUiThread(() -> {
                progress.setVisibility(View.GONE);
                simpan.setEnabled(true);
                if (success) {
                    dialog.dismiss();
                    muatBlanko();
                }
            }));
        });
        dialog.show();
    }

    private void updatePdfStatus(String nama) {
        runOnUiThread(() -> {
            if (pdfStatusView != null) pdfStatusView.setText(nama);
        });
    }

    private interface KirimCallback { void selesai(boolean success); }

    private void kirimBlanko(String endpoint, JSONObject body, KirimCallback callback) {
        executor.execute(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(endpoint).openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(20000);
                connection.setReadTimeout(20000);
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                connection.setRequestProperty("Accept", "application/json");
                connection.setRequestProperty("Authorization", "Bearer " + sessionManager.getToken());
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
                int code = connection.getResponseCode();
                String response = bacaRespons(connection, code >= 400);
                JSONObject json = new JSONObject(response);
                if (code == 401) { runOnUiThread(this::kelolaSesiTidakValid); callback.selesai(false); return; }
                if (code == 403) {
                    runOnUiThread(() -> Toast.makeText(this,
                            json.optString("message", getString(R.string.admin_akses_ditolak)),
                            Toast.LENGTH_LONG).show());
                    callback.selesai(false);
                    return;
                }
                if (code < 200 || code >= 300 || !json.optBoolean("success", false)) {
                    throw new Exception(json.optString("message", "Operasi blanko gagal."));
                }
                runOnUiThread(() -> Toast.makeText(this,
                        json.optString("message"), Toast.LENGTH_SHORT).show());
                callback.selesai(true);
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this,
                        e.getMessage() != null ? e.getMessage() : "Operasi blanko gagal.",
                        Toast.LENGTH_LONG).show());
                callback.selesai(false);
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    private void konfirmasiHapus(AdminBlankoItem item) {
        View dialogView = LayoutInflater.from(this)
                .inflate(R.layout.dialog_confirm_delete_blanko, null);
        TextView pesan = dialogView.findViewById(R.id.tv_confirm_blanko_pesan);
        TextView detail = dialogView.findViewById(R.id.tv_confirm_blanko_detail);
        MaterialButton hapus = dialogView.findViewById(R.id.btn_confirm_hapus_blanko);
        MaterialButton batal = dialogView.findViewById(R.id.btn_confirm_batal_blanko);
        pesan.setText(getString(R.string.admin_blanko_hapus_pesan, item.getKode()));
        detail.setText(item.getNama());

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .setCancelable(false)
                .create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
        batal.setOnClickListener(v -> dialog.dismiss());
        hapus.setOnClickListener(v -> {
            hapus.setEnabled(false);
            executor.execute(() -> {
                HttpURLConnection connection = null;
                try {
                    connection = (HttpURLConnection) new URL(ApiConfig.ADMIN_DELETE_BLANKO).openConnection();
                    connection.setRequestMethod("POST");
                    connection.setConnectTimeout(15000);
                    connection.setReadTimeout(15000);
                    connection.setDoOutput(true);
                    connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                    connection.setRequestProperty("Authorization", "Bearer " + sessionManager.getToken());
                    JSONObject body = new JSONObject();
                    body.put("id_blanko", item.getId());
                    try (OutputStream output = connection.getOutputStream()) {
                        output.write(body.toString().getBytes(StandardCharsets.UTF_8));
                    }
                    int code = connection.getResponseCode();
                    String response = bacaRespons(connection, code >= 400);
                    JSONObject json = new JSONObject(response);
                    if (code == 401) { runOnUiThread(this::kelolaSesiTidakValid); return; }
                    if (code < 200 || code >= 300 || !json.optBoolean("success", false)) {
                        throw new Exception(json.optString("message", "Blanko gagal dihapus."));
                    }
                    runOnUiThread(() -> {
                        dialog.dismiss();
                        Toast.makeText(this, json.optString("message"),
                                Toast.LENGTH_SHORT).show();
                        muatBlanko();
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> {
                        hapus.setEnabled(true);
                        Toast.makeText(this,
                                e.getMessage() != null ? e.getMessage() : "Blanko gagal dihapus.",
                                Toast.LENGTH_LONG).show();
                    });
                } finally {
                    if (connection != null) connection.disconnect();
                }
            });
        });
        dialog.show();
    }

    private void tampilkanLoading() {
        findViewById(R.id.layout_loading_blanko).setVisibility(View.VISIBLE);
        findViewById(R.id.layout_error_blanko).setVisibility(View.GONE);
        findViewById(R.id.layout_empty_blanko).setVisibility(View.GONE);
        findViewById(R.id.rv_blanko_admin).setVisibility(View.GONE);
    }

    private void tampilkanError(String message) {
        findViewById(R.id.layout_loading_blanko).setVisibility(View.GONE);
        findViewById(R.id.layout_error_blanko).setVisibility(View.VISIBLE);
        findViewById(R.id.rv_blanko_admin).setVisibility(View.GONE);
        ((TextView) findViewById(R.id.tv_error_blanko)).setText(
                message != null ? message : getString(R.string.admin_blanko_gagal));
    }

    private void tampilkanAksesDitolak(String message) {
        tampilkanError(message);
    }

    private void kelolaSesiTidakValid() {
        sessionManager.clearSession();
        Intent intent = new Intent(this, AdminLoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private String bacaRespons(HttpURLConnection connection, boolean errorStream) throws Exception {
        BufferedReader reader = new BufferedReader(new InputStreamReader(
                errorStream ? connection.getErrorStream() : connection.getInputStream(),
                StandardCharsets.UTF_8));
        StringBuilder response = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) response.append(line);
        reader.close();
        return response.toString();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
