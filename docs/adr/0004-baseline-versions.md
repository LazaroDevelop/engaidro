# ADR-0004: Baseline versions

- **Status:** Accepted
- **Date:** 2026-11-29

## Decision

| Component | Version | Reason |
|---|---|---|
| Java | 21 | LTS and the minimum for current NiFi 2.x tooling |
| Spring Boot | 4.1.2 | Current release line |
| Maven | 3.9.x, through the Maven Wrapper | Reproducible builds |
| Apache NiFi | 2.x, tested against 2.13.0 (`apache/nifi:2.13.0`) | NiFi 1.x has reached end of life |

## Consequences

- Spring Boot 4 split auto-configuration into technology modules. For example, `HealthIndicator` lives in `org.springframework.boot.health.contributor` (module `spring-boot-health`). Material written for Spring Boot 3.x does not apply as-is.
- NiFi 1.x is not supported.
- Integration tests pin the NiFi image tag. Moving to a newer NiFi version is an explicit change.
