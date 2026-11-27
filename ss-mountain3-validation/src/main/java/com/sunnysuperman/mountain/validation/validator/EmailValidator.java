package com.sunnysuperman.mountain.validation.validator;

import java.net.IDN;
import java.net.InetAddress;
import java.util.function.BiPredicate;
import java.util.regex.Pattern;

import com.sunnysuperman.mountain.validation.ValidationContext;

import jakarta.validation.constraints.Email;

public final class EmailValidator extends AbstractConstraintValidator<Email> {
    private static final String LOCAL_SYMBOLS = "!#$%&'*+-/=?^_`{|}~";

    public EmailValidator() {
        super(Email.class);
    }

    @Override
    protected void validateDefinition(Email annotation) {
        ConstraintValues.pattern(annotation.regexp(), annotation.flags());
    }

    @Override
    protected boolean isValid(Object value, Email annotation) {
        if (value == null) {
            return true;
        }
        String text = ConstraintValues.require(value, CharSequence.class).toString();
        return validAddress(text)
                && ConstraintValues.pattern(annotation.regexp(), annotation.flags()).matcher(text).matches();
    }

    @Override
    protected BiPredicate<Object, ValidationContext> prepareValidation(Email annotation) {
        Pattern expression = ConstraintValues.pattern(annotation.regexp(), annotation.flags());
        return (value, context) -> {
            if (value == null) {
                return true;
            }
            String text = ConstraintValues.require(value, CharSequence.class).toString();
            return validAddress(text) && context.matchesPattern(expression, text);
        };
    }

    private static boolean validAddress(String text) {
        if (text.isEmpty()) {
            return true;
        }
        int separator = text.lastIndexOf('@');
        return separator > 0 && separator < text.length() - 1 && validLocal(text.substring(0, separator))
                && validDomain(text.substring(separator + 1));
    }

    private static boolean validLocal(String local) {
        if (local.length() > 64) {
            return false;
        }
        if (local.startsWith("\"") && local.endsWith("\"")) {
            return local.length() >= 2 && validQuoted(local);
        }
        if (local.startsWith(".") || local.endsWith(".") || local.contains("..")) {
            return false;
        }
        return local.codePoints().allMatch(character -> Character.isLetterOrDigit(character) || character == '.'
                || LOCAL_SYMBOLS.indexOf(character) >= 0);
    }

    private static boolean validQuoted(String local) {
        boolean escaped = false;
        for (int i = 1; i < local.length() - 1; i++) {
            char character = local.charAt(i);
            if (Character.isISOControl(character)) {
                return false;
            }
            if (!escaped && character == '"') {
                return false;
            }
            if (!escaped && character == '\\') {
                escaped = true;
            } else {
                escaped = false;
            }
        }
        return !escaped;
    }

    private static boolean validDomain(String domain) {
        try {
            if (domain.startsWith("[") && domain.endsWith("]")) {
                String literal = domain.substring(1, domain.length() - 1);
                InetAddress.ofLiteral(literal.startsWith("IPv6:") ? literal.substring(5) : literal);
                return true;
            }
            String ascii = IDN.toASCII(domain, IDN.USE_STD3_ASCII_RULES);
            if (ascii.length() > 255 || ascii.endsWith(".")) {
                return false;
            }
            for (String label : ascii.split("\\.", -1)) {
                if (label.isEmpty() || label.length() > 63 || label.startsWith("-") || label.endsWith("-")) {
                    return false;
                }
            }
            return true;
        } catch (IllegalArgumentException _) {
            return false;
        }
    }
}
