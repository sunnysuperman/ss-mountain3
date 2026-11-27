package com.sunnysuperman.mountain.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class JobLogger {
    private static final Logger LOG = LoggerFactory.getLogger(JobLogger.class);

    private static final boolean INFO_ENABLED = LOG.isInfoEnabled();

    private JobLogger() {
        // 工具类不创建实例。
    }

    public static void info(String msg) {
        if (LOG.isInfoEnabled()) {
            LOG.info(prefix(msg));
        }
    }

    public static void info(String format, Object... args) {
        if (LOG.isInfoEnabled()) {
            LOG.info(prefix(format), args);
        }
    }

    public static void warn(String msg) {
        if (LOG.isWarnEnabled()) {
            LOG.warn(prefix(msg));
        }
    }

    public static void warn(String format, Object... args) {
        if (LOG.isWarnEnabled()) {
            LOG.warn(prefix(format), args);
        }
    }

    public static void error(String msg) {
        if (LOG.isErrorEnabled()) {
            LOG.error(prefix(msg));
        }
    }

    public static void error(String format, Object... args) {
        if (LOG.isErrorEnabled()) {
            LOG.error(prefix(format), args);
        }
    }

    public static void error(Throwable ex) {
        LOG.error("[ss-mountain-job] Operation failed", ex);
    }

    public static void error(String msg, Throwable ex) {
        if (LOG.isErrorEnabled()) {
            LOG.error(prefix(msg), ex);
        }
    }

    public static boolean isInfoEnabled() {
        return INFO_ENABLED;
    }

    private static String prefix(String message) {
        if (message != null && (message.startsWith("[ss-mountain-") || message.startsWith(">>>[ss-mountain-"))) {
            return message;
        }
        return "[ss-mountain-job] " + (message == null ? "" : message);
    }
}
