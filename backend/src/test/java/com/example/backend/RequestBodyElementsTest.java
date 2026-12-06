package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.lang.reflect.AnnotatedParameterizedType;
import java.lang.reflect.AnnotatedType;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

class RequestBodyElementsTest {

    @Test
    void everyElementOfARequestBodyIsCheckedBeforeTheControllerReadsIt() throws ClassNotFoundException {
        List<String> unchecked = new ArrayList<>();
        Set<Class<?>> seen = new HashSet<>();
        for (Class<?> controller : controllers()) {
            for (Method method : controller.getDeclaredMethods()) {
                for (Parameter parameter : method.getParameters()) {
                    if (parameter.isAnnotationPresent(RequestBody.class)) {
                        inspect(parameter.getType(), seen, unchecked);
                    }
                }
            }
        }
        assertThat(unchecked).isEmpty();
    }

    @Test
    void findsAListThatMayHoldNull() {
        List<String> unchecked = new ArrayList<>();
        inspect(Unchecked.class, new HashSet<>(), unchecked);
        assertThat(unchecked).hasSize(3);
        unchecked.clear();
        inspect(Checked.class, new HashSet<>(), unchecked);
        assertThat(unchecked).isEmpty();
    }

    private record Item(@NotNull String name) {}

    private record Unchecked(
            List<String> names,
            Map<String, String> values,
            @NotNull List<@NotNull Item> items) {}

    private record Checked(
            @NotNull List<@NotNull String> names,
            @NotNull Map<String, @NotNull String> values,
            @NotNull List<@NotNull @Valid Item> items) {}

    private static void inspect(Class<?> type, Set<Class<?>> seen, List<String> unchecked) {
        if (!type.isRecord() || !seen.add(type)) {
            return;
        }
        for (RecordComponent component : type.getRecordComponents()) {
            inspectValue(type.getName() + "." + component.getName(), component.getAnnotatedType(), seen, unchecked);
        }
    }

    private static void inspectValue(String where, AnnotatedType value, Set<Class<?>> seen, List<String> unchecked) {
        if (value.getType() instanceof Class<?> type && type.isRecord()) {
            if (!value.isAnnotationPresent(Valid.class)) {
                unchecked.add(where + " is not @Valid");
            }
            inspect(type, seen, unchecked);
        }
        if (value instanceof AnnotatedParameterizedType parameterized
                && parameterized.getType() instanceof java.lang.reflect.ParameterizedType raw
                && raw.getRawType() instanceof Class<?> container
                && (Collection.class.isAssignableFrom(container) || Map.class.isAssignableFrom(container))) {
            AnnotatedType[] arguments = parameterized.getAnnotatedActualTypeArguments();
            AnnotatedType element = arguments[arguments.length - 1];
            if (!element.isAnnotationPresent(NotNull.class)) {
                unchecked.add(where + " may hold null");
            }
            inspectValue(where + "[]", element, seen, unchecked);
        }
    }

    private static List<Class<?>> controllers() throws ClassNotFoundException {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        List<Class<?>> controllers = new ArrayList<>();
        for (BeanDefinition definition : scanner.findCandidateComponents("com.example.backend")) {
            controllers.add(Class.forName(definition.getBeanClassName()));
        }
        return controllers;
    }
}
