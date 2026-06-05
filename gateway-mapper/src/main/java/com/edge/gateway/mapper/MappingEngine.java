package com.edge.gateway.mapper;

import com.edge.gateway.canonical.CanonicalTelemetry;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * Interface for mapping engine.
 */

public interface MappingEngine {
    /**
     * Maps source JSON to target structure based on the provided mapping definition and telemetry context.
     * @param source The source JSON node.
     * @param telemetry The canonical telemetry object.
     * @param definition The mapping definition.
     * @return The mapped JSON node.
     */
    JsonNode map(JsonNode source, CanonicalTelemetry telemetry, MappingDefinition definition);
}
