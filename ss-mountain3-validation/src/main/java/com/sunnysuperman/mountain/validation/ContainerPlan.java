package com.sunnysuperman.mountain.validation;

import java.lang.reflect.AnnotatedArrayType;
import java.lang.reflect.AnnotatedParameterizedType;
import java.lang.reflect.AnnotatedType;
import java.lang.reflect.Array;
import java.lang.reflect.ParameterizedType;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.sunnysuperman.validation.api.exception.ValidationsException;

/**
 * 预编译容器遍历规则，校验值时不必再解析 AnnotatedType。
 */
final class ContainerPlan {
    private static final String ITERABLE_ELEMENT = ".<iterable element>";

    private static final ContainerPlan NONE = new ContainerPlan(new Element[0], false, false);

    private final Element[] elements;
    private final boolean array;
    private final boolean constrainedArguments;
    private final boolean constraints;
    private final boolean cascading;

    private ContainerPlan(Element[] elements, boolean array, boolean constrainedArguments) {
        this.elements = elements;
        this.array = array;
        this.constrainedArguments = constrainedArguments;
        boolean checks = false;
        boolean cascades = false;
        for (Element element : elements) {
            checks |= element.validating();
            cascades |= element.mayCascade();
        }
        constraints = checks;
        cascading = cascades;
    }

    static ContainerPlan compile(AnnotatedType type, ValidationPlans plans) {
        if (type instanceof AnnotatedArrayType array) {
            return new ContainerPlan(new Element[] { element(array.getAnnotatedGenericComponentType(), plans) }, true,
                    false);
        }
        if (type instanceof AnnotatedParameterizedType parameterized) {
            AnnotatedType[] arguments = parameterized.getAnnotatedActualTypeArguments();
            Element[] elements = new Element[arguments.length];
            boolean constrained = false;
            for (int index = 0; index < elements.length; index++) {
                elements[index] = element(arguments[index], plans);
                constrained |= ConstraintSupport.relevantContainer(arguments[index]);
            }
            if (!constrained && parameterized.getType() instanceof ParameterizedType generic
                    && generic.getRawType() instanceof Class<?> raw && !Map.class.isAssignableFrom(raw)
                    && !Iterable.class.isAssignableFrom(raw) && !Optional.class.isAssignableFrom(raw)) {
                return NONE;
            }
            return new ContainerPlan(elements, false, constrained);
        }
        return NONE;
    }

    void validate(Object value, ValidationContext context) {
        if (constraints) {
            walk(value, context, null, true);
        }
    }

    void cascade(Object value, ValidationContext context, CascadeVisitor visitor) {
        if (cascading) {
            walk(value, context, visitor, false);
        }
    }

    boolean validating() {
        return constraints;
    }

    boolean mayCascade() {
        return cascading;
    }

    private static Element element(AnnotatedType type, ValidationPlans plans) {
        return new Element(plans.annotations(List.of(type.getAnnotations())), compile(type, plans));
    }

    private void walk(Object value, ValidationContext context, CascadeVisitor visitor, boolean validating) {
        if (value == null) {
            return;
        }
        if (array) {
            walkArray(value, context, visitor, validating);
        } else if (value instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                visit(entry.getKey(), elements[0], entry.getKey(), ".<map key>", context, visitor, validating);
                visit(entry.getValue(), elements[1], entry.getKey(), ".<map value>", context, visitor, validating);
            }
        } else if (value instanceof Iterable<?> iterable) {
            String label = value instanceof List<?> ? ".<list element>" : ITERABLE_ELEMENT;
            int index = 0;
            for (Object item : iterable) {
                visit(item, elements[0], index++, label, context, visitor, validating);
            }
        } else if (value instanceof Optional<?> optional) {
            apply(optional.orElse(null), elements[0], context, visitor, validating);
        } else if (constrainedArguments) {
            throw new ValidationsException("Unsupported constrained container: " + value.getClass().getName());
        }
    }

    private void walkArray(Object value, ValidationContext context, CascadeVisitor visitor, boolean validating) {

        if (value instanceof Object[] values) {
            for (int index = 0; index < values.length; index++) {
                visit(values[index], elements[0], index, ITERABLE_ELEMENT, context, visitor, validating);
            }
        } else {
            for (int index = 0, size = Array.getLength(value); index < size; index++) {
                visit(Array.get(value, index), elements[0], index, ITERABLE_ELEMENT, context, visitor, validating);
            }
        }
    }

    private static void visit(Object value, Element element, Object index, String label, ValidationContext context,
            CascadeVisitor visitor, boolean validating) {
        if (validating ? !element.validating() : !element.mayCascade()) {
            return;
        }
        context.pushElement(index, label);
        try {
            apply(value, element, context, visitor, validating);
        } finally {
            context.popField();
        }
    }

    private static void apply(Object value, Element element, ValidationContext context, CascadeVisitor visitor,
            boolean validating) {
        if (validating) {
            element.annotations().validate(value, context);
            element.container().validate(value, context);
        } else {
            if (element.annotations().cascading()) {
                visitor.accept(value, context);
            }
            element.container().cascade(value, context, visitor);
        }
    }

    interface CascadeVisitor {
        void accept(Object value, ValidationContext context);
    }

    private record Element(ValidationPlans.AnnotationPlan annotations, ContainerPlan container) {
        boolean validating() {
            return !annotations.constraints().isEmpty() || container.validating();
        }

        boolean mayCascade() {
            return annotations.cascading() || container.mayCascade();
        }
    }
}
