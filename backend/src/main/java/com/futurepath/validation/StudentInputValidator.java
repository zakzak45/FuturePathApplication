package com.futurepath.validation;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.Year;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Validates and normalizes student profile inputs for South African students.
 */
public final class StudentInputValidator {

    private static final Pattern SA_PHONE = Pattern.compile("^(?:\\+27|27|0)([1-8][0-9]{8})$");
    private static final Pattern PASSPORT = Pattern.compile("^[A-Z0-9]{6,20}$");
    private static final Pattern SA_ID = Pattern.compile("^[0-9]{13}$");

    private StudentInputValidator() {
    }

    public static String normalizeFullName(String rawName) {
        String fullName = rawName == null ? "" : rawName.trim().replaceAll("\\s+", " ");
        if (fullName.isEmpty() || !fullName.contains(" ")) {
            throw new IllegalArgumentException("Enter your first name and surname.");
        }
        return fullName;
    }

    /**
     * Accepts 0XXXXXXXXX, +27XXXXXXXXX or 27XXXXXXXXX and returns the local 10-digit format.
     */
    public static String normalizePhone(String rawPhone, String fieldLabel) {
        String cleaned = rawPhone == null ? "" : rawPhone.replaceAll("[\\s\\-().]", "");
        Matcher matcher = SA_PHONE.matcher(cleaned);
        if (!matcher.matches()) {
            throw new IllegalArgumentException(
                    fieldLabel + " must be a valid South African number, for example 082 123 4567.");
        }
        return "0" + matcher.group(1);
    }

    public static String validateIdentityNumber(String documentType, String rawIdNumber) {
        String type = documentType == null ? "" : documentType.trim().toUpperCase(Locale.ROOT);
        String value = rawIdNumber == null ? "" : rawIdNumber.trim().toUpperCase(Locale.ROOT);

        if ("PASSPORT".equals(type)) {
            if (!PASSPORT.matcher(value).matches()) {
                throw new IllegalArgumentException(
                        "Enter a valid passport number (6 to 20 letters or numbers).");
            }
            return value;
        }
        if (!"ID_OR_BIRTH_CERTIFICATE".equals(type)) {
            throw new IllegalArgumentException("Choose a valid identity document type.");
        }
        if (!isValidSouthAfricanId(value)) {
            throw new IllegalArgumentException("Enter a valid 13-digit South African ID number.");
        }
        return value;
    }

    public static void validatePassword(String password) {
        if (password == null || password.length() < 8) {
            throw new IllegalArgumentException("Password must be at least 8 characters.");
        }
        if (password.length() > 128) {
            throw new IllegalArgumentException("Password must be 128 characters or fewer.");
        }
    }

    public static boolean isValidSouthAfricanId(String value) {
        if (value == null || !SA_ID.matcher(value).matches()) {
            return false;
        }
        int year = Integer.parseInt(value.substring(0, 2));
        int month = Integer.parseInt(value.substring(2, 4));
        int day = Integer.parseInt(value.substring(4, 6));
        int currentTwoDigitYear = Year.now().getValue() % 100;
        int fullYear = year <= currentTwoDigitYear ? 2000 + year : 1900 + year;
        try {
            LocalDate birthDate = LocalDate.of(fullYear, month, day);
            if (birthDate.isAfter(LocalDate.now())) {
                return false;
            }
        } catch (DateTimeException exception) {
            return false;
        }
        char citizenship = value.charAt(10);
        if (citizenship != '0' && citizenship != '1') {
            return false;
        }
        return passesLuhnCheck(value);
    }

    private static boolean passesLuhnCheck(String digits) {
        int sum = 0;
        boolean doubleDigit = false;
        for (int index = digits.length() - 1; index >= 0; index--) {
            int digit = digits.charAt(index) - '0';
            if (doubleDigit) {
                digit *= 2;
                if (digit > 9) {
                    digit -= 9;
                }
            }
            sum += digit;
            doubleDigit = !doubleDigit;
        }
        return sum % 10 == 0;
    }
}
