package com.sunnysuperman.mountain.locale;

public class LocaleBundleOptions {
    boolean strictMode;

    boolean escapeSpecialChars = true;

    private String defaultLocale;

    private String[] prefLocales;

    private String logKey;

    private String compileStartToken;

    private String compileEndToken;

    public LocaleBundleOptions setStrictMode(boolean strictMode) {
        this.strictMode = strictMode;
        return this;
    }

    public LocaleBundleOptions setDefaultLocale(String defaultLocale) {
        this.defaultLocale = defaultLocale;
        return this;
    }

    public LocaleBundleOptions setPrefLocales(String[] prefLocales) {
        this.prefLocales = prefLocales;
        return this;
    }

    public LocaleBundleOptions setLogKey(String logKey) {
        this.logKey = logKey;
        return this;
    }

    public LocaleBundleOptions setEscapeSpecialChars(boolean escapeSpecialChars) {
        this.escapeSpecialChars = escapeSpecialChars;
        return this;
    }

    public LocaleBundleOptions setCompileStartToken(String compileStartToken) {
        this.compileStartToken = compileStartToken;
        return this;
    }

    public LocaleBundleOptions setCompileEndToken(String compileEndToken) {
        this.compileEndToken = compileEndToken;
        return this;
    }

    public boolean isStrictMode() {
        return strictMode;
    }

    public String getDefaultLocale() {
        return defaultLocale;
    }

    public String[] getPrefLocales() {
        return prefLocales;
    }

    public String getLogKey() {
        return logKey;
    }

    public boolean isEscapeSpecialChars() {
        return escapeSpecialChars;
    }

    public String getCompileStartToken() {
        return compileStartToken;
    }

    public String getCompileEndToken() {
        return compileEndToken;
    }
}
