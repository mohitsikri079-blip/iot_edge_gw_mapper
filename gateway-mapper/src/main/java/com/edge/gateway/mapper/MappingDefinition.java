package com.edge.gateway.mapper;

import java.util.List;

/**
 * Record representing the mapping definition.
 */
public record MappingDefinition(
        String mappingName,
        String version,
        String entityType,
        List<String> requiredFields,
        List<FieldMapping> fields
) {
    public MappingDefinition {
        version = version == null || version.isBlank() ? "v1" : version;
        requiredFields = requiredFields == null ? List.of() : List.copyOf(requiredFields);
        fields = fields == null ? List.of() : List.copyOf(fields);
    }
}
