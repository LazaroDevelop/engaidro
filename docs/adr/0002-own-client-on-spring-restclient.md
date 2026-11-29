# ADR-0002: Own client on Spring `RestClient`

- **Status:** Accepted
- **Date:** 2026-11-29

## Context

A survey in November 2026 found no Spring Boot starter for Apache NiFi, on Maven Central or on GitHub. The Java clients that exist are:

| Option | Notes |
|---|---|
| `org.apache.nifi:nifi-toolkit-client` (2.13.0) | Official. Built on Jersey/JAX-RS and pulls in `nifi-client-dto`, `nifi-framework-api`, and NiFi security modules. It is a second HTTP stack next to Spring's and is tied to an exact NiFi version. |
| `io.datadynamics:nifi-client-v2` | Generated from the OpenAPI spec and covers NiFi 2.x. Uses OkHttp and Gson, so it does not fit Spring's Jackson and HTTP client infrastructure. Very little community adoption. |
| swagger-generated clients (simplesteph, hermannpencole, samuel-davis) | Target NiFi 1.x and are unmaintained. |

The Python ecosystem has `nipyapi`, which shows the demand for this kind of library. Java has nothing equivalent built for Spring.

## Decision

Write a small client on Spring Framework's `RestClient`, with its own immutable record model that covers only the fields the API uses (an anti-corruption layer).

## Consequences

- One HTTP stack: the client reuses Spring Boot's HTTP client factories, SSL bundles, Jackson, and observability.
- The public API stays small and stable. Unknown JSON fields are ignored, so additive changes in NiFi do not break it.
- Every endpoint we support has to be written and tested by us. Scope is kept deliberately narrow (see the README's Scope section).
- The client knows nothing about Spring Boot and can be used on its own.
- The client owns its Jackson 3 `JsonMapper` (`tools.jackson.databind`, the version Spring Boot 4 ships), so the NiFi wire format does not depend on the application's Jackson settings.

## Observed NiFi 2.13 behavior the client handles

These came from exercising a real `apache/nifi:2.13.0` container. They are covered by integration tests (`NifiClientIT`):

| Situation | NiFi response | Client behavior |
|---|---|---|
| Wrong single-user credentials at `POST /access/token` | **400**, not 401 | `NifiAuthenticationException` |
| Stale revision from another client | **400** with "is not the most up-to-date revision", not 409 | `NifiConflictException`, retried once with a fresh revision |
| `Host` header not listed in `nifi.web.proxy.host` | **421** (Misdirected Request) | `NifiApiException` with status 421 |
| Expired or invalid JWT | 401 | Token dropped, fetched again, request retried once |
| Enabling an already enabled controller service | 200 | Idempotent, no error |
| `PUT /flow/process-groups/root` with the `root` alias in the body | Rejected (body id must match) | The client resolves the real root id first |
| Error bodies | `text/plain`, ISO-8859-1 | Kept in `NifiApiException#getResponseBody()` |
