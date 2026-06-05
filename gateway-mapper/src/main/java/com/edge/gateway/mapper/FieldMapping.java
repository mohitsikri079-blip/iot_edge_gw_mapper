package com.edge.gateway.mapper;

import java.util.List;

/**
 * Record representing the field mapping definition.
 */
public record FieldMapping(
        String source,
        String target,
        String expression,
        String condition,
        List<String> transformations,
        boolean required,
        String sourceAlias,
        String targetMode,
        List<FieldMapping> fields
) {
    public FieldMapping {
        transformations = transformations == null ? List.of() : List.copyOf(transformations);
        sourceAlias = sourceAlias == null || sourceAlias.isBlank() ? "item" : sourceAlias;
        targetMode = targetMode == null || targetMode.isBlank() ? "value" : targetMode;
        fields = fields == null ? List.of() : List.copyOf(fields);
    }

    /**
     * Creates a new FieldMapping instance with default values for optional parameters.
     *
     * @param source The source field name.
     * @param target The target field name.
     * @param expression The expression for the field mapping.
     * @param condition The condition for the field mapping.
     * @param transformations The list of transformations for the field mapping.
     * @param required Indicates if the field is required.
     */
    public FieldMapping(String source, String target, String expression, String condition, List<String> transformations, boolean required) {
        this(source, target, expression, condition, transformations, required, "item", "value", List.of());
    }
}
