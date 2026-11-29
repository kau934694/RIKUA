package com.example.rikua;

import java.io.Serializable;

public class AdminBlankoItem implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int id;
    private final String kode;
    private final String nama;
    private final String deskripsi;
    private final String ukuran;
    private final String kategori;
    private final String filePdf;
    private final String versi;

    public AdminBlankoItem(int id, String kode, String nama, String deskripsi,
                           String ukuran, String kategori, String filePdf, String versi) {
        this.id = id;
        this.kode = kode;
        this.nama = nama;
        this.deskripsi = deskripsi;
        this.ukuran = ukuran;
        this.kategori = kategori;
        this.filePdf = filePdf;
        this.versi = versi;
    }

    public int getId() { return id; }
    public String getKode() { return kode; }
    public String getNama() { return nama; }
    public String getDeskripsi() { return deskripsi; }
    public String getUkuran() { return ukuran; }
    public String getKategori() { return kategori; }
    public String getFilePdf() { return filePdf; }
    public String getVersi() { return versi; }
}
