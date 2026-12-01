package com.example.rikua;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

public final class AdminProfileValidation {
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@"
                    + "[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?"
                    + "(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+$");

    private AdminProfileValidation() {
    }

    public static boolean isValidName(String name) {
        if (name == null) {
            return false;
        }
        String value = name.trim();
        if (value.isEmpty() || value.codePointCount(0, value.length()) > 150) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            if (Character.isISOControl(value.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    public static boolean isValidUsername(String username) {
        return username != null && username.matches("[A-Za-z0-9._-]{4,50}");
    }

    public static boolean isValidEmail(String email) {
        return email != null
                && email.length() <= 191
                && EMAIL_PATTERN.matcher(email).matches();
    }

    public static boolean isValidPassword(String password) {
        if (password == null) {
            return false;
        }
        return password.codePointCount(0, password.length()) >= 12
                && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
