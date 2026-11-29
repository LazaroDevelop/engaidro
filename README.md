# EngAidro

**Spring Boot starter for [Apache NiFi](https://nifi.apache.org/)**

> **Status:** feature-complete for v0.1, not released yet. Try it with the [sample application](engaidro-sample/README.md).

EngAidro auto-configures a client that orchestrates a running Apache NiFi instance through its REST API.

Add one dependency and set a base URL. You then get an injectable `NifiClient`, a NiFi health indicator for Actuator, and clear startup diagnostics when NiFi can't be reached.

```java
@RestController
class PipelineController {

    private final NifiClient nifi;

    PipelineController(NifiClient nifi) {
        this.nifi = nifi;
    }

    @PostMapping("/pipelines/{id}/start")
    void start(@PathVariable String id) {
        nifi.processGroups().start(id);
    }
}
```

## Scope

EngAidro manages the **control plane** of NiFi: it does from code what the NiFi web UI does by hand.

| In scope (v0.1) | Out of scope |
|---|---|
| System info and flow status | FlowFile processing |
| Start / stop process groups | Custom processors and NAR bundles |
| Enable / disable controller services | Site-to-Site |
| Authentication: none, single-user, bearer token, mTLS | Embedding NiFi inside the Spring application |
| Actuator health indicator | NiFi Registry and flow deployment (see [Roadmap](#roadmap)) |
| Startup failure analyzers | |

NiFi always runs as its own process. EngAidro configures a client inside your application; it never starts or configures NiFi itself. See [ADR-0001](docs/adr/0001-orchestrate-external-instance-over-rest.md).

## Modules

```
engaidro/                                  parent POM (versions, module list)
├── engaidro-client/                       NiFi REST API client; no Spring Boot dependency
├── engaidro-spring-boot-autoconfigure/    @AutoConfiguration, properties, health, failure analyzers
├── engaidro-spring-boot-starter/          dependency aggregator (jar without code)
└── engaidro-sample/                       example REST application + Docker Compose NiFi
```

Dependencies point inward: `sample → starter → autoconfigure → client`. See [ADR-0003](docs/adr/0003-module-layout.md).

## Getting started

Until the first release is published, install the modules locally with `./mvnw install -DskipTests`. Then add the
starter:

```xml
<dependency>
    <groupId>io.github.lazarodevelop</groupId>
    <artifactId>engaidro-spring-boot-starter</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

Point it at NiFi and trust NiFi's certificate:

```yaml
spring:
  ssl:
    bundle:
      pem:
        nifi:
          truststore:
            certificate: classpath:nifi.pem    # NiFi's certificate, or the CA that issued it

engaidro:
  base-url: https://localhost:8443/nifi-api    # required
  auth:
    type: single-user                          # none | single-user | bearer | mtls
    username: admin
    password: ${NIFI_PASSWORD}
  ssl:
    bundle: nifi                               # name of the spring.ssl.bundle entry above
```

Inject `NifiClient` wherever you need it. If Actuator is present, `/actuator/health` gains a `nifi` component.

### All properties

| Property | Default | Description |
|---|---|---|
| `engaidro.enabled` | `true` | Turns EngAidro off without removing the dependency |
| `engaidro.base-url` | — | NiFi REST API URL; `/nifi-api` is appended if the URL has no path |
| `engaidro.auth.type` | `none` | `none`, `single-user`, `bearer` or `mtls` |
| `engaidro.auth.username` / `password` | — | Single-user credentials |
| `engaidro.auth.token` | — | Bearer token |
| `engaidro.ssl.bundle` | — | Spring Boot SSL bundle with NiFi's trust material (and the client key for `mtls`) |
| `engaidro.connect-timeout` | `5s` | Maximum time to connect |
| `engaidro.read-timeout` | `30s` | Maximum time to wait for a response |
| `engaidro.client-id` | `engaidro-${spring.application.name}` | Author NiFi records for changes |
| `engaidro.startup.verify-connection` | `false` | Call NiFi during startup and fail with an explanation if it cannot be used |
| `management.health.nifi.enabled` | `true` | NiFi health indicator |

### Customizing

- Declare your own `NifiClient` bean and the auto-configured one backs off.
- Declare a `NifiClientBuilderCustomizer` bean to adjust the client (headers, interceptors) without replacing it.
- Declare a `NifiConnectionDetails` bean to take the URL and credentials from somewhere other than properties.
- `RestClientCustomizer` beans and Spring Boot's HTTP client observations apply to NiFi calls as well.

### When something is wrong

With `engaidro.startup.verify-connection=true`, misconfiguration stops the application with an explanation instead
of a stack trace. Untrusted or mismatched certificates, refused connections, timeouts, wrong credentials, missing
permissions, and host names or ports NiFi does not accept are all covered. For example:

```
Description:
Apache NiFi at 'https://localhost:8443/nifi-api' presented a TLS certificate that this application does not
trust. NiFi generates a self-signed certificate unless it is given one.

Action:
Trust NiFi's certificate with an SSL bundle and reference the bundle from EngAidro, for example:
    spring.ssl.bundle.pem.nifi.truststore.certificate=classpath:nifi.pem
    engaidro.ssl.bundle=nifi
```

## Requirements

| Component | Version |
|---|---|
| Java | 21+ |
| Spring Boot | 4.1.x |
| Apache NiFi | 2.x (developed against 2.13.0) |

See [ADR-0004](docs/adr/0004-baseline-versions.md).

## Roadmap

- **v0.1** — client, auto-configuration, health indicator, failure analyzers, sample app.
- **Later** — parameter contexts, queue management, flow deployment, Testcontainers `@ServiceConnection` support.
- **Under evaluation** — asynchronous client and broker-driven commands. See [ADR-0005](docs/adr/0005-asynchronous-and-messaging-support.md).

## Architecture decisions

| ADR | Title | Status |
|---|---|---|
| [0001](docs/adr/0001-orchestrate-external-instance-over-rest.md) | Orchestrate an external NiFi instance over REST | Accepted |
| [0002](docs/adr/0002-own-client-on-spring-restclient.md) | Own client on Spring `RestClient` | Accepted |
| [0003](docs/adr/0003-module-layout.md) | Module layout | Accepted |
| [0004](docs/adr/0004-baseline-versions.md) | Baseline versions | Accepted |
| [0005](docs/adr/0005-asynchronous-and-messaging-support.md) | Asynchronous and messaging support | Proposed |
| [0006](docs/adr/0006-project-name-and-trademarks.md) | Project name and trademark usage | Accepted |

## License

Licensed under the [Apache License, Version 2.0](LICENSE).

## Acknowledgements

The module structure follows the approach Patrick Baumgartner presents in his talk *Demystifying Spring Boot Magic*.

## Trademarks

Apache, Apache NiFi, and NiFi are trademarks of the [Apache Software Foundation](https://www.apache.org/). Spring and Spring Boot are trademarks of Broadcom Inc. and/or its subsidiaries. EngAidro is an independent community project and is not affiliated with, endorsed by, or sponsored by either organization.
