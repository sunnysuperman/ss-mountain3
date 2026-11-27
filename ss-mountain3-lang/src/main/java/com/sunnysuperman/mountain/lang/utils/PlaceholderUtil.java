package com.sunnysuperman.mountain.lang.utils;

import java.util.Map;

import com.sunnysuperman.mountain.lang.exception.UnexpectedException;

public final class PlaceholderUtil {
    private static final CompileHandler DEFAULT_COMPILE_HANDLER = (key, context) -> {
        Object value = context.get(key);
        if (value == null) {
            return null;
        }
        return value.toString();
    };

    private static final CompileOptions DEFAULT_OPTIONS = new CompileOptions().setRetainKeyIfNull(false);

    private PlaceholderUtil() {
    }

    public static String replaceRegexKeywords(String s) {
        StringBuilder buf = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') {
                buf.append("\\\\");
            } else if (c == '$') {
                buf.append("\\$");
            } else {
                buf.append(c);
            }
        }
        return buf.toString();
    }

    public static String compile(final String s, Map<String, Object> context, CompileOptions options,
            CompileHandler handler) {
        if (s == null) {
            return null;
        }
        options = Objs.or(options, DEFAULT_OPTIONS);
        handler = Objs.or(handler, DEFAULT_COMPILE_HANDLER);
        final String tokenStartChars = Str.parse(options.getStartToken(), "${");
        final String tokenEndChars = Str.parse(options.getEndToken(), "}");
        final boolean retainKeyIfNull = options.retainKeyIfNull;
        final int len = s.length();
        StringBuilder buf = new StringBuilder();
        int fromIndex = 0;
        int bracketStartIndex = 0;
        while ((bracketStartIndex = s.indexOf(tokenStartChars, fromIndex)) >= 0) {
            int keyStartIndex = bracketStartIndex + tokenStartChars.length();
            int bracketEndIndex = s.indexOf(tokenEndChars, keyStartIndex);
            if (bracketEndIndex < 0) {
                throw new UnexpectedException("No bracket end: " + s.substring(bracketStartIndex));
            }
            String key = s.substring(keyStartIndex, bracketEndIndex);
            if (key.isEmpty()) {
                throw new UnexpectedException("Empty key");
            }
            String value = handler.compile(key, context);
            if (bracketStartIndex > fromIndex) {
                // 追加开头。
                buf.append(s.substring(fromIndex, bracketStartIndex));
            }
            appendTokenValue(buf, value, key, tokenStartChars, tokenEndChars, retainKeyIfNull);
            fromIndex = bracketEndIndex + tokenEndChars.length();
        }
        if (fromIndex < len) {
            if (fromIndex == 0) {
                // 未找到任何占位符。
                return s;
            }
            // 追加结尾。
            buf.append(s.substring(fromIndex));
        }
        return buf.toString();
    }

    public static String compile(String content, Map<String, Object> context, CompileOptions options) {
        return compile(content, context, options, null);
    }

    public static String compile(String content, Map<String, Object> context) {
        return compile(content, context, null, null);
    }

    private static void appendTokenValue(StringBuilder buffer, String value, String key, String start, String end,
            boolean retainKeyIfNull) {
        if (value != null) {
            buffer.append(value);
        } else if (retainKeyIfNull) {
            buffer.append(start).append(key).append(end);
        }
    }

    public interface CompileHandler {
        String compile(String key, Map<String, Object> context);
    }

    public static class CompileOptions {
        private boolean retainKeyIfNull;

        private String startToken;

        private String endToken;

        public CompileOptions setRetainKeyIfNull(boolean retainKeyIfNull) {
            this.retainKeyIfNull = retainKeyIfNull;
            return this;
        }

        public CompileOptions setStartToken(String startToken) {
            this.startToken = startToken;
            return this;
        }

        public CompileOptions setEndToken(String endToken) {
            this.endToken = endToken;
            return this;
        }

        public boolean isRetainKeyIfNull() {
            return retainKeyIfNull;
        }

        public String getStartToken() {
            return startToken;
        }

        public String getEndToken() {
            return endToken;
        }
    }
}
