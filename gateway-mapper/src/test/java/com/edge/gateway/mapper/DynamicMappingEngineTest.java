package com.edge.gateway.mapper;

import com.edge.gateway.canonical.CanonicalTelemetry;
import com.edge.gateway.transform.MvelExpressionEvaluator;
import com.edge.gateway.util.JsonSupport;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DynamicMappingEngineTest {
    @Test
    void mapsNestedTargetsAndEvaluatesExpressions() throws Exception {
        JsonNode source = JsonSupport.jsonMapper().readTree("""
                {
                  "sensor_id": "S1",
                  "entity_id": "VH-100",
                  "sensor_data": {
                    "distance": 122,
                    "speed": 64,
                    "temperature": 33
                  }
                }
                """);
        CanonicalTelemetry telemetry = CanonicalTelemetry.builder()
                .sensorId("S1")
                .entityId("VH-100")
                .entityType("Vehicle")
                .metadata("protocol", "rest")
                .build();
        MappingDefinition definition = new MappingDefinition(
                "vehicle_mapping_v1",
                "v1",
                "Vehicle",
                List.of("entity_id"),
                List.of(
                        new FieldMapping("entity_id", "vehicle.id", null, null, null, true),
                        new FieldMapping("sensor_data.distance", "vehicle.parameters.distance", null, null, null, false),
                        new FieldMapping("sensor_data.speed", "vehicle.parameters.speed", "value * 1.6", null, null, false),
                        new FieldMapping("sensor_data.temperature", "vehicle.parameters.temp_f", "(value * 9 / 5) + 32", "value != null", null, false)
                ));

        JsonNode mapped = new DynamicMappingEngine(new MvelExpressionEvaluator()).map(source, telemetry, definition);
        System.out.println("Field to Field Mapping :"+ mapped.toString());
        assertEquals("VH-100", mapped.path("vehicle").path("id").asText());
        assertEquals(122, mapped.path("vehicle").path("parameters").path("distance").asInt());
        assertEquals(102.4, mapped.path("vehicle").path("parameters").path("speed").asDouble(), 0.001);
        assertEquals(91.4, mapped.path("vehicle").path("parameters").path("temp_f").asDouble(), 0.001);
    }

    @Test
    void extractsArrayChildValuesWhenSourcePathUsesObjectStyle() throws Exception {
        JsonNode source = JsonSupport.jsonMapper().readTree("""
                {
                  "sensor_data": [
                    { "distance": 122, "speed": 64 },
                    { "distance": 123, "speed": 64 },
                    { "distance": 124, "speed": 64 }
                  ]
                }
                """);
        MappingDefinition definition = new MappingDefinition(
                "array_mapping_v1",
                "v1",
                "Vehicle",
                List.of(),
                List.of(new FieldMapping("sensor_data.distance", "vehicle.distances", null, null, null, false)));

        JsonNode mapped = new DynamicMappingEngine(new MvelExpressionEvaluator())
                .map(source, CanonicalTelemetry.builder().build(), definition);
        System.out.println("Array Object to Array Field Mapping :"+ mapped.toString());
        assertEquals(122, mapped.path("vehicle").path("distances").get(0).asInt());
        assertEquals(123, mapped.path("vehicle").path("distances").get(1).asInt());
        assertEquals(124, mapped.path("vehicle").path("distances").get(2).asInt());
    }

    @Test
    void mapsSourceArrayToTargetArrayUsingNestedMetadata() throws Exception {
        JsonNode source = JsonSupport.jsonMapper().readTree("""
                {
                  "sensor_id": "S1",
                  "entity_id": "VH-100",
                  "sensor_data": [
                    { "distance": 122, "speed": 64, "temperature": 33 },
                    { "distance": 123, "speed": 65, "temperature": 34 }
                  ]
                }
                """);
        MappingDefinition definition = new MappingDefinition(
                "vehicle_batch_mapping_v1",
                "v1",
                "Vehicle",
                List.of("entity_id", "sensor_data"),
                List.of(
                        new FieldMapping("entity_id", "vehicle.id", null, null, null, true),
                        new FieldMapping(
                                "sensor_data[*]",
                                "vehicle.parameters[]",
                                null,
                                null,
                                null,
                                true,
                                "reading",
                                "array",
                                List.of(
                                        new FieldMapping("distance", "distance", null, null, null, false),
                                        new FieldMapping("speed", "speed", "value * 1.6", null, null, false),
                                        new FieldMapping("temperature", "temp_f", "(value * 9 / 5) + 32", "value != null", null, false)
                                )
                        )
                ));

        JsonNode mapped = new DynamicMappingEngine(new MvelExpressionEvaluator())
                .map(source, CanonicalTelemetry.builder().build(), definition);
        System.out.println("Array to Array Mapping :"+ mapped.toString());

        assertEquals("VH-100", mapped.path("vehicle").path("id").asText());
        assertEquals(2, mapped.path("vehicle").path("parameters").size());
        assertEquals(122, mapped.path("vehicle").path("parameters").get(0).path("distance").asInt());
        assertEquals(102.4, mapped.path("vehicle").path("parameters").get(0).path("speed").asDouble(), 0.001);
        assertEquals(91.4, mapped.path("vehicle").path("parameters").get(0).path("temp_f").asDouble(), 0.001);
        assertEquals(123, mapped.path("vehicle").path("parameters").get(1).path("distance").asInt());
        assertEquals(104.0, mapped.path("vehicle").path("parameters").get(1).path("speed").asDouble(), 0.001);
        assertEquals(93.2, mapped.path("vehicle").path("parameters").get(1).path("temp_f").asDouble(), 0.001);
    }
}
