
package com.example.rikua;

public final class ApiConfig {

    private ApiConfig() {
        // Mencegah pembuatan objek
    }

    public static final String BASE_URL =
            "http://10.144.119.251/RIKUA_auth_backend/";

    public static final String GOOGLE_LOGIN =
            BASE_URL + "auth/google_login.php";
            public static final String GOOGLE_WEB_CLIENT_ID =
        "1074875207002-q9mghcmk7eejovqam50289rk9hmsqk79.apps.googleusercontent.com";

        public static final String ADMIN_LOGIN =
        BASE_URL + "auth/admin_login.php";

    // Ringkasan kerja petugas: jumlah, antrean berkas, dan kuota akad.
    public static final String ADMIN_DASHBOARD =
            BASE_URL + "admin_dashboard.php";

    public static final String ADMIN_PENDAFTARAN =
            BASE_URL + "admin_pendaftaran.php";
    public static final String ADMIN_PENDAFTARAN_DETAIL =
            BASE_URL + "admin_pendaftaran_detail.php";
    public static final String ADMIN_PENDAFTARAN_AKSI =
            BASE_URL + "admin_pendaftaran_aksi.php";
    public static final String ADMIN_PENDAFTARAN_FILE =
            BASE_URL + "admin_pendaftaran_file.php";
    public static final String ADMIN_PENDAFTARAN_PDF =
            BASE_URL + "admin_pendaftaran_pdf.php";

    public static final String ADMIN_GET_SARANA =
            BASE_URL + "admin_get_sarana.php";
    public static final String ADMIN_CREATE_SARANA =
            BASE_URL + "admin_create_sarana.php";
    public static final String ADMIN_UPDATE_SARANA =
            BASE_URL + "admin_update_sarana.php";
    public static final String ADMIN_DELETE_SARANA =
            BASE_URL + "admin_delete_sarana.php";
    public static final String ADMIN_GET_BLANKO =
            BASE_URL + "admin_get_blanko.php";
    public static final String ADMIN_CREATE_BLANKO =
            BASE_URL + "admin_create_blanko.php";
    public static final String ADMIN_UPDATE_BLANKO =
            BASE_URL + "admin_update_blanko.php";
    public static final String ADMIN_DELETE_BLANKO =
            BASE_URL + "admin_delete_blanko.php";

    public static final String ADMIN_GET_PROFILE =
            BASE_URL + "admin_get_profile.php";
    public static final String ADMIN_UPDATE_PROFILE =
            BASE_URL + "admin_update_profile.php";
    public static final String ADMIN_UPLOAD_PROFILE_PHOTO =
            BASE_URL + "admin_upload_profile_photo.php";
    public static final String ADMIN_CHANGE_PASSWORD =
            BASE_URL + "admin_change_password.php";
    public static final String ADMIN_LOGOUT =
            BASE_URL + "auth/admin_logout.php";

    // Portal SIMKAH tempat petugas melakukan input resmi.
    public static final String URL_SIMKAH_PETUGAS =
            "https://simkah4.kemenag.go.id/";
}
