package com.edge.gateway.mapper;

import com.edge.gateway.util.JsonSupport;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registry for managing mapping definitions.
 */
public final class MappingRegistry {
    private final ConcurrentHashMap<String, MappingDefinition> mappings = new ConcurrentHashMap<>();

    public void loadDirectory(Path directory) {
        if (!Files.isDirectory(directory)) {
            throw new MappingException("Mapping directory does not exist: " + directory);
        }
        try (var files = Files.list(directory)) {
            files.filter(Files::isRegularFile)
                    .filter(this::isMappingFile)
                    .forEach(this::loadFile);
        } catch (IOException e) {
            throw new MappingException("Failed to list mapping directory: " + directory, e);
        }
    }

    public MappingDefinition get(String mappingName) {
        MappingDefinition mapping = mappings.get(mappingName);
        if (mapping == null) {
            throw new MappingException("No mapping loaded with name: " + mappingName);
        }
        return mapping;
    }

    public Collection<MappingDefinition> all() {
        return mappings.values();
    }

    private void loadFile(Path path) {
        try {
            ObjectMapper mapper = path.toString().toLowerCase(Locale.ROOT).endsWith(".json")
                    ? JsonSupport.jsonMapper()
                    : JsonSupport.yamlMapper();
            MappingDefinition mapping = mapper.readValue(path.toFile(), MappingDefinition.class);
            mappings.put(mapping.mappingName(), mapping);
        } catch (IOException e) {
            throw new MappingException("Failed to load mapping file: " + path, e);
        }
    }

    private boolean isMappingFile(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".json") || name.endsWith(".yaml") || name.endsWith(".yml");
    }
}
