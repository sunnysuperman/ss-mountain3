package com.sunnysuperman.mountain.validation.validator;

import java.lang.reflect.Array;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;
import java.util.regex.PatternSyntaxException;

import com.sunnysuperman.mountain.validation.ValidationContext;

import jakarta.validation.ConstraintDeclarationException;
import jakarta.validation.UnexpectedTypeException;
import jakarta.validation.constraints.Pattern;

final class ConstraintValues {
    private static final Map<PatternSpecification, java.util.regex.Pattern> PATTERNS = new ConcurrentHashMap<>();

    private ConstraintValues() {
    }

    static java.util.regex.Pattern pattern(String expression, Pattern.Flag[] flags) {
        int mask = Arrays.stream(flags).mapToInt(Pattern.Flag::getValue).reduce(0, (left, right) -> left | right);
        try {
            return PATTERNS.computeIfAbsent(new PatternSpecification(expression, mask),
                    specification -> java.util.regex.Pattern.compile(specification.expression(),
                            specification.flags()));
        } catch (PatternSyntaxException exception) {
            throw new ConstraintDeclarationException("Invalid constraint regular expression", exception);
        }
    }

    static <T> T require(Object value, Class<T> type) {
        if (!type.isInstance(value)) {
            throw new UnexpectedTypeException(
                    "Expected " + type.getSimpleName() + ", got " + value.getClass().getName());
        }
        return type.cast(value);
    }

    static int size(Object value) {
        if (value instanceof CharSequence text) {
            return text.length();
        }
        if (value instanceof Collection<?> collection) {
            return collection.size();
        }
        if (value instanceof Map<?, ?> map) {
            return map.size();
        }
        if (value.getClass().isArray()) {
            return Array.getLength(value);
        }
        throw new UnexpectedTypeException("Expected CharSequence, Collection, Map or array");
    }

    static BigDecimal decimal(Object value) {
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof BigInteger integer) {
            return new BigDecimal(integer);
        }
        if (value instanceof Byte || value instanceof Short || value instanceof Integer || value instanceof Long) {
            return BigDecimal.valueOf(((Number) value).longValue());
        }
        if (!(value instanceof Number) && !(value instanceof CharSequence)) {
            throw new UnexpectedTypeException("Expected a number or numeric CharSequence");
        }
        try {
            return new BigDecimal(value.toString());
        } catch (NumberFormatException _) {
            return null;
        }
    }

    static BigDecimal bound(String text) {
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException exception) {
            throw new ConstraintDeclarationException("Invalid decimal bound: " + text, exception);
        }
    }

    static void range(int min, int max) {
        if (min < 0 || max < min) {
            throw new ConstraintDeclarationException("Invalid size range: " + min + ".." + max);
        }
    }

    static BiPredicate<Object, ValidationContext> decimalBound(String text, boolean inclusive, boolean minimum) {
        BigDecimal bound = bound(text);
        return (value, _) -> {
            if (value == null) {
                return true;
            }
            BigDecimal number = decimal(value);
            if (number == null) {
                return false;
            }
            int comparison = minimum ? number.compareTo(bound) : bound.compareTo(number);
            return inclusive ? comparison >= 0 : comparison > 0;
        };
    }

    static BiPredicate<Object, ValidationContext> integralBound(long bound, boolean minimum) {
        BigDecimal decimalBound = BigDecimal.valueOf(bound);
        return (value, _) -> {
            if (value == null) {
                return true;
            }
            if (value instanceof Byte || value instanceof Short || value instanceof Integer || value instanceof Long) {
                return minimum ? ((Number) value).longValue() >= bound : ((Number) value).longValue() <= bound;
            }
            BigDecimal number = decimal(value);
            return number != null
                    && (minimum ? number.compareTo(decimalBound) >= 0 : number.compareTo(decimalBound) <= 0);
        };
    }

    private record PatternSpecification(String expression, int flags) {
    }
}
