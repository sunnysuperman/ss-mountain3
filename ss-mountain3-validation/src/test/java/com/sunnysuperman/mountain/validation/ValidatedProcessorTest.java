package com.sunnysuperman.mountain.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.sunnysuperman.validation.api.Validated;

import jakarta.validation.Valid;

class ValidatedProcessorTest {
    @Test
    void processesCascadedChildrenBeforeParentOncePerObject() {
        List<String> calls = new ArrayList<>();
        Child shared = new Child("shared", calls);
        Root root = new Root(calls);
        root.child = shared;
        root.items = List.of(shared, new Child("list", calls));
        root.optional = Optional.of(new Child("optional", calls));
        root.values = Map.of("key", new Child("map", calls));
        root.ignored = new Child("ignored", calls);
        root.self = root;

        ValidatedProcessor.process(root);

        assertEquals(List.of("shared", "list", "optional", "map", "root"), calls);
    }

    @Test
    void processesRecordAndMapKeyTypeUseCascades() {
        List<String> calls = new ArrayList<>();
        Child key = new Child("key", calls);
        Child value = new Child("value", calls);
        RecordRoot root = new RecordRoot(Map.of(key, value), calls);

        ValidatedProcessor.process(root);

        assertEquals(List.of("key", "record"), calls);
    }

    public static final class Root implements Validated {
        List<@Valid Child> items;

        Optional<@Valid Child> optional;

        Map<String, @Valid Child> values;

        Child ignored;

        @Valid
        private Child child;

        @Valid
        private Root self;

        private final List<String> calls;

        private Root(List<String> calls) {
            this.calls = calls;
        }

        @Override
        public void validate() {
            calls.add("root");
        }
    }

    private static final class Child implements Validated {
        private final String name;

        private final List<String> calls;

        private Child(String name, List<String> calls) {
            this.name = name;
            this.calls = calls;
        }

        @Override
        public void validate() {
            calls.add(name);
        }
    }

    private record RecordRoot(Map<@Valid Child, Child> values, List<String> calls) implements Validated {
        @Override
        public void validate() {
            calls.add("record");
        }
    }
}
