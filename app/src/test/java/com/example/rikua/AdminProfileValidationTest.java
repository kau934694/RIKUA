package com.example.rikua;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AdminProfileValidationTest {
    @Test
    public void profileFieldsRejectInvalidOrOverlongValues() {
        assertTrue(AdminProfileValidation.isValidName("Aminah KUA"));
        assertFalse(AdminProfileValidation.isValidName(" \n "));
        assertTrue(AdminProfileValidation.isValidUsername("aminah.kua"));
        assertFalse(AdminProfileValidation.isValidUsername("ab"));
        assertTrue(AdminProfileValidation.isValidEmail("admin@example.org"));
        assertFalse(AdminProfileValidation.isValidEmail("not-an-email"));
    }

    @Test
    public void passwordValidationMatchesServerLengthPolicy() {
        assertTrue(AdminProfileValidation.isValidPassword("SandiKuat1234"));
        assertFalse(AdminProfileValidation.isValidPassword("pendek"));
        StringBuilder multibytePassword = new StringBuilder();
        for (int i = 0; i < 37; i++) {
            multibytePassword.append('é');
        }
        assertFalse(AdminProfileValidation.isValidPassword(multibytePassword.toString()));
    }
}
