package com.example.rikua;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class AdminJadwalAdapter
        extends RecyclerView.Adapter<AdminJadwalAdapter.JadwalViewHolder> {

    interface OnDetailClickListener {
        void onDetailClick(AdminPendaftaranItem item);
    }

    private final List<AdminPendaftaranItem> items = new ArrayList<>();
    private final OnDetailClickListener listener;
    private final Locale localeId = Locale.forLanguageTag("id-ID");

    AdminJadwalAdapter(OnDetailClickListener listener) {
        this.listener = listener;
    }

    void submitList(List<AdminPendaftaranItem> data) {
        items.clear();
        if (data != null) {
            items.addAll(data);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public JadwalViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_admin_jadwal_ringkas, parent, false);
        return new JadwalViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull JadwalViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    final class JadwalViewHolder extends RecyclerView.ViewHolder {
        private final TextView tiket;
        private final TextView status;
        private final TextView pasangan;
        private final TextView waktu;
        private final TextView lokasi;
        private final MaterialButton detail;

        JadwalViewHolder(@NonNull View itemView) {
            super(itemView);
            tiket = itemView.findViewById(R.id.tv_jadwal_tiket);
            status = itemView.findViewById(R.id.tv_jadwal_status);
            pasangan = itemView.findViewById(R.id.tv_jadwal_pasangan);
            waktu = itemView.findViewById(R.id.tv_jadwal_waktu);
            lokasi = itemView.findViewById(R.id.tv_jadwal_lokasi);
            detail = itemView.findViewById(R.id.btn_jadwal_detail);
        }

        void bind(AdminPendaftaranItem item) {
            tiket.setText(item.getKodeTiket());
            status.setText(item.getStatusLabel());
            String suami = tampilkan(item.getNamaSuami());
            String istri = tampilkan(item.getNamaIstri());
            pasangan.setText(itemView.getContext().getString(
                    R.string.admin_jadwal_pasangan, suami, istri));
            String tanggal = item.formatTanggalAkad(localeId);
            String jam = item.formatWaktuAkad(localeId);
            waktu.setText(jam.isEmpty()
                    ? tanggal
                    : itemView.getContext().getString(
                            R.string.admin_jadwal_tanggal_waktu, tanggal, jam));
            lokasi.setText(tampilkan(item.getLokasiAkad()));
            detail.setOnClickListener(v -> listener.onDetailClick(item));
        }

        private String tampilkan(String value) {
            return value == null || value.trim().isEmpty()
                    ? itemView.getContext().getString(
                            R.string.admin_pendaftaran_belum_tersedia)
                    : value.trim();
        }
    }
}
