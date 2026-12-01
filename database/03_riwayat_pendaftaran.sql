CREATE TABLE IF NOT EXISTS `trx_riwayat_pendaftaran` (
  `id_riwayat` bigint unsigned NOT NULL AUTO_INCREMENT,
  `id_pendaftaran` int NOT NULL,
  `id_dokumen` int DEFAULT NULL,
  `id_admin` int unsigned DEFAULT NULL,
  `aktor` enum('admin','pemohon','sistem') NOT NULL,
  `nama_aktor` varchar(150) NOT NULL,
  `aksi` varchar(40) NOT NULL,
  `status_pendaftaran_sebelum` varchar(20) DEFAULT NULL,
  `status_pendaftaran_sesudah` varchar(20) DEFAULT NULL,
  `status_dokumen_sebelum` varchar(30) DEFAULT NULL,
  `status_dokumen_sesudah` varchar(30) DEFAULT NULL,
  `catatan` text,
  `terjadi_pada` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id_riwayat`),
  KEY `idx_riwayat_pendaftaran_waktu`
    (`id_pendaftaran`, `terjadi_pada`, `id_riwayat`),
  KEY `idx_riwayat_dokumen` (`id_dokumen`),
  KEY `idx_riwayat_admin` (`id_admin`),
  CONSTRAINT `fk_riwayat_pendaftaran`
    FOREIGN KEY (`id_pendaftaran`)
    REFERENCES `trx_pendaftaran_nikah` (`id_pendaftaran`)
    ON DELETE CASCADE,
  CONSTRAINT `fk_riwayat_dokumen`
    FOREIGN KEY (`id_dokumen`)
    REFERENCES `trx_dokumen_pendaftaran` (`id_dokumen`)
    ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
