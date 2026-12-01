package com.example.rikua;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.example.rikua.databinding.ActivityAdminAccountBinding;
import com.example.rikua.databinding.DialogAdminChangePasswordBinding;
import com.example.rikua.databinding.DialogAdminEditProfileBinding;
import com.example.rikua.databinding.DialogAdminNotificationsBinding;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputLayout;

import org.json.JSONObject;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminAccountActivity extends AppCompatActivity {
    private static final String PREFERENCES_NAME = "rikua_admin_account_preferences";
    private static final String KEY_NOTIFICATIONS_ENABLED = "notifications_enabled";

    private ActivityAdminAccountBinding binding;
    private SessionManager sessionManager;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private ActivityResultLauncher<String> photoPicker;
    private JSONObject profile;
    private Uri selectedPhoto;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);
        if (!isAdminSessionValid()) {
            return;
        }

        binding = ActivityAdminAccountBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        photoPicker = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null && binding != null) {
                        selectedPhoto = uri;
                        showPhotoPreview(uri);
                    }
                });

        binding.toolbarAccount.setNavigationOnClickListener(v -> finish());
        binding.btnAccountRetry.setOnClickListener(v -> loadProfile());
        binding.btnAccountEmptyRetry.setOnClickListener(v -> loadProfile());
        binding.btnAccountChoosePhoto.setOnClickListener(v -> photoPicker.launch("image/*"));
        binding.btnAccountUploadPhoto.setOnClickListener(v -> uploadSelectedPhoto());
        binding.rowAccountProfile.setOnClickListener(v -> showEditProfileDialog());
        binding.rowAccountPassword.setOnClickListener(v -> showChangePasswordDialog());
        binding.rowAccountNotifications.setOnClickListener(v -> showNotificationsDialog());
        binding.rowAccountAbout.setOnClickListener(v -> showAboutDialog());
        binding.btnAccountLogout.setOnClickListener(v -> confirmLogout());
        setupActionRow(
                binding.rowAccountProfile, R.drawable.ic_person,
                R.string.admin_account_edit_profile, R.string.admin_account_edit_subtitle);
        setupActionRow(
                binding.rowAccountPassword, R.drawable.ic_lock,
                R.string.admin_account_change_password, R.string.admin_account_password_subtitle);
        setupActionRow(
                binding.rowAccountNotifications, R.drawable.ic_admin_bell,
                R.string.admin_account_notifications, R.string.admin_account_notifications_subtitle);
        setupActionRow(
                binding.rowAccountAbout, R.drawable.ic_info,
                R.string.admin_account_about, R.string.admin_account_about_subtitle);
        setupNavigation();
        loadProfile();
    }

    private boolean isAdminSessionValid() {
        String role = sessionManager.getRole();
        if (sessionManager.isSessionValid()
                && role != null
                && "admin".equalsIgnoreCase(role.trim())) {
            return true;
        }

        sessionManager.clearSession();
        Toast.makeText(this, R.string.admin_akun_ditolak, Toast.LENGTH_SHORT).show();
        openLogin();
        return false;
    }

    private void setupActionRow(
            MaterialCardView row,
            int iconResource,
            int titleResource,
            int subtitleResource
    ) {
        ImageView icon = row.findViewById(R.id.ivActionIcon);
        TextView title = row.findViewById(R.id.tvActionTitle);
        TextView subtitle = row.findViewById(R.id.tvActionSubtitle);
        icon.setImageResource(iconResource);
        title.setText(titleResource);
        subtitle.setText(subtitleResource);
    }

    private void setupNavigation() {
        binding.bottomNavAdmin.setSelectedItemId(R.id.menu_admin_akun);
        binding.bottomNavAdmin.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.menu_admin_akun) {
                return true;
            }

            Class<?> destination;
            if (id == R.id.menu_admin_dasbor) {
                destination = AdminDashboardActivity.class;
            } else if (id == R.id.menu_admin_pendaftaran) {
                destination = AdminPendaftaranActivity.class;
            } else if (id == R.id.menu_admin_sarana) {
                destination = AdminSaranaActivity.class;
            } else if (id == R.id.menu_admin_blanko) {
                destination = AdminBlankoActivity.class;
            } else {
                return false;
            }

            startActivity(new Intent(this, destination)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
            finish();
            return true;
        });
    }

    private void loadProfile() {
        showLoading();
        executor.execute(() -> {
            try {
                JSONObject loadedProfile = AdminAccountApi.getProfile(sessionManager.getToken());
                runOnUiThread(() -> {
                    if (!isScreenAvailable()) {
                        return;
                    }
                    profile = loadedProfile;
                    if (isProfileEmpty(loadedProfile)) {
                        showEmpty();
                        return;
                    }
                    updateSessionProfile(loadedProfile);
                    renderProfile(loadedProfile);
                    showContent();
                });
            } catch (AdminAccountApi.ApiException e) {
                runOnUiThread(() -> {
                    if (!isScreenAvailable()) {
                        return;
                    }
                    if (e.getStatusCode() == 401) {
                        expireSession();
                    } else {
                        showError(e.getMessage());
                    }
                });
            }
        });
    }

    private boolean isProfileEmpty(JSONObject loadedProfile) {
        return loadedProfile.optString("nama_lengkap").trim().isEmpty()
                && loadedProfile.optString("username").trim().isEmpty()
                && loadedProfile.optString("email").trim().isEmpty();
    }

    private void updateSessionProfile(JSONObject loadedProfile) {
        String adminId = loadedProfile.optString("id", sessionManager.getUserId());
        String name = loadedProfile.optString("nama_lengkap");
        String email = loadedProfile.optString("email");
        sessionManager.saveSession(
                sessionManager.getToken(),
                adminId,
                name,
                email,
                "admin",
                sessionManager.getExpiresAt());
    }

    private void renderProfile(JSONObject data) {
        String name = data.optString("nama_lengkap").trim();
        String username = data.optString("username").trim();
        String email = data.optString("email").trim();
        if (TextUtils.isEmpty(name)) {
            name = getString(R.string.admin_nama_tidak_tersedia);
        }

        binding.tvAccountName.setText(name);
        binding.tvAccountUsername.setText(
                TextUtils.isEmpty(username) ? getString(R.string.admin_account_username_missing)
                        : "@" + username);
        binding.tvAccountEmail.setText(
                TextUtils.isEmpty(email) ? getString(R.string.admin_email_tidak_tersedia) : email);
        binding.tvAccountInitials.setText(initials(name));
        binding.ivAccountPhoto.setContentDescription(
                getString(R.string.admin_account_photo_description_named, name));

        String status = data.optString("status").trim();
        binding.tvAccountStatus.setText(getString(
                R.string.admin_account_role_status,
                TextUtils.isEmpty(status) ? getString(R.string.admin_account_status_unknown) : status));

        String photoPath = data.optString("foto_url").trim();
        if (!TextUtils.isEmpty(photoPath) && !"null".equalsIgnoreCase(photoPath)) {
            String photoUrl = ApiConfig.BASE_URL + photoPath.replaceFirst("^/+", "");
            binding.tvAccountInitials.setVisibility(View.VISIBLE);
            Glide.with(this)
                    .load(photoUrl)
                    .circleCrop()
                    .placeholder(R.drawable.bg_admin_account_avatar)
                    .error(R.drawable.bg_admin_account_avatar)
                    .listener(new RequestListener<Drawable>() {
                        @Override
                        public boolean onLoadFailed(
                                GlideException e,
                                Object model,
                                Target<Drawable> target,
                                boolean isFirstResource
                        ) {
                            if (isScreenAvailable()) {
                                binding.tvAccountInitials.setVisibility(View.VISIBLE);
                            }
                            return false;
                        }

                        @Override
                        public boolean onResourceReady(
                                Drawable resource,
                                Object model,
                                Target<Drawable> target,
                                DataSource dataSource,
                                boolean isFirstResource
                        ) {
                            if (isScreenAvailable()) {
                                binding.tvAccountInitials.setVisibility(View.GONE);
                            }
                            return false;
                        }
                    })
                    .into(binding.ivAccountPhoto);
        } else {
            Glide.with(this).clear(binding.ivAccountPhoto);
            binding.ivAccountPhoto.setImageDrawable(null);
            binding.tvAccountInitials.setVisibility(View.VISIBLE);
        }
    }

    private String initials(String value) {
        if (TextUtils.isEmpty(value)) {
            return "?";
        }
        String[] parts = value.trim().split("\\s+");
        StringBuilder result = new StringBuilder();
        for (String part : parts) {
            if (!part.isEmpty()) {
                result.append(Character.toUpperCase(part.charAt(0)));
                if (result.length() == 2) {
                    break;
                }
            }
        }
        return result.toString();
    }

    private void showLoading() {
        binding.layoutAccountLoading.setVisibility(View.VISIBLE);
        binding.layoutAccountError.setVisibility(View.GONE);
        binding.layoutAccountEmpty.setVisibility(View.GONE);
        binding.layoutAccountContent.setVisibility(View.GONE);
    }

    private void showError(String message) {
        binding.layoutAccountLoading.setVisibility(View.GONE);
        binding.layoutAccountEmpty.setVisibility(View.GONE);
        binding.layoutAccountContent.setVisibility(View.GONE);
        binding.layoutAccountError.setVisibility(View.VISIBLE);
        binding.tvAccountError.setText(
                TextUtils.isEmpty(message) ? getString(R.string.admin_account_error) : message);
    }

    private void showEmpty() {
        binding.layoutAccountLoading.setVisibility(View.GONE);
        binding.layoutAccountError.setVisibility(View.GONE);
        binding.layoutAccountContent.setVisibility(View.GONE);
        binding.layoutAccountEmpty.setVisibility(View.VISIBLE);
    }

    private void showContent() {
        binding.layoutAccountLoading.setVisibility(View.GONE);
        binding.layoutAccountError.setVisibility(View.GONE);
        binding.layoutAccountEmpty.setVisibility(View.GONE);
        binding.layoutAccountContent.setVisibility(View.VISIBLE);
    }

    private void showPhotoPreview(Uri photoUri) {
        binding.tvAccountInitials.setVisibility(View.GONE);
        Glide.with(this)
                .load(photoUri)
                .circleCrop()
                .into(binding.ivAccountPhoto);
        binding.btnAccountUploadPhoto.setVisibility(View.VISIBLE);
        binding.tvAccountActionFeedback.setText(R.string.admin_account_photo_pending);
        binding.tvAccountActionFeedback.setTextColor(
                getColor(R.color.text_secondary));
        binding.tvAccountActionFeedback.setVisibility(View.VISIBLE);
    }

    private void showEditProfileDialog() {
        if (profile == null) {
            return;
        }
        DialogAdminEditProfileBinding dialogBinding = DialogAdminEditProfileBinding.inflate(
                getLayoutInflater());
        dialogBinding.etAccountName.setText(profile.optString("nama_lengkap"));
        dialogBinding.etAccountUsername.setText(profile.optString("username"));
        dialogBinding.etAccountEmail.setText(profile.optString("email"));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.admin_account_edit_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.admin_account_cancel, null)
                .setPositiveButton(R.string.admin_account_save, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> saveProfile(dialogBinding, dialog)));
        dialog.show();
    }

    private void saveProfile(
            DialogAdminEditProfileBinding fields,
            AlertDialog dialog
    ) {
        String name = text(fields.etAccountName.getText());
        String username = text(fields.etAccountUsername.getText());
        String email = text(fields.etAccountEmail.getText());
        clearErrors(fields.tilAccountName, fields.tilAccountUsername, fields.tilAccountEmail);

        boolean valid = true;
        if (!AdminProfileValidation.isValidName(name)) {
            fields.tilAccountName.setError(getString(R.string.admin_account_name_invalid));
            valid = false;
        }
        if (!AdminProfileValidation.isValidUsername(username)) {
            fields.tilAccountUsername.setError(getString(R.string.admin_account_username_invalid));
            valid = false;
        }
        if (!AdminProfileValidation.isValidEmail(email)) {
            fields.tilAccountEmail.setError(getString(R.string.admin_account_email_invalid));
            valid = false;
        }
        if (!valid) {
            return;
        }

        dialog.dismiss();
        runAccountAction(
                R.string.admin_account_saving_profile,
                R.string.admin_account_profile_saved,
                true,
                () -> AdminAccountApi.updateProfile(
                        sessionManager.getToken(), name, username, email));
    }

    private void showChangePasswordDialog() {
        DialogAdminChangePasswordBinding fields = DialogAdminChangePasswordBinding.inflate(
                getLayoutInflater());
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.admin_account_password_title)
                .setView(fields.getRoot())
                .setNegativeButton(R.string.admin_account_cancel, null)
                .setPositiveButton(R.string.admin_account_save, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> changePassword(fields, dialog)));
        dialog.show();
    }

    private void changePassword(
            DialogAdminChangePasswordBinding fields,
            AlertDialog dialog
    ) {
        String current = text(fields.etCurrentPassword.getText());
        String next = text(fields.etNewPassword.getText());
        String confirmation = text(fields.etConfirmPassword.getText());
        clearErrors(fields.tilCurrentPassword, fields.tilNewPassword, fields.tilConfirmPassword);

        boolean valid = true;
        if (current.isEmpty()) {
            fields.tilCurrentPassword.setError(
                    getString(R.string.admin_account_current_password_required));
            valid = false;
        }
        if (!AdminProfileValidation.isValidPassword(next)) {
            fields.tilNewPassword.setError(getString(R.string.admin_account_password_invalid));
            valid = false;
        }
        if (!next.equals(confirmation)) {
            fields.tilConfirmPassword.setError(getString(R.string.admin_account_password_mismatch));
            valid = false;
        }
        if (!valid) {
            return;
        }

        dialog.dismiss();
        runAccountAction(
                R.string.admin_account_saving_password,
                R.string.admin_account_password_saved,
                false,
                () -> AdminAccountApi.changePassword(
                        sessionManager.getToken(), current, next, confirmation));
    }

    private void showNotificationsDialog() {
        DialogAdminNotificationsBinding fields = DialogAdminNotificationsBinding.inflate(
                getLayoutInflater());
        SharedPreferences preferences = getSharedPreferences(
                PREFERENCES_NAME, MODE_PRIVATE);
        fields.switchAdminNotifications.setChecked(
                preferences.getBoolean(KEY_NOTIFICATIONS_ENABLED, false));
        updateNotificationText(fields);
        fields.switchAdminNotifications.setOnCheckedChangeListener((button, checked) -> {
            preferences.edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, checked).apply();
            updateNotificationText(fields);
        });

        new AlertDialog.Builder(this)
                .setTitle(R.string.admin_account_notifications_title)
                .setView(fields.getRoot())
                .setPositiveButton(R.string.admin_tutup, null)
                .show();
    }

    private void updateNotificationText(DialogAdminNotificationsBinding fields) {
        fields.tvAdminNotificationState.setText(fields.switchAdminNotifications.isChecked()
                ? R.string.admin_account_notifications_on
                : R.string.admin_account_notifications_off);
    }

    private void showAboutDialog() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.admin_account_about_title)
                .setMessage(getString(
                        R.string.admin_account_about_message,
                        getString(R.string.app_name),
                        BuildConfig.VERSION_NAME))
                .setPositiveButton(R.string.admin_tutup, null)
                .show();
    }

    private void uploadSelectedPhoto() {
        if (selectedPhoto == null) {
            binding.tvAccountActionFeedback.setText(R.string.admin_account_choose_photo_error);
            binding.tvAccountActionFeedback.setVisibility(View.VISIBLE);
            return;
        }

        Uri photoToUpload = selectedPhoto;
        runAccountAction(
                R.string.admin_account_uploading_photo,
                R.string.admin_account_photo_saved,
                true,
                () -> AdminAccountApi.uploadPhoto(
                        AdminAccountActivity.this, sessionManager.getToken(), photoToUpload),
                () -> {
                    selectedPhoto = null;
                    binding.btnAccountUploadPhoto.setVisibility(View.GONE);
                });
    }

    private void runAccountAction(
            int progressMessage,
            int successMessage,
            boolean reloadProfile,
            AccountOperation operation
    ) {
        runAccountAction(progressMessage, successMessage, reloadProfile, operation, () -> {
        });
    }

    private void runAccountAction(
            int progressMessage,
            int successMessage,
            boolean reloadProfile,
            AccountOperation operation,
            Runnable onSuccess
    ) {
        binding.tvAccountActionFeedback.setVisibility(View.GONE);
        binding.tvAccountActionFeedback.setTextColor(getColor(R.color.md3_error));
        setActionBusy(true, getString(progressMessage));
        executor.execute(() -> {
            try {
                operation.run();
                runOnUiThread(() -> {
                    if (!isScreenAvailable()) {
                        return;
                    }
                    setActionBusy(false, null);
                    onSuccess.run();
                    Toast.makeText(this, successMessage, Toast.LENGTH_SHORT).show();
                    if (reloadProfile) {
                        loadProfile();
                    }
                });
            } catch (AdminAccountApi.ApiException e) {
                runOnUiThread(() -> {
                    if (!isScreenAvailable()) {
                        return;
                    }
                    if (e.getStatusCode() == 401) {
                        expireSession();
                        return;
                    }
                    setActionBusy(false, null);
                    binding.tvAccountActionFeedback.setText(e.getMessage());
                    binding.tvAccountActionFeedback.setVisibility(View.VISIBLE);
                });
            }
        });
    }

    private void setActionBusy(boolean busy, String message) {
        binding.layoutAccountActionProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
        if (busy) {
            binding.tvAccountActionProgress.setText(message);
        }
        binding.btnAccountChoosePhoto.setEnabled(!busy);
        binding.btnAccountUploadPhoto.setEnabled(!busy);
        binding.rowAccountProfile.setEnabled(!busy);
        binding.rowAccountPassword.setEnabled(!busy);
        binding.rowAccountNotifications.setEnabled(!busy);
        binding.rowAccountAbout.setEnabled(!busy);
        binding.btnAccountLogout.setEnabled(!busy);
    }

    private void confirmLogout() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.admin_keluar_judul)
                .setMessage(R.string.admin_keluar_pesan)
                .setNegativeButton(R.string.admin_keluar_batal, null)
                .setPositiveButton(R.string.admin_keluar_konfirmasi,
                        (dialog, which) -> logoutFromServer())
                .show();
    }

    private void logoutFromServer() {
        setActionBusy(true, getString(R.string.admin_account_logging_out));
        executor.execute(() -> {
            try {
                AdminAccountApi.logout(sessionManager.getToken());
                runOnUiThread(() -> {
                    if (!isScreenAvailable()) {
                        return;
                    }
                    sessionManager.clearSession();
                    openLogin();
                });
            } catch (AdminAccountApi.ApiException e) {
                runOnUiThread(() -> {
                    if (!isScreenAvailable()) {
                        return;
                    }
                    if (e.getStatusCode() == 401 || e.getStatusCode() == 403) {
                        expireSession();
                        return;
                    }
                    setActionBusy(false, null);
                    binding.tvAccountActionFeedback.setText(
                            TextUtils.isEmpty(e.getMessage())
                                    ? getString(R.string.admin_account_logout_error)
                                    : e.getMessage());
                    binding.tvAccountActionFeedback.setVisibility(View.VISIBLE);
                });
            }
        });
    }

    private void expireSession() {
        sessionManager.clearSession();
        Toast.makeText(this, R.string.admin_akun_ditolak, Toast.LENGTH_SHORT).show();
        openLogin();
    }

    private void openLogin() {
        Intent intent = new Intent(this, AdminLoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private String text(CharSequence value) {
        return value == null ? "" : value.toString().trim();
    }

    private void clearErrors(TextInputLayout... fields) {
        for (TextInputLayout field : fields) {
            field.setError(null);
        }
    }

    private boolean isScreenAvailable() {
        return binding != null && !isFinishing() && !isDestroyed();
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        binding = null;
        super.onDestroy();
    }

    private interface AccountOperation {
        void run() throws AdminAccountApi.ApiException;
    }
}
