package com.example.rikua;

import android.content.Intent;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;

public class AdminBlankoAdapter extends RecyclerView.Adapter<AdminBlankoAdapter.ViewHolder> {
    interface ActionListener {
        void onEdit(AdminBlankoItem item);
        void onDelete(AdminBlankoItem item);
    }

    private final List<AdminBlankoItem> items = new ArrayList<>();
    private final ActionListener listener;

    AdminBlankoAdapter(ActionListener listener) {
        this.listener = listener;
    }

    void submitList(List<AdminBlankoItem> data) {
        items.clear();
        if (data != null) items.addAll(data);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_admin_blanko, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final TextView kode;
        private final TextView nama;
        private final TextView deskripsi;
        private final TextView metadata;
        private final MaterialButton preview;
        private final MaterialButton edit;
        private final MaterialButton delete;

        ViewHolder(@NonNull View view) {
            super(view);
            kode = view.findViewById(R.id.tv_admin_blanko_kode);
            nama = view.findViewById(R.id.tv_admin_blanko_nama);
            deskripsi = view.findViewById(R.id.tv_admin_blanko_deskripsi);
            metadata = view.findViewById(R.id.tv_admin_blanko_metadata);
            preview = view.findViewById(R.id.btn_preview_blanko);
            edit = view.findViewById(R.id.btn_edit_blanko);
            delete = view.findViewById(R.id.btn_hapus_blanko);
        }

        void bind(AdminBlankoItem item) {
            kode.setText(item.getKode());
            nama.setText(item.getNama());
            deskripsi.setText(item.getDeskripsi());
            String versi = item.getVersi().trim();
            metadata.setText((versi.isEmpty() ? "Versi tidak dicatat" : "Versi " + versi)
                    + "  |  " + item.getUkuran());
            preview.setEnabled(!item.getFilePdf().trim().isEmpty());
            preview.setOnClickListener(v -> {
                if (item.getFilePdf().trim().isEmpty()) return;
                Intent intent = new Intent(Intent.ACTION_VIEW,
                        Uri.parse(item.getFilePdf()));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                v.getContext().startActivity(intent);
            });
            edit.setOnClickListener(v -> listener.onEdit(item));
            delete.setOnClickListener(v -> listener.onDelete(item));
        }
    }
}
