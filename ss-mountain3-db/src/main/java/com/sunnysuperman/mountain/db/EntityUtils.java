package com.sunnysuperman.mountain.db;

public final class EntityUtils {
    private EntityUtils() {
    }

    public static <T> void copyNotUpdatableFields(T src, T dest) {
        EntityManager.copyNotUpdatableFields(src, dest);
    }
}
