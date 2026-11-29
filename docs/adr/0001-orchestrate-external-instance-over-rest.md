# ADR-0001: Orchestrate an external NiFi instance over REST

- **Status:** Accepted
- **Date:** 2026-11-29

## Context

Apache NiFi is a standalone server with its own runtime: an embedded Jetty, isolated NAR classloaders, `nifi.properties`, and the FlowFile, content, and provenance repositories. Running it inside a Spring Boot application would clash with both the Spring classpath and NiFi's classloader isolation, and the NiFi project does not support it.

Everything the NiFi web UI does goes through the REST API under `/nifi-api`.

## Decision

The starter auto-configures a **client** that talks to an external NiFi instance through its REST API. It never embeds, starts, or configures the NiFi process.

This is the model used by Spring Boot's own integrations, such as Redis, Elasticsearch, or Kafka: the starter configures access to a service, and the service runs on its own.

## Consequences

- Applications can monitor and orchestrate NiFi (status, start/stop, enable/disable) with no NiFi internals on their classpath.
- The starter depends only on the REST contract. Changes to that contract between NiFi versions must be tracked (see ADR-0004).
- FlowFile-level processing, custom processors, and NAR packaging are out of scope.
