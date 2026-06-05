package com.edge.gateway.config;

public record MappingConfig(String directory, String defaultMapping, boolean hotReload, long reloadIntervalMs) {
}
