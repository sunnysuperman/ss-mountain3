package com.sunnysuperman.mountain.lang.test.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.sunnysuperman.mountain.lang.utils.Types;

class TypesScanningTest {
    private static final String[] PACKAGES = { TypesScanningTest.class.getPackageName() };

    @Test
    void findsDirectInheritedAndComposedAnnotations() {
        Set<Class<?>> inherited = Types.findTypesAnnotatedWith(PACKAGES, Marker.class);
        assertTrue(inherited.containsAll(Set.of(Parent.class, Child.class, ComposedType.class)));
        assertFalse(inherited.contains(Unrelated.class));
        assertEquals(Set.of(Parent.class, Composed.class), Types.findTypesAnnotatedWith(PACKAGES, false, Marker.class));
        assertTrue(Types.findTypesAnnotatedWith(PACKAGES, Marker.class, Other.class)
                .containsAll(Set.of(Parent.class, Child.class, ComposedType.class, Unrelated.class)));
        assertTrue(Types.findTypesAnnotatedWith(PACKAGES, new Class<?>[0]).isEmpty());
    }

    @Test
    void findsInterfaceImplementationsAndTransitiveSubclasses() {
        assertEquals(Set.of(Parent.class, Child.class), Types.findSubTypesOf(PACKAGES, Contract.class));
        assertEquals(Set.of(Child.class), Types.findSubTypesOf(PACKAGES, Parent.class));
        assertTrue(Types.findSubTypesOf(new String[] { "com.sunnysuperman.mountain.lang.test.util" }, Contract.class)
                .isEmpty());
    }

    @Test
    void fallsBackToTheLibraryLoaderWithoutInitializingDiscoveredClasses() {
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        try {
            Thread.currentThread().setContextClassLoader(null);
            assertTrue(Types.findTypesAnnotatedWith(PACKAGES, Other.class).contains(Uninitialized.class));
            assertEquals(0, InitializationState.count);
        } finally {
            Thread.currentThread().setContextClassLoader(loader);
        }
    }

    @Test
    void validatesPackagesAndAnnotationTypes() {
        assertThrows(IllegalArgumentException.class, () -> Types.findSubTypesOf(null, Contract.class));
        assertThrows(IllegalArgumentException.class, () -> Types.findTypesAnnotatedWith(new String[0], Marker.class));
        assertThrows(ClassCastException.class, () -> Types.findTypesAnnotatedWith(PACKAGES, String.class));
    }

    @Inherited
    @Retention(RetentionPolicy.RUNTIME)
    @interface Marker {
    }

    @Marker
    @Retention(RetentionPolicy.RUNTIME)
    @interface Composed {
    }

    @Retention(RetentionPolicy.RUNTIME)
    @interface Other {
    }

    interface Contract {
    }

    @Marker
    static class Parent implements Contract {
    }

    static class Child extends Parent {
    }

    @Composed
    static class ComposedType {
    }

    @Other
    static class Unrelated {
    }

    static class InitializationState {
        private static int count;
    }

    @Other
    static class Uninitialized {
        static {
            InitializationState.count++;
        }
    }
}
