/*
 *  This file is part of Player Analytics (Plan).
 *
 *  Plan is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU Lesser General Public License v3 as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  Plan is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU Lesser General Public License for more details.
 *
 *  You should have received a copy of the GNU Lesser General Public License
 *  along with Plan. If not, see <https://www.gnu.org/licenses/>.
 */
package com.djrapitops.plan.extension.extractor;

import com.djrapitops.plan.component.Component;
import com.djrapitops.plan.extension.DataExtension;
import com.djrapitops.plan.extension.Group;
import com.djrapitops.plan.extension.annotation.*;
import com.djrapitops.plan.extension.builder.ExtensionDataBuilder;
import com.djrapitops.plan.extension.graph.GroupGraphDataSource;
import com.djrapitops.plan.extension.graph.PlayerGraphDataSource;
import com.djrapitops.plan.extension.graph.ServerGraphDataSource;
import com.djrapitops.plan.extension.statistic.Flags;
import com.djrapitops.plan.extension.statistic.Statistics;
import com.djrapitops.plan.extension.table.Table;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Implementation detail, for extracting methods from {@link com.djrapitops.plan.extension.DataExtension}.
 * <p>
 * This class can be used for testing validity of annotation implementations
 * in your unit tests to avoid runtime errors. {@link ExtensionExtractor#validateAnnotations()}
 *
 * @author AuroraLS3
 */
public final class ExtensionExtractor {

    private static final String WAS_OVER_50_CHARACTERS = "' was over 50 characters.";
    private final DataExtension extension;
    private final String extensionName;
    private final List<String> warnings = new ArrayList<>();
    private PluginInfo pluginInfo;
    private List<TabInfo> tabInformation;
    private List<InvalidateMethod> invalidMethods;
    private Map<ExtensionMethod.ParameterType, ExtensionMethods> methods;
    private Collection<Method> conditionalMethods;
    private Collection<Tab> tabAnnotations;

    /**
     * Utility for extracting annotations and methods from DataExtension.
     * <p>
     * Use with unit tests if necessary.
     *
     * @param extension Your DataExtension implementation.
     */
    public ExtensionExtractor(DataExtension extension) {
        this.extension = extension;
        extensionName = extension.getClass().getSimpleName();
    }

    /**
     * Deprecated plugin name get method.
     *
     * @param extensionClass Class that has PluginInfo annotation
     * @param <T>            Type of the class
     * @return Plugin name in {@link PluginInfo} annotation.
     * @deprecated Use {@link DataExtension#getPluginName()} instead.
     */
    @Deprecated
    public static <T extends DataExtension> String getPluginName(Class<T> extensionClass) {
        return getClassAnnotation(extensionClass, PluginInfo.class).map(PluginInfo::name)
                .orElseThrow(() -> new IllegalArgumentException("Given class had no PluginInfo annotation"));
    }

    private static <V extends DataExtension, T extends Annotation> Optional<T> getClassAnnotation(Class<V> from, Class<T> ofClass) {
        return Optional.ofNullable(from.getAnnotation(ofClass));
    }

    /**
     * Use this method in an unit test to validate your DataExtension.
     *
     * @throws IllegalArgumentException If an implementation error is found.
     */
    public void validateAnnotations() {
        extractPluginInfo();
        extractInvalidMethods();
        extractMethods();
        extractTabInfo();

        if (!warnings.isEmpty()) {
            throw new IllegalArgumentException("Warnings: " + warnings.toString());
        }
    }

    private Collection<ExtensionMethod> getExtensionMethods() {
        List<ExtensionMethod> extensionMethods = new ArrayList<>();
        for (Method method : extension.getClass().getMethods()) {
            try {
                extensionMethods.add(new ExtensionMethod(extension, method));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException(extensionName + '.' + e.getMessage());
            }
        }
        return extensionMethods;
    }

    private void validateReturnType(Method method, Class<?>... expectedType) {
        Class<?> returnType = method.getReturnType();
        if (Arrays.stream(expectedType).noneMatch(a -> a.isAssignableFrom(returnType))) {
            String expectedName = Arrays.stream(expectedType).map(Class::getName).collect(Collectors.joining(", "));
            throw new IllegalArgumentException(extensionName + "." + method.getName() +
                    " has invalid return type. was: " +
                    returnType.getName() +
                    ", expected" + (expectedType.length > 1 ? " (one of)" : "") + ": " +
                    (expectedName.startsWith("[L") ? expectedName + " (an array)" : expectedName));
        }
    }

    private void validateMethodAnnotationPropertyLength(String property, String name, int maxLength, Method method) {
        if (property.length() > maxLength) {
            warnings.add(extensionName + "." + method.getName() + " '" + name + "' was over " + maxLength + " characters.");
        }
    }

    private void validateMethodArguments(Method method, boolean parameterIsRequired, Class... parameterOptions) {
        Class<?>[] parameterTypes = method.getParameterTypes();

        // Possible parameters for the methods:
        // UUID playerUUID, String playerName, Group group, none

        int parameters = parameterTypes.length;

        if (parameterIsRequired && parameters == 0) {
            // Does not have parameters, but one is required
            throw new IllegalArgumentException(extensionName + "." + method.getName() + " requires one of " + Arrays.toString(parameterOptions) + " as a parameter.");
        } else if (parameters == 0) {
            // Has no parameters & it is acceptable.
            return;
        }

        if (parameters > 1) {
            // Has too many parameters
            throw new IllegalArgumentException(extensionName + "." + method.getName() + " has too many parameters, only one of " + Arrays.toString(parameterOptions) + " is required as a parameter.");
        }

        Class<?> methodParameter = parameterTypes[0];

        boolean validParameter = false;
        for (Class<?> option : parameterOptions) {
            if (option.equals(methodParameter)) {
                validParameter = true;
                break;
            }
        }

        if (!validParameter) {
            // Has invalid parameter
            throw new IllegalArgumentException(extensionName + "." + method.getName() + " has invalid parameter: '" + methodParameter.getName() + "' one of " + Arrays.toString(parameterOptions) + " is required as a parameter.");
        }
        // Has valid parameter & it is acceptable.
    }

    private void validateMethod(ExtensionMethod extensionMethod, BooleanProvider annotation) {
        Method method = extensionMethod.getMethod();
        validateReturnType(method, boolean.class);
        validateMethodAnnotationPropertyLength(annotation.text(), "text", 50, method);
        validateMethodAnnotationPropertyLength(annotation.description(), "description", 150, method);
        validateMethodAnnotationPropertyLength(annotation.conditionName(), "conditionName", 50, method);
        validateMethodArguments(method, false, UUID.class, String.class, Group.class);

        String condition = extensionMethod.getAnnotation(Conditional.class).map(Conditional::value).orElse(null);
        if (annotation.conditionName().equals(condition)) {
            warnings.add(extensionName + "." + method.getName() + " can not be conditional of itself. required condition: " + condition + ", provided condition: " + annotation.conditionName());
        }

        if (annotation.conditionName().isEmpty() && annotation.hidden()) {
            throw new IllegalArgumentException(extensionName + "." + method.getName() + " can not be 'hidden' without a 'conditionName'");
        }
    }

    private void validateMethod(ExtensionMethod extensionMethod, NumberProvider annotation) {
        Method method = extensionMethod.getMethod();

        validateReturnType(method, long.class);
        validateMethodAnnotationPropertyLength(annotation.text(), "text", 50, method);
        validateMethodAnnotationPropertyLength(annotation.description(), "description", 150, method);
        validateMethodArguments(method, false, UUID.class, String.class, Group.class);
    }

    private void validateMethod(ExtensionMethod extensionMethod, DoubleProvider annotation) {
        Method method = extensionMethod.getMethod();

        validateReturnType(method, double.class);
        validateMethodAnnotationPropertyLength(annotation.text(), "text", 50, method);
        validateMethodAnnotationPropertyLength(annotation.description(), "description", 150, method);
        validateMethodArguments(method, false, UUID.class, String.class, Group.class);
    }

    private void validateMethod(ExtensionMethod extensionMethod, PercentageProvider annotation) {
        Method method = extensionMethod.getMethod();

        validateReturnType(method, double.class);
        validateMethodAnnotationPropertyLength(annotation.text(), "text", 50, method);
        validateMethodAnnotationPropertyLength(annotation.description(), "description", 150, method);
        validateMethodArguments(method, false, UUID.class, String.class, Group.class);
    }

    private void validateMethod(ExtensionMethod extensionMethod, StringProvider annotation) {
        Method method = extensionMethod.getMethod();

        validateReturnType(method, String.class);
        validateMethodAnnotationPropertyLength(annotation.text(), "text", 50, method);
        validateMethodAnnotationPropertyLength(annotation.description(), "description", 150, method);
        validateMethodArguments(method, false, UUID.class, String.class, Group.class);
    }

    private void validateMethod(ExtensionMethod extensionMethod, ComponentProvider annotation) {
        Method method = extensionMethod.getMethod();

        validateReturnType(method, Component.class);
        validateMethodAnnotationPropertyLength(annotation.text(), "text", 50, method);
        validateMethodAnnotationPropertyLength(annotation.description(), "description", 150, method);
        validateMethodArguments(method, false, UUID.class, String.class, Group.class);
    }

    private void validateMethod(ExtensionMethod extensionMethod, TableProvider annotation) {
        Method method = extensionMethod.getMethod();

        validateReturnType(method, Table.class);
        validateMethodArguments(method, false, UUID.class, String.class, Group.class);
    }

    private void validateMethod(ExtensionMethod extensionMethod, StatisticsProvider annotation) {
        Method method = extensionMethod.getMethod();

        validateReturnType(method, Statistics.class);
        validateMethodArguments(method, false, UUID.class, String.class, Group.class);
    }

    private void validateMethod(ExtensionMethod extensionMethod, FlagsProvider annotation) {
        Method method = extensionMethod.getMethod();

        validateReturnType(method, Flags.class);
        validateMethodArguments(method, false, UUID.class, String.class, Group.class);
        validateMethodAnnotationPropertyLength(annotation.text(), "text", 50, method);
    }

    private void validateMethod(ExtensionMethod extensionMethod, GroupProvider annotation) {
        Method method = extensionMethod.getMethod();

        validateReturnType(method, String[].class);
        validateMethodAnnotationPropertyLength(annotation.text(), "text", 50, method);
        validateMethodArguments(method, true, UUID.class, String.class);
    }

    private void validateMethod(ExtensionMethod extensionMethod, DataBuilderProvider annotation) {
        Method method = extensionMethod.getMethod();

        validateReturnType(method, ExtensionDataBuilder.class);
        validateMethodArguments(method, false, UUID.class, String.class, Group.class);
    }

    private void validateMethod(ExtensionMethod extensionMethod, GraphProvider annotation) {
        Method method = extensionMethod.getMethod();

        validateReturnType(method, ServerGraphDataSource.class, PlayerGraphDataSource.class, GroupGraphDataSource.class);
        validateMethodAnnotationPropertyLength(annotation.displayName(), "displayName", 50, method);
        validateMethodArguments(method, false);
    }

    private void extractMethods() {
        methods = new EnumMap<>(ExtensionMethod.ParameterType.class);
        methods.put(ExtensionMethod.ParameterType.SERVER_NONE, new ExtensionMethods());
        methods.put(ExtensionMethod.ParameterType.PLAYER_STRING, new ExtensionMethods());
        methods.put(ExtensionMethod.ParameterType.PLAYER_UUID, new ExtensionMethods());
        methods.put(ExtensionMethod.ParameterType.GROUP, new ExtensionMethods());

        conditionalMethods = new ArrayList<>();
        tabAnnotations = new ArrayList<>();

        for (ExtensionMethod method : getExtensionMethods()) {
            if (method.isInaccessible()) {
                continue;
            }

            try {
                method.makeAccessible();
            } catch (SecurityException failedToMakeAccessible) {
                throw new IllegalArgumentException(extensionName + "." + method.getMethodName() + " could not be made accessible: " +
                        failedToMakeAccessible.getMessage(), failedToMakeAccessible);
            }

            validateMethodAnnotationPropertyLength(method.getMethod().getName(), "methodName", 50, method.getMethod());

            method.getAnnotation(BooleanProvider.class).ifPresent(annotation -> {
                validateMethod(method, annotation);
                methods.get(method.getParameterType()).addBooleanMethod(method);
            });
            method.getAnnotation(NumberProvider.class).ifPresent(annotation -> {
                validateMethod(method, annotation);
                methods.get(method.getParameterType()).addNumberMethod(method);
            });
            method.getAnnotation(DoubleProvider.class).ifPresent(annotation -> {
                validateMethod(method, annotation);
                methods.get(method.getParameterType()).addDoubleMethod(method);
            });
            method.getAnnotation(PercentageProvider.class).ifPresent(annotation -> {
                validateMethod(method, annotation);
                methods.get(method.getParameterType()).addPercentageMethod(method);
            });
            method.getAnnotation(StringProvider.class).ifPresent(annotation -> {
                validateMethod(method, annotation);
                methods.get(method.getParameterType()).addStringMethod(method);
            });
            method.getAnnotation(ComponentProvider.class).ifPresent(annotation -> {
                validateMethod(method, annotation);
                methods.get(method.getParameterType()).addComponentMethod(method);
            });
            method.getAnnotation(TableProvider.class).ifPresent(annotation -> {
                validateMethod(method, annotation);
                methods.get(method.getParameterType()).addTableMethod(method);
            });
            method.getAnnotation(StatisticsProvider.class).ifPresent(annotation -> {
                validateMethod(method, annotation);
                methods.get(method.getParameterType()).addStatisticsMethod(method);
            });
            method.getAnnotation(FlagsProvider.class).ifPresent(annotation -> {
                validateMethod(method, annotation);
                methods.get(method.getParameterType()).addFlagsMethod(method);
            });
            method.getAnnotation(GroupProvider.class).ifPresent(annotation -> {
                validateMethod(method, annotation);
                methods.get(method.getParameterType()).addGroupMethod(method);
            });
            method.getAnnotation(DataBuilderProvider.class).ifPresent(annotation -> {
                validateMethod(method, annotation);
                methods.get(method.getParameterType()).addDataBuilderMethod(method);
            });
            method.getAnnotation(GraphProvider.class).ifPresent(annotation -> {
                validateMethod(method, annotation);
                methods.get(method.getParameterType()).addGraphPointProviderMethod(method);
            });

            method.getAnnotation(Conditional.class).ifPresent(annotation -> conditionalMethods.add(method.getMethod()));
            method.getAnnotation(Tab.class).ifPresent(tabAnnotations::add);
        }

        if (methods.values().stream().allMatch(ExtensionMethods::isEmpty)) {
            throw new IllegalArgumentException(extensionName + " class had no methods annotated with a Provider annotation");
        }
        validateConditionals();
    }

    private void validateConditionals() {
        // Make sure that all methods annotated with Conditional have a Provider annotation
        for (Method conditionalMethod : conditionalMethods) {
            if (!hasAnyOf(conditionalMethod,
                    BooleanProvider.class, DoubleProvider.class, NumberProvider.class,
                    PercentageProvider.class, StringProvider.class, ComponentProvider.class,
                    TableProvider.class, StatisticsProvider.class, FlagsProvider.class,
                    GroupProvider.class, DataBuilderProvider.class, GraphProvider.class
            )) {
                throw new IllegalArgumentException(extensionName + "." + conditionalMethod.getName() + " did not have any associated Provider for Conditional.");
            }
            if (hasAnyOf(conditionalMethod, DataBuilderProvider.class)) {
                throw new IllegalArgumentException(extensionName + "." + conditionalMethod.getName() + " had Conditional, but DataBuilderProvider does not support it!");
            }
            if (hasAnyOf(conditionalMethod, GraphProvider.class)) {
                throw new IllegalArgumentException(extensionName + "." + conditionalMethod.getName() + " had Conditional, but GraphProvider does not support it!");
            }
            Class<?>[] parameters = conditionalMethod.getParameterTypes();
            if (parameters.length >= 1 && Group.class.equals(parameters[0])) {
                throw new IllegalArgumentException(extensionName + "." + conditionalMethod.getName() + " had Conditional, but Group parameter does not support it!");
            }
        }
    }

    private boolean hasAnyOf(Method method, Class<?>... annotationClasses) {
        for (Annotation annotation : method.getAnnotations()) {
            for (Class<?> annotationClass : annotationClasses) {
                if (annotationClass.isAssignableFrom(annotation.getClass())) {
                    return true;
                }
            }
        }
        return false;
    }

    private <T extends Annotation> Optional<T> getClassAnnotation(Class<T> ofClass) {
        return getClassAnnotation(extension.getClass(), ofClass);
    }

    private void extractPluginInfo() {
        pluginInfo = getClassAnnotation(PluginInfo.class)
                .orElseThrow(() -> new IllegalArgumentException("Given class had no PluginInfo annotation"));

        if (pluginInfo.name().length() > 50) {
            warnings.add(extensionName + " PluginInfo 'name" + WAS_OVER_50_CHARACTERS);
        }
    }

    private void extractTabInfo() {
        tabInformation = new ArrayList<>();
        getClassAnnotation(TabInfo.Multiple.class).ifPresent(annotations -> {
            for (TabInfo annotation : annotations.value()) {
                String tabName = annotation.tab();

                // Length restriction check
                if (tabName.length() > 50) {
                    warnings.add(extensionName + " tabName '" + tabName + WAS_OVER_50_CHARACTERS);
                }

                tabInformation.add(annotation);
            }
        });
        // Only single annotation present
        if (tabInformation.isEmpty()) {
            getClassAnnotation(TabInfo.class).ifPresent(annotation -> {
                String tabName = annotation.tab();

                // Length restriction check
                if (tabName.length() > 50) {
                    warnings.add(extensionName + " tabName '" + tabName + WAS_OVER_50_CHARACTERS);
                }

                tabInformation.add(annotation);
            });
        }

        getClassAnnotation(TabOrder.class).map(TabOrder::value)
                .ifPresent(order -> {
                    List<String> orderAsList = Arrays.asList(order);
                    // Order by the 2nd list. https://stackoverflow.com/a/18130019
                    // O(n^2 log n), not very bad here because there aren't going to be more than 10 tabs maybe ever.
                    tabInformation.sort(Comparator.comparingInt(item -> orderAsList.indexOf(item.tab())));
                });

        Set<String> tabNames = getTabAnnotations().stream().map(Tab::value).collect(Collectors.toSet());

        // Check for unused TabInfo annotations
        for (TabInfo tabInfo : tabInformation) {
            String tabName = tabInfo.tab();

            if (tabName.length() > 50) {
                warnings.add(extensionName + " TabInfo " + tabName + " 'name" + WAS_OVER_50_CHARACTERS);
            }
        }

        // Check Tab name lengths
        for (String tabName : tabNames) {
            if (tabName.length() > 50) {
                warnings.add(extensionName + " Tab '" + tabName + "' 'name" + WAS_OVER_50_CHARACTERS);
            }
        }
    }

    private void extractInvalidMethods() {
        invalidMethods = new ArrayList<>();
        getClassAnnotation(InvalidateMethod.Multiple.class).ifPresent(annotations -> {
            for (InvalidateMethod annotation : annotations.value()) {
                String methodName = annotation.value();

                // Length restriction check
                if (methodName.length() > 50) {
                    warnings.add(extensionName + " invalidated method '" + methodName + WAS_OVER_50_CHARACTERS);
                }

                invalidMethods.add(annotation);
            }
        });
        if (invalidMethods.isEmpty()) {
            getClassAnnotation(InvalidateMethod.class).ifPresent(annotation -> {
                String methodName = annotation.value();

                // Length restriction check
                if (methodName.length() > 50) {
                    warnings.add(extensionName + " invalidated method '" + methodName + WAS_OVER_50_CHARACTERS);
                }

                invalidMethods.add(annotation);
            });
        }
    }

    /**
     * Get list of warnings produced by the parser.
     * <p>
     * These will be logged to console when your extension registers.
     *
     * @return List of warning strings.
     */
    public List<String> getWarnings() {
        return warnings;
    }

    /**
     * Get the plugin info annotation
     *
     * @return Annotation.
     */
    public PluginInfo getPluginInfo() {
        if (pluginInfo == null) extractPluginInfo();
        return pluginInfo;
    }

    /**
     * Get the TabOrder annotation if present.
     *
     * @return Annotation or empty optional.
     */
    public Optional<TabOrder> getTabOrder() {
        return getClassAnnotation(TabOrder.class);
    }

    /**
     * Get Tab annotations if present.
     *
     * @return Collection of annotations.
     */
    public Collection<Tab> getTabAnnotations() {
        if (tabAnnotations == null) extractMethods();
        return tabAnnotations;
    }

    /**
     * Get the TabInfo annotations if present.
     *
     * @return List of TabInfo annotations.
     */
    public List<TabInfo> getTabInformation() {
        if (tabInformation == null) extractTabInfo();
        return tabInformation;
    }

    /**
     * Gets the extracted method utilities.
     *
     * @return Method utilities for calling the code.
     */
    public Map<ExtensionMethod.ParameterType, ExtensionMethods> getMethods() {
        if (methods == null) extractMethods();
        return methods;
    }

    /**
     * Get list of invalidated methods.
     *
     * @return List of annotations.
     */
    public List<InvalidateMethod> getInvalidateMethodAnnotations() {
        if (invalidMethods == null) extractInvalidMethods();
        return invalidMethods;
    }

    // Visible for testing
    Collection<Method> getConditionalMethods() {
        if (conditionalMethods == null) extractMethods();
        return conditionalMethods;
    }
}
