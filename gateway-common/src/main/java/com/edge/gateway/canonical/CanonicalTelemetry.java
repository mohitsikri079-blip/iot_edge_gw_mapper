package com.edge.gateway.canonical;

import com.edge.gateway.util.JsonSupport;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * A canonical representation of telemetry data.
 * @param traceId A unique identifier for the telemetry trace.
 * @param sensorId The identifier of the sensor that produced the telemetry.
 * @param entityId The identifier of the entity associated with the telemetry.
 * @param entityType The type of the entity (e.g., "Device", "Asset").
 * @param payload The actual telemetry data as a JSON node.
 * @param metadata Additional metadata about the telemetry, stored as key-value pairs in a JSON object.
 * @param receivedAt The timestamp when the telemetry was received, in ISO-8601 format.      
 */ 
public record CanonicalTelemetry(
        String traceId,
        String sensorId,
        String entityId,
        String entityType,
        JsonNode payload,
        ObjectNode metadata,
        Instant receivedAt
) {
    public ObjectNode asJson() {
        ObjectNode root = JsonSupport.jsonMapper().createObjectNode();
        root.put("traceId", traceId);
        root.put("sensorId", sensorId);
        root.put("entityId", entityId);
        root.put("entityType", entityType);
        root.set("payload", payload);
        root.set("metadata", metadata);
        root.put("receivedAt", receivedAt.toString());
        return root;
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * A builder for creating instances of {@link CanonicalTelemetry}.
     */
    public static final class Builder {
        private String traceId = UUID.randomUUID().toString();
        private String sensorId;
        private String entityId;
        private String entityType = "Telemetry";
        private JsonNode payload = JsonSupport.jsonMapper().createObjectNode();
        private final ObjectNode metadata = JsonSupport.jsonMapper().createObjectNode();
        private Instant receivedAt = Instant.now();

        public Builder traceId(String traceId) {
            if (traceId != null && !traceId.isBlank()) {
                this.traceId = traceId;
            }
            return this;
        }

        public Builder sensorId(String sensorId) {
            this.sensorId = sensorId;
            return this;
        }

        public Builder entityId(String entityId) {
            this.entityId = entityId;
            return this;
        }

        public Builder entityType(String entityType) {
            if (entityType != null && !entityType.isBlank()) {
                this.entityType = entityType;
            }
            return this;
        }

        public Builder payload(JsonNode payload) {
            if (payload != null) {
                this.payload = payload;
            }
            return this;
        }

        public Builder metadata(String key, String value) {
            if (value != null) {
                metadata.put(key, value);
            }
            return this;
        }

        public Builder metadata(Map<String, String> values) {
            values.forEach(this::metadata);
            return this;
        }

        public CanonicalTelemetry build() {
            return new CanonicalTelemetry(traceId, sensorId, entityId, entityType, payload, metadata, receivedAt);
        }
    }
}
