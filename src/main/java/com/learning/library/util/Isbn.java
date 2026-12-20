package com.learning.library.util;

import com.learning.library.exception.InvalidInputException;

public final class Isbn {
    private Isbn() {
    }

    /** Returns the canonical ISBN-13, converting a valid ISBN-10 if needed. */
    public static String normalize(String input) {
        if (input == null || input.isBlank()) {
            throw new InvalidInputException("ISBN is required.");
        }
        String digits = input.replace(" ", "").replace("-", "");
        if (digits.matches("\\d{9}[\\dXx]")) {
            if (!validIsbn10(digits)) {
                throw new InvalidInputException("ISBN-10 check digit is wrong.");
            }
            String base = "978" + digits.substring(0, 9);
            return base + isbn13CheckDigit(base);
        }
        if (digits.matches("97[89]\\d{10}")) {
            if (digits.charAt(12) - '0' != isbn13CheckDigit(digits.substring(0, 12))) {
                throw new InvalidInputException("ISBN-13 check digit is wrong.");
            }
            return digits;
        }
        throw new InvalidInputException("ISBN must be a valid ISBN-10 or ISBN-13.");
    }

    private static boolean validIsbn10(String digits) {
        int sum = 0;
        for (int position = 0; position < 10; position++) {
            char symbol = digits.charAt(position);
            int value = (symbol == 'X' || symbol == 'x') ? 10 : symbol - '0';
            if (value == 10 && position != 9) {
                return false;
            }
            sum += (10 - position) * value;
        }
        return sum % 11 == 0;
    }

    private static int isbn13CheckDigit(String first12) {
        int sum = 0;
        for (int position = 0; position < 12; position++) {
            sum += (first12.charAt(position) - '0') * (position % 2 == 0 ? 1 : 3);
        }
        return (10 - sum % 10) % 10;
    }
}
