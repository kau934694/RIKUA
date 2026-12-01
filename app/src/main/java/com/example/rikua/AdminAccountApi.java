package com.example.rikua;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class AdminAccountApi {
    private static final int MAX_PHOTO_BYTES = 5 * 1024 * 1024;
    private static final int CONNECT_TIMEOUT_MS = 15000;
    private static final int READ_TIMEOUT_MS = 20000;

    private AdminAccountApi() {
    }

    public static JSONObject getProfile(String token) throws ApiException {
        JSONObject root = sendJson(ApiConfig.ADMIN_GET_PROFILE, "GET", token, null);
        JSONObject profile = root.optJSONObject("profile");
        if (profile == null) {
            throw new ApiException("Respons profil dari server tidak valid.", 200);
        }
        return profile;
    }

    public static void updateProfile(
            String token,
            String name,
            String username,
            String email
    ) throws ApiException {
        JSONObject body = new JSONObject();
        try {
            body.put("nama_lengkap", name);
            body.put("username", username);
            body.put("email", email);
        } catch (JSONException e) {
            throw new ApiException("Data profil tidak dapat disiapkan.", -1, e);
        }
        sendJson(ApiConfig.ADMIN_UPDATE_PROFILE, "POST", token, body);
    }

    public static JSONObject changePassword(
            String token,
            String currentPassword,
            String newPassword,
            String confirmation
    ) throws ApiException {
        JSONObject body = new JSONObject();
        try {
            body.put("password_lama", currentPassword);
            body.put("password_baru", newPassword);
            body.put("konfirmasi_password", confirmation);
        } catch (JSONException e) {
            throw new ApiException("Data password tidak dapat disiapkan.", -1, e);
        }
        return sendJson(ApiConfig.ADMIN_CHANGE_PASSWORD, "POST", token, body);
    }

    public static JSONObject uploadPhoto(
            Context context,
            String token,
            Uri photoUri
    ) throws ApiException {
        byte[] photo = readPhoto(context.getContentResolver(), photoUri);
        String mimeType = context.getContentResolver().getType(photoUri);
        if (mimeType == null || !mimeType.matches("image/(jpeg|png|webp)")) {
            mimeType = "application/octet-stream";
        }

        String boundary = "RikuaAccount" + Long.toHexString(System.nanoTime());
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(ApiConfig.ADMIN_UPLOAD_PROFILE_PHOTO)
                    .openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setDoOutput(true);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + token);
            connection.setRequestProperty(
                    "Content-Type", "multipart/form-data; boundary=" + boundary);

            try (OutputStream output = connection.getOutputStream()) {
                writeAscii(output, "--" + boundary + "\r\n");
                writeAscii(output, "Content-Disposition: form-data; name=\"photo\"; filename=\"photo\"\r\n");
                writeAscii(output, "Content-Type: " + mimeType + "\r\n\r\n");
                output.write(photo);
                writeAscii(output, "\r\n--" + boundary + "--\r\n");
            }

            return readResponse(connection);
        } catch (IOException e) {
            throw new ApiException("Tidak dapat mengunggah foto. Periksa koneksi internet.", -1, e);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    public static void logout(String token) throws ApiException {
        sendJson(ApiConfig.ADMIN_LOGOUT, "POST", token, new JSONObject());
    }

    private static JSONObject sendJson(
            String endpoint,
            String method,
            String token,
            JSONObject body
    ) throws ApiException {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod(method);
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + token);
            if (body != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty(
                        "Content-Type", "application/json; charset=UTF-8");
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
            }
            return readResponse(connection);
        } catch (IOException e) {
            throw new ApiException("Tidak dapat terhubung ke server.", -1, e);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static JSONObject readResponse(HttpURLConnection connection)
            throws ApiException {
        int status;
        try {
            status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 400
                    ? connection.getInputStream() : connection.getErrorStream();
            StringBuilder response = new StringBuilder();
            if (stream != null) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        response.append(line);
                    }
                }
            }

            JSONObject root;
            try {
                root = new JSONObject(response.toString());
            } catch (JSONException e) {
                throw new ApiException("Server mengirim respons yang tidak valid.", status, e);
            }
            if (status == HttpURLConnection.HTTP_UNAUTHORIZED) {
                throw new ApiException(
                        root.optString("message", "Sesi admin tidak lagi valid."), status);
            }
            if (status == HttpURLConnection.HTTP_FORBIDDEN) {
                throw new ApiException(
                        root.optString("message", "Akses admin ditolak."), status);
            }
            if (status < 200 || status >= 300 || !root.optBoolean("success", false)) {
                throw new ApiException(
                        root.optString("message", "Permintaan akun gagal diproses."), status);
            }
            return root;
        } catch (IOException e) {
            throw new ApiException("Gagal membaca respons server.", -1, e);
        }
    }

    private static byte[] readPhoto(ContentResolver resolver, Uri photoUri)
            throws ApiException {
        try (InputStream input = resolver.openInputStream(photoUri);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (input == null) {
                throw new ApiException("Foto yang dipilih tidak dapat dibaca.", -1);
            }
            byte[] buffer = new byte[8192];
            int total = 0;
            int read;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > MAX_PHOTO_BYTES) {
                    throw new ApiException("Ukuran foto maksimal 5 MB.", 413);
                }
                output.write(buffer, 0, read);
            }
            if (total == 0) {
                throw new ApiException("Foto yang dipilih kosong.", 422);
            }
            return output.toByteArray();
        } catch (IOException e) {
            throw new ApiException("Foto yang dipilih tidak dapat dibaca.", -1, e);
        }
    }

    private static void writeAscii(OutputStream output, String value) throws IOException {
        output.write(value.getBytes(StandardCharsets.US_ASCII));
    }

    public static final class ApiException extends Exception {
        private final int statusCode;

        ApiException(String message, int statusCode) {
            super(message);
            this.statusCode = statusCode;
        }

        ApiException(String message, int statusCode, Throwable cause) {
            super(message, cause);
            this.statusCode = statusCode;
        }

        public int getStatusCode() {
            return statusCode;
        }
    }
}
