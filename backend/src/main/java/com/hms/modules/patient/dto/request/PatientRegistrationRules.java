package com.hms.modules.patient.dto.request;

import java.util.Locale;

public final class PatientRegistrationRules {

    private PatientRegistrationRules() {
    }

    public static boolean isValidName(String value) {
        return value != null && value.matches("[\\p{L}\\p{M} .'-]+");
    }

    public static boolean isValidRegistrationName(String value, boolean required) {
        return value == null || value.isBlank()
                ? !required
                : isValidName(value);
    }

    public static boolean isSupportedCountryCode(String countryCode) {
        return "IN".equalsIgnoreCase(countryCode);
    }

    public static boolean isValidPhone(String value, String countryCode) {
        if (value == null || countryCode != null && !countryCode.isBlank()
                && !"IN".equalsIgnoreCase(countryCode)) {
            return false;
        }
        if (!value.matches("\\+?[0-9() -]+")) {
            return false;
        }
        if (value.contains("(") != value.contains(")")) {
            return false;
        }
        String digits = value.replaceAll("[ ()-]", "");
        return isIndianMobile(digits);
    }

    public static boolean isValidContactPhone(String value, String countryCode) {
        if (isValidPhone(value, countryCode)) {
            return true;
        }
        if (value == null || !value.matches("\\+?[0-9() -]+")) {
            return false;
        }
        String digits = value.replaceAll("[ ()-]", "");
        if (countryCode != null && !countryCode.isBlank() && !"IN".equalsIgnoreCase(countryCode)) {
            return false;
        }
        String local = digits.startsWith("+91") ? digits.substring(3)
                : digits.startsWith("91") && digits.length() == 12 ? digits.substring(2) : digits;
        return local.matches("0[1-9][0-9]{8}");
    }

    public static boolean isValidPostalCode(String value, String countryCode) {
        if (value == null || value.isBlank()) {
            return true;
        }
        return (countryCode == null || countryCode.isBlank() || "IN".equalsIgnoreCase(countryCode))
                && value.matches("[1-9][0-9]{5}");
    }

    public static boolean isValidIdentifier(String type, String value) {
        if (type == null || value == null) {
            return false;
        }
        String normalizedType = type.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        return switch (normalizedType) {
            case "AADHAAR", "AADHAARCARD", "AADHAR", "AADHARCARD" ->
                    value.matches("[0-9]{4}\\s?[0-9]{4}\\s?[0-9]{4}");
            case "PAN", "PANCARD" -> value.matches("(?i)[A-Z]{5}[0-9]{4}[A-Z]");
            case "VOTERID" -> value.matches("(?i)[A-Z]{3}[0-9]{7}");
            case "PASSPORT" -> value.matches("(?i)[A-Z][0-9]{7}");
            case "DRIVINGLICENCE" -> value.matches("(?i)[A-Z0-9 /-]{5,30}");
            default -> value.matches("(?i)[A-Z0-9][A-Z0-9 ./-]{3,49}");
        };
    }

    private static boolean isIndianMobile(String digits) {
        String local = digits.startsWith("+91") ? digits.substring(3)
                : digits.startsWith("91") && digits.length() == 12 ? digits.substring(2) : digits;
        return local.matches("[6-9][0-9]{9}");
    }

}
