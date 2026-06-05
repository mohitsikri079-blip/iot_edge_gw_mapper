# IoT Edge Gateway Mapper

Lightweight standalone Java IoT edge gateway mapper built with Jackson, JsonPath, MVEL, SLF4J, and Logback. Generally a Gateway ingests telemetry over REST and MQTT, normalizes payloads, applies metadata-driven mappings, transforms fields, builds nested downstream JSON, and publishes to REST, MQTT, log, or multiple targets like IOT server for rule, analytics processing. Mapper provides implemention of steps : metadata-driven mappings, transforms fields, builds nested downstream JSON.

## Run

```bash
mvn clean package
```

The final executable artifact is `gateway-mapper\target\gateway-mapper-1.0.0.jar`.

A typical IOT edge gateway workflow

## REST Ingestion

```bash
curl -i -X POST http://localhost:8080/gw/ingest \
  -H "content-type: application/json" \
  -d "{\"sensor_id\":\"S1\",\"entity_id\":\"VH-100\",\"sensor_data\":{\"distance\":122,\"speed\":64,\"temperature\":33}}"
```

Base64 encoded JSON:

```bash
echo -n '{"sensor_id":"S1","entity_id":"VH-100","sensor_data":{"distance":122,"speed":64}}' | base64
curl -i -X POST http://localhost:8080/gw/ingest \
  -H "content-type: application/base64+json" \
  -d "eyJzZW5zb3JfaWQiOiJTMSIsImVudGl0eV9pZCI6IlZILTEwMCIsInNlbnNvcl9kYXRhIjp7ImRpc3RhbmNlIjoxMjIsInNwZWVkIjo2NH19"
```

Expected transformed output:

```json
{
  "vehicle": {
    "id": "VH-100",
    "parameters": {
      "distance": 122,
      "speed": 102.4,
      "temp_f": 91.4
    },
    "metadata": {
      "sourceProtocol": "rest"
    }
  }
}
```

## MQTT Ingestion

The gateway runs a Vert.x MQTT server on `mqtt.ingestPort` and accepts publish topics like `gw/device/S1/telemetry`.

```bash
mosquitto_pub -h localhost -p 1884 \
  -t gw/device/S1/telemetry \
  -m '{"distance":122,"speed":64,"entity_id":"VH-100"}'
```

## Configuration

`config/application.yaml` controls ports, MQTT broker settings, outbound publisher, and mapping directory. Mapping files are external JSON/YAML documents under `config/mappings` and are hot reloaded by default.

Outbound examples:

```yaml
outbound:
  type: rest
  endpoint: http://localhost:9000/iot/vehicle
```

```yaml
outbound:
  type: mqtt
  topic: edge/out/vehicle
```

Multiple outbound targets:

```yaml
outbound:
  targets:
    - type: rest
      endpoint: http://localhost:9000/iot/vehicle
    - type: mqtt
      topic: edge/out/vehicle
```

## Architecture of IOT Edge Gateway

```mermaid
flowchart LR
  REST["REST /gw/ingest"] --> Pipeline["TelemetryPipeline"]
  MQTT["MQTT gw/+/+/telemetry"] --> Pipeline
  Pipeline --> Decode["PayloadDecoder"]
  Decode --> Canonical["CanonicalTelemetry"]
  Canonical --> Map["DynamicMappingEngine"]
  Map --> Publish["OutboundPublisher"]
  Publish --> RESTOUT["REST"]
  Publish --> MQTTOUT["MQTT"]
  Publish --> LOG["Log"]
```

```mermaid
sequenceDiagram
  participant Device
  participant Adapter as REST/MQTT Adapter
  participant Pipeline
  participant Mapper
  participant Outbound
  Device->>Adapter: telemetry payload
  Adapter->>Pipeline: Buffer + protocol metadata
  Pipeline->>Pipeline: decode and normalize
  Pipeline->>Mapper: source JsonNode + MappingDefinition
  Mapper-->>Pipeline: transformed JsonNode
  Pipeline->>Outbound: publish
  Outbound-->>Pipeline: Future<Void>
  Pipeline-->>Adapter: transformed payload
```

## Why JsonNode

Telemetry from edge devices varies by firmware, vendor, and protocol. `JsonNode` avoids rigid POJOs and lets the gateway preserve unknown fields, dynamically extract paths, create nested target objects, and keep mappings entity-agnostic.

## Dynamic Mapping

Mappings define `source`, `target`, optional `condition`, optional chained `transformations`, and an optional final `expression`. JsonPath extracts source values. MVEL evaluates expressions using variables such as `value`, `metadata`, `traceId`, `sensorId`, `entityId`, and `entityType`. Target paths like `vehicle.parameters.distance` are created dynamically as nested `ObjectNode`s.


The mapper also has a lightweight array fallback. A mapping source such as `sensor_data.distance` can extract `[122, 123, 124]` from an array batch. For arithmetic MVEL expressions, prefer analytics preprocessing so `value` is a single numeric reading.

For true structure-to-structure conversion, the dynamic mapper supports metadata-driven array mapping. This maps each source array item into a target array item:

```json
{
  "mappingName": "vehicle_batch_mapping_v1",
  "fields": [
    {
      "source": "entity_id",
      "target": "vehicle.id"
    },
    {
      "source": "sensor_data[*]",
      "target": "vehicle.parameters[]",
      "targetMode": "array",
      "sourceAlias": "reading",
      "fields": [
        {
          "source": "distance",
          "target": "distance"
        },
        {
          "source": "speed",
          "target": "speed",
          "expression": "value * 1.6"
        },
        {
          "source": "temperature",
          "target": "temp_f",
          "expression": "(value * 9 / 5) + 32"
        }
      ]
    }
  ]
}
```

That produces:

```json
{
  "vehicle": {
    "id": "VH-100",
    "parameters": [
      {
        "distance": 122,
        "speed": 102.4,
        "temp_f": 91.4
      },
      {
        "distance": 123,
        "speed": 104.0,
        "temp_f": 93.2
      }
    ]
  }
}
```
