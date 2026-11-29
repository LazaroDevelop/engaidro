# ADR-0003: Module layout

- **Status:** Accepted
- **Date:** 2026-11-29

## Context

Spring Boot recommends splitting a starter into an `autoconfigure` module, which holds the logic, and a `starter` module, which only aggregates dependencies. Third-party modules should be named `{project}-spring-boot-autoconfigure` and `{project}-spring-boot-starter`. Names that start with `spring-boot` are reserved for Spring Boot itself.

We also have no reusable client library to configure (see ADR-0002). The project name is EngAidro (see ADR-0006).

## Decision

| Module | Contents | Depends on |
|---|---|---|
| `engaidro-client` | `NifiClient` facade, API groups, authentication strategies, model records, exception hierarchy | `spring-web`, Jackson |
| `engaidro-spring-boot-autoconfigure` | `EngaidroProperties`, `NifiConnectionDetails`, `NifiAutoConfiguration`, `NifiHealthAutoConfiguration`, failure analyzers, configuration metadata | `engaidro-client`, Spring Boot; Actuator and health are optional |
| `engaidro-spring-boot-starter` | POM only | autoconfigure, client, Spring Boot starters |
| `engaidro-sample` | Example app, Docker Compose file, end-to-end test | starter |

Maven coordinates: groupId `io.github.lazarodevelop`. The version comes from the parent POM.

Package roots:

- `io.github.lazarodevelop.engaidro.client` (`api`, `auth`, `model`, `exception`, `internal`)
- `io.github.lazarodevelop.engaidro.autoconfigure` (`health`, `diagnostics`)

Configuration properties use the `engaidro.*` prefix. Spring Boot recommends a namespace the project owns, and `nifi.*` is not ours. The one exception is the health indicator toggle, `management.health.nifi.enabled`, which follows Spring Boot's convention of naming health indicators after the service they check.

Types that model NiFi concepts keep NiFi in their names, such as `NifiClient` and `NifiHealthIndicator`. This describes what they connect to and is not product branding (see ADR-0006).

Registration files in `engaidro-spring-boot-autoconfigure`:

- `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` lists the auto-configurations.
- `META-INF/spring.factories` lists the `FailureAnalyzer` implementations.
- `META-INF/additional-spring-configuration-metadata.json` adds value hints, such as the allowed `engaidro.auth.type` values.

## Consequences

- Dependencies point inward. The client can be tested and used without Spring Boot.
- Every bean the auto-configuration creates is `@ConditionalOnMissingBean`, so applications can replace any of them.
- `NifiConnectionDetails` follows Spring Boot's `ConnectionDetails` pattern, which leaves room for Testcontainers and Docker Compose service connections later. Because a custom `NifiConnectionDetails` bean makes `engaidro.base-url` unnecessary, the "base URL is required" check lives in `PropertiesNifiConnectionDetails`, not in the properties validation. It throws Spring Boot's `InvalidConfigurationPropertyValueException`, which Boot's own failure analyzer reports.
- `NifiAutoConfiguration` runs after Spring Boot's `SslAutoConfiguration` and `RestClientAutoConfiguration`. It starts from Boot's `RestClient.Builder` when one exists, so `RestClientCustomizer` beans and HTTP client observations apply to NiFi calls too.
