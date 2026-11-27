package com.sunnysuperman.mountain.validation;

import java.lang.reflect.Executable;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

import jakarta.validation.ElementKind;
import jakarta.validation.Path;
import jakarta.validation.ValidationException;

final class MountainPath implements Path {
    private final String value;
    private final List<Node> executableNodes;

    MountainPath(String value) {
        this.value = value == null ? "" : value;
        executableNodes = List.of();
    }

    MountainPath(String value, Executable executable, int parameterIndex) {
        this.value = value;
        List<Node> nodes = new ArrayList<>();
        List<Class<?>> types = Arrays.asList(executable.getParameterTypes());
        nodes.add(executable instanceof Method ? new MethodNode(executable.getName(), types)
                : new ConstructorNode(executable.getDeclaringClass().getSimpleName(), types));
        Iterator<Node> properties = new MountainPath(value).iterator();
        properties.next();
        Node parameter = properties.next();
        nodes.add(parameterIndex < 0 ? new ReturnNode() : new ParameterNode(parameter.getName(), parameterIndex));
        properties.forEachRemaining(node -> nodes
                .add(node.getName() == null ? new ContainerElement(node.isInIterable(), node.getIndex(), node.getKey())
                        : node));
        executableNodes = List.copyOf(nodes);
    }

    @Override
    public Iterator<Node> iterator() {
        if (!executableNodes.isEmpty()) {
            return executableNodes.iterator();
        }
        if (value.isEmpty()) {
            return List.<Node>of().iterator();
        }
        List<Node> nodes = new ArrayList<>();
        Integer index = null;
        Object key = null;
        boolean iterable = false;
        for (String segment : value.split("\\.")) {
            int start = segment.indexOf('[');
            int end = segment.indexOf(']');
            String name = start < 0 ? segment : segment.substring(0, start);
            nodes.add(new Property(name, iterable, index, key));
            iterable = start >= 0 && end > start;
            index = null;
            key = null;
            if (iterable && end > start + 1) {
                String position = segment.substring(start + 1, end);
                try {
                    index = Integer.valueOf(position);
                } catch (NumberFormatException _) {
                    key = position;
                }
            }
        }
        if (iterable) {
            nodes.add(new Property(null, true, index, key));
        }
        return nodes.iterator();
    }

    @Override
    public String toString() {
        return value;
    }

    private abstract static class NamedNode implements Node {
        private final String name;

        private NamedNode(String name) {
            this.name = name;
        }

        @Override
        public <T extends Node> T as(Class<T> type) {
            if (type.isInstance(this)) {
                return type.cast(this);
            }
            throw new ValidationException("Cannot view path node as " + type.getName());
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public boolean isInIterable() {
            return false;
        }

        @Override
        public Integer getIndex() {
            return null;
        }

        @Override
        public Object getKey() {
            return null;
        }
    }

    private static final class MethodNode extends NamedNode implements Path.MethodNode {
        private final List<Class<?>> parameterTypes;

        private MethodNode(String name, List<Class<?>> parameterTypes) {
            super(name);
            this.parameterTypes = parameterTypes;
        }

        @Override
        public ElementKind getKind() {
            return ElementKind.METHOD;
        }

        @Override
        public List<Class<?>> getParameterTypes() {
            return parameterTypes;
        }
    }

    private static final class ConstructorNode extends NamedNode implements Path.ConstructorNode {
        private final List<Class<?>> parameterTypes;

        private ConstructorNode(String name, List<Class<?>> parameterTypes) {
            super(name);
            this.parameterTypes = parameterTypes;
        }

        @Override
        public ElementKind getKind() {
            return ElementKind.CONSTRUCTOR;
        }

        @Override
        public List<Class<?>> getParameterTypes() {
            return parameterTypes;
        }
    }

    private static final class ParameterNode extends NamedNode implements Path.ParameterNode {
        private final int parameterIndex;

        private ParameterNode(String name, int parameterIndex) {
            super(name);
            this.parameterIndex = parameterIndex;
        }

        @Override
        public ElementKind getKind() {
            return ElementKind.PARAMETER;
        }

        @Override
        public int getParameterIndex() {
            return parameterIndex;
        }
    }

    private static final class ReturnNode extends NamedNode implements Path.ReturnValueNode {
        private ReturnNode() {
            super("<return value>");
        }

        @Override
        public ElementKind getKind() {
            return ElementKind.RETURN_VALUE;
        }
    }

    private static class Property implements Path.PropertyNode {
        private final String name;
        private final Integer index;
        private final Object key;
        private final boolean iterable;

        private Property(String name, boolean iterable, Integer index, Object key) {
            this.name = name;
            this.iterable = iterable;
            this.index = index;
            this.key = key;
        }

        @Override
        public <T extends Node> T as(Class<T> type) {
            if (type.isInstance(this)) {
                return type.cast(this);
            }
            throw new ValidationException("Cannot view path node as " + type.getName());
        }

        @Override
        public String toString() {
            return name == null ? "<iterable element>" : name;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public boolean isInIterable() {
            return iterable;
        }

        @Override
        public Integer getIndex() {
            return index;
        }

        @Override
        public Object getKey() {
            return key;
        }

        @Override
        public ElementKind getKind() {
            return ElementKind.PROPERTY;
        }

        @Override
        public Class<?> getContainerClass() {
            return null;
        }

        @Override
        public Integer getTypeArgumentIndex() {
            return null;
        }
    }

    private static final class ContainerElement extends Property implements Path.ContainerElementNode {
        private ContainerElement(boolean iterable, Integer index, Object key) {
            super(null, iterable, index, key);
        }

        @Override
        public ElementKind getKind() {
            return ElementKind.CONTAINER_ELEMENT;
        }
    }
}
