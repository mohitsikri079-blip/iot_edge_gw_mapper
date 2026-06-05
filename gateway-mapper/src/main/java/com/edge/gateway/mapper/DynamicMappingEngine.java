package com.edge.gateway.mapper;

import com.edge.gateway.canonical.CanonicalTelemetry;
import com.edge.gateway.transform.ExpressionEvaluator;
import com.edge.gateway.util.JsonSupport;
import com.edge.gateway.validation.ValidationException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.PathNotFoundException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A dynamic mapping engine for transforming JSON data based on defined mappings.
 */
public final class DynamicMappingEngine implements MappingEngine {
    private final ExpressionEvaluator expressionEvaluator;

    public DynamicMappingEngine(ExpressionEvaluator expressionEvaluator) {
        this.expressionEvaluator = expressionEvaluator;
    }

    @Override
    public JsonNode map(JsonNode source, CanonicalTelemetry telemetry, MappingDefinition definition) {
        validateDefinition(definition);
        validateRequiredFields(source, definition.requiredFields());

        ObjectNode target = JsonSupport.jsonMapper().createObjectNode();
        for (FieldMapping field : definition.fields()) {
            applyField(target, source, telemetry, field);
        }
        return target;
    }

    private void applyField(ObjectNode target, JsonNode source, CanonicalTelemetry telemetry, FieldMapping field) {
        if (isArrayMapping(field)) {
            applyArrayField(target, source, telemetry, field);
            return;
        }
        Object value = extract(source, field.source());
        Map<String, Object> variables = variables(value, source, telemetry);
        if (!expressionEvaluator.evaluateCondition(field.condition(), variables)) {
            return;
        }
        if (value == null && field.required()) {
            throw new ValidationException("Required mapping source is missing: " + field.source());
        }
        Object transformed = applyTransformations(value, field, variables);
        setTargetValue(target, field.target(), JsonSupport.jsonMapper().valueToTree(transformed));
    }

    private void applyArrayField(ObjectNode target, JsonNode source, CanonicalTelemetry telemetry, FieldMapping field) {
        List<JsonNode> items = extractNodes(source, field.source());
        if (items.isEmpty()) {
            if (field.required()) {
                throw new ValidationException("Required array mapping source is missing: " + field.source());
            }
            return;
        }
        ArrayNode array = JsonSupport.jsonMapper().createArrayNode();
        for (int index = 0; index < items.size(); index++) {
            JsonNode item = items.get(index);
            Map<String, Object> variables = variables(item, source, telemetry);
            variables.put(field.sourceAlias(), toPlainObject(item));
            variables.put("index", index);
            if (!expressionEvaluator.evaluateCondition(field.condition(), variables)) {
                continue;
            }
            ObjectNode element = JsonSupport.jsonMapper().createObjectNode();
            for (FieldMapping child : field.fields()) {
                Object childValue = extract(item, child.source());
                Map<String, Object> childVariables = variables(childValue, source, telemetry);
                childVariables.put(field.sourceAlias(), toPlainObject(item));
                childVariables.put("index", index);
                if (!expressionEvaluator.evaluateCondition(child.condition(), childVariables)) {
                    continue;
                }
                if (childValue == null && child.required()) {
                    throw new ValidationException("Required array child source is missing: " + child.source());
                }
                Object transformed = applyTransformations(childValue, child, childVariables);
                setTargetValue(element, child.target(), JsonSupport.jsonMapper().valueToTree(transformed));
            }
            array.add(element);
        }
        setTargetValue(target, field.target(), array);
    }

    private boolean isArrayMapping(FieldMapping field) {
        return "array".equalsIgnoreCase(field.targetMode())
                || field.target().endsWith("[]")
                || !field.fields().isEmpty();
    }

    private Object applyTransformations(Object value, FieldMapping field, Map<String, Object> variables) {
        Object current = value;
        List<String> chain = field.transformations();
        for (String transform : chain) {
            variables.put("value", current);
            current = expressionEvaluator.evaluate(transform, variables);
        }
        variables.put("value", current);
        return expressionEvaluator.evaluate(field.expression(), variables);
    }

    private Object extract(JsonNode source, String sourcePath) {
        if (sourcePath == null || sourcePath.isBlank()) {
            return null;
        }
        try {
            Object extracted = JsonPath.read(asJson(source), normalizeJsonPath(sourcePath));
            return normalizeExtracted(extracted);
        } catch (PathNotFoundException e) {
            return extractFromArrayParent(source, sourcePath);
        }
    }

    private List<JsonNode> extractNodes(JsonNode source, String sourcePath) {
        if (sourcePath == null || sourcePath.isBlank()) {
            return List.of();
        }
        Object extracted = extract(source, sourcePath);
        if (extracted == null) {
            return List.of();
        }
        if (extracted instanceof JsonNode node) {
            if (node.isArray()) {
                return streamArray(node);
            }
            return List.of(node);
        }
        return List.of(JsonSupport.jsonMapper().valueToTree(extracted));
    }

    private List<JsonNode> streamArray(JsonNode node) {
        List<JsonNode> values = new java.util.ArrayList<>();
        node.forEach(values::add);
        return values;
    }

    private Object extractFromArrayParent(JsonNode source, String sourcePath) {
        int lastDot = sourcePath.lastIndexOf('.');
        if (lastDot < 0) {
            return null;
        }
        JsonNode parent = nodeAt(source, sourcePath.substring(0, lastDot));
        if (!parent.isArray()) {
            return null;
        }
        String leaf = sourcePath.substring(lastDot + 1);
        ArrayNode values = JsonSupport.jsonMapper().createArrayNode();
        for (JsonNode item : parent) {
            JsonNode value = item.path(leaf);
            if (!value.isMissingNode() && !value.isNull()) {
                values.add(value);
            }
        }
        return values.isEmpty() ? null : values;
    }

    private Object normalizeExtracted(Object extracted) {
        if (extracted instanceof Map<?, ?> || extracted instanceof List<?>) {
            return JsonSupport.jsonMapper().valueToTree(extracted);
        }
        return extracted;
    }

    private void setTargetValue(ObjectNode root, String path, JsonNode value) {
        if (path == null || path.isBlank()) {
            throw new MappingException("Target path is required");
        }
        String[] parts = path.split("\\.");
        ObjectNode cursor = root;
        for (int i = 0; i < parts.length - 1; i++) {
            String part = normalizeTargetPart(parts[i]);
            JsonNode next = cursor.get(part);
            if (!(next instanceof ObjectNode)) {
                next = JsonSupport.jsonMapper().createObjectNode();
                cursor.set(part, next);
            }
            cursor = (ObjectNode) next;
        }
        cursor.set(normalizeTargetPart(parts[parts.length - 1]), value == null ? cursor.nullNode() : value);
    }

    private String normalizeTargetPart(String part) {
        return part.endsWith("[]") ? part.substring(0, part.length() - 2) : part;
    }

    private Map<String, Object> variables(Object value, JsonNode source, CanonicalTelemetry telemetry) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("value", value);
        variables.put("source", toPlainObject(source));
        variables.put("metadata", toPlainObject(telemetry.metadata()));
        variables.put("traceId", telemetry.traceId());
        variables.put("sensorId", telemetry.sensorId());
        variables.put("entityId", telemetry.entityId());
        variables.put("entityType", telemetry.entityType());
        return variables;
    }

    private Object toPlainObject(JsonNode node) {
        return JsonSupport.jsonMapper().convertValue(node, Object.class);
    }

    private void validateDefinition(MappingDefinition definition) {
        if (definition == null) {
            throw new MappingException("Mapping definition is required");
        }
        if (definition.mappingName() == null || definition.mappingName().isBlank()) {
            throw new MappingException("Mapping definition must have mappingName");
        }
        if (definition.fields() == null || definition.fields().isEmpty()) {
            throw new MappingException("Mapping definition must contain at least one field");
        }
        for (FieldMapping field : definition.fields()) {
            if (field.target() == null || field.target().isBlank()) {
                throw new MappingException("Every field mapping must define target");
            }
            if (isArrayMapping(field) && field.fields().isEmpty()) {
                throw new MappingException("Array mapping must define nested fields: " + field.target());
            }
        }
    }

    private void validateRequiredFields(JsonNode source, List<String> requiredFields) {
        for (String required : requiredFields) {
            if (extract(source, required) == null) {
                throw new ValidationException("Required source field is missing: " + required);
            }
        }
    }

    private String normalizeJsonPath(String sourcePath) {
        return sourcePath.startsWith("$") ? sourcePath : "$." + sourcePath;
    }

    private JsonNode nodeAt(JsonNode node, String path) {
        JsonNode cursor = node;
        for (String part : path.split("\\.")) {
            if (cursor == null || cursor.isMissingNode()) {
                return cursor;
            }
            cursor = cursor.path(part);
        }
        return cursor;
    }

    private String asJson(JsonNode node) {
        try {
            return JsonSupport.jsonMapper().writeValueAsString(node);
        } catch (JsonProcessingException e) {
            throw new MappingException("Could not serialize source payload for JsonPath evaluation", e);
        }
    }
}
