package com.sunnysuperman.mountain.validation;

import java.util.Locale;
import java.util.Map;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

import jakarta.validation.MessageInterpolator;

final class MountainMessageInterpolator implements MessageInterpolator {
    private static final Map<String, String> DEFAULT_MESSAGES = Map.ofEntries(Map.entry("AssertFalse", "must be false"),
            Map.entry("AssertTrue", "must be true"), Map.entry("DecimalMax", "must be less than or equal to {value}"),
            Map.entry("DecimalMin", "must be greater than or equal to {value}"),
            Map.entry("Digits", "numeric value out of bounds"),
            Map.entry("Email", "must be a well-formed email address"), Map.entry("Future", "must be a future date"),
            Map.entry("FutureOrPresent", "must be a date in the present or in the future"),
            Map.entry("Max", "must be less than or equal to {value}"),
            Map.entry("Min", "must be greater than or equal to {value}"), Map.entry("Negative", "must be less than 0"),
            Map.entry("NegativeOrZero", "must be less than or equal to 0"), Map.entry("NotBlank", "must not be blank"),
            Map.entry("NotEmpty", "must not be empty"), Map.entry("NotNull", "must not be null"),
            Map.entry("Null", "must be null"), Map.entry("Past", "must be a past date"),
            Map.entry("PastOrPresent", "must be a date in the past or in the present"),
            Map.entry("Pattern", "must match \"{regexp}\""), Map.entry("Positive", "must be greater than 0"),
            Map.entry("PositiveOrZero", "must be greater than or equal to 0"),
            Map.entry("Size", "size must be between {min} and {max}"));

    @Override
    public String interpolate(String messageTemplate, Context context) {
        return interpolate(messageTemplate, context, Locale.getDefault());
    }

    @Override
    public String interpolate(String messageTemplate, Context context, Locale locale) {
        String message = messageTemplate;
        if (message.startsWith("{") && message.endsWith("}")) {
            String key = message.substring(1, message.length() - 1);
            try {
                message = ResourceBundle.getBundle("ValidationMessages", locale).getString(key);
            } catch (MissingResourceException _) {
                String prefix = "jakarta.validation.constraints.";
                if (key.startsWith(prefix) && key.endsWith(".message")) {
                    String name = key.substring(prefix.length(), key.length() - ".message".length());
                    message = DEFAULT_MESSAGES.getOrDefault(name, messageTemplate);
                }
            }
        }
        if (context.getConstraintDescriptor() != null) {
            for (Map.Entry<String, Object> attribute : context.getConstraintDescriptor().getAttributes().entrySet()) {
                message = message.replace("{" + attribute.getKey() + "}", String.valueOf(attribute.getValue()));
            }
        }
        return message;
    }
}
