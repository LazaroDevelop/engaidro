# EngAidro

**Spring Boot starter for [Apache NiFi](https://nifi.apache.org/)**

[![Build](https://github.com/LazaroDevelop/engaidro/actions/workflows/build.yml/badge.svg?branch=develop)](https://github.com/LazaroDevelop/engaidro/actions/workflows/build.yml)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](LICENSE)
![Java](https://img.shields.io/badge/Java-21%2B-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1-brightgreen)
![Apache NiFi](https://img.shields.io/badge/Apache%20NiFi-2.x-728e9b)

> **Status:** feature-complete for v0.1, not released yet.

EngAidro lets a Spring Boot application **control a running Apache NiFi**: read its status, start and stop process
groups, and enable or disable controller services. Add one dependency and a few properties, then inject a ready-to-use
`NifiClient`:

```java
@Service
class PipelineService {

    private final NifiClient nifi;

    PipelineService(NifiClient nifi) {      // created for you by EngAidro
        this.nifi = nifi;
    }

    void restartIngestion(String processGroupId) {
        nifi.processGroups().stop(processGroupId);
        nifi.processGroups().start(processGroupId);
    }
}
```

## Documentation

| Document | Read it when |
|---|---|
| **[User guide](docs/user-guide.md)** | You want to install EngAidro and use it, step by step, starting from zero |
| **[How it works](docs/how-it-works.md)** | You want to understand how a Spring Boot starter works and how EngAidro is built, with diagrams |
| [Sample application](engaidro-sample/README.md) | You want to try EngAidro against a local NiFi in five minutes |
| [Architecture decisions](docs/adr/) | You want to know why something was designed the way it is |
| [Changelog](CHANGELOG.md) | You want to know what changed in each version |

## Table of contents

- [What problem does it solve?](#what-problem-does-it-solve)
- [What you get](#what-you-get)
- [How it works, in one picture](#how-it-works-in-one-picture)
- [Quick start](#quick-start)
- [Using the client](#using-the-client)
- [Configuration](#configuration)
- [Customizing](#customizing)
- [When something goes wrong](#when-something-goes-wrong)
- [Architecture](#architecture)
- [Scope](#scope)
- [Requirements](#requirements)
- [State of the art](#state-of-the-art)
- [Roadmap and ideas for contributors](#roadmap-and-ideas-for-contributors)
- [Contributing](#contributing)
- [License, acknowledgements and trademarks](#license)

## What problem does it solve?

Apache NiFi moves and transforms data through **flows** that you draw in its web UI. Everything that UI does goes
through NiFi's REST API, so other programs can drive NiFi too: start a flow after a deployment, stop it during
maintenance, check that it is healthy.

Doing that by hand from a Java application means writing the same plumbing every time:

| You would have to... | EngAidro does it for you |
|---|---|
| Log in to NiFi, cache the access token and renew it when it expires | `engaidro.auth.*` properties |
| Make Java trust NiFi's self-signed TLS certificate | One Spring Boot SSL bundle, referenced by name |
| Read a component's *revision* before changing it, and retry when someone else changed it | Built into every operation |
| Turn HTTP errors, HTML error pages and I/O failures into something meaningful | Typed exceptions (`NifiNotFoundException`, ...) |
| Expose NiFi's state to monitoring | A `nifi` health indicator in `/actuator/health` |
| Find out why the connection fails | Startup failure messages that say what is wrong and how to fix it |

A survey of Maven Central and GitHub in November 2026 found no Spring Boot starter for NiFi. See
[state of the art](#state-of-the-art).

## What you get

- An injectable **`NifiClient`**, auto-configured from `engaidro.*` properties.
- **Authentication**: none, NiFi single-user (username and password), bearer token, or mutual TLS.
- **TLS** through standard Spring Boot SSL bundles.
- A **health indicator** for Spring Boot Actuator.
- **Startup verification** and **failure analyzers** that explain connection, certificate, credential and
  host-name problems.
- **IDE auto-completion** for every property.
- A client that also works **without Spring Boot**.
- Everything can be **replaced or customized** with your own beans.

## How it works, in one picture

```mermaid
flowchart LR
    subgraph app["Your Spring Boot application"]
        code["Your code<br/>(@Service, @RestController...)"]
        client["NifiClient<br/>created by EngAidro"]
        health["/actuator/health<br/>nifi: UP"]
        code -->|"start / stop / enable"| client
        health -.->|uses| client
    end
    subgraph nifi["Apache NiFi (separate process)"]
        api["REST API<br/>/nifi-api"]
        ui["Web UI"]
        flows["Your flows"]
        ui --> api --> flows
    end
    client -->|"HTTPS + token"| api
```

NiFi keeps running on its own. EngAidro only configures, inside your application, the client that talks to it. The
[How it works](docs/how-it-works.md) document explains every step of what happens at startup.

## Quick start

The [user guide](docs/user-guide.md) covers each step in detail, including how to set up Linux, Windows or macOS
and how to get NiFi's certificate.

**1. Log in to GitHub Packages.** EngAidro is published to
[GitHub Packages](https://github.com/LazaroDevelop/engaidro/packages), not to Maven Central yet. GitHub asks for
a login even for public packages: create a classic token with only the `read:packages` scope, put it in the
`GITHUB_USER` and `GITHUB_TOKEN` environment variables, and add a server to `~/.m2/settings.xml`:

```xml
<server>
    <id>github-engaidro</id>
    <username>${env.GITHUB_USER}</username>
    <password>${env.GITHUB_TOKEN}</password>
</server>
```

The [user guide](docs/user-guide.md#3-install-engaidro) shows each step, and how to build EngAidro yourself
instead, with no token.

**2. Add the repository and the starter** to your application's `pom.xml`:

```xml
<repositories>
    <repository>
        <id>github-engaidro</id>
        <url>https://maven.pkg.github.com/LazaroDevelop/engaidro</url>
    </repository>
</repositories>
```

```xml
<dependency>
    <groupId>io.github.lazarodevelop</groupId>
    <artifactId>engaidro-spring-boot-starter</artifactId>
    <version>0.1.1</version>
</dependency>
```

**3. Configure it** in `application.yml`:

```yaml
spring:
  ssl:
    bundle:
      pem:
        nifi:
          truststore:
            certificate: classpath:nifi.pem    # NiFi's certificate, or the CA that issued it

engaidro:
  base-url: https://localhost:8443/nifi-api
  auth:
    type: single-user
    username: admin
    password: ${NIFI_PASSWORD}                 # from an environment variable, never hard-coded
  ssl:
    bundle: nifi
  startup:
    verify-connection: true                    # fail fast, with an explanation, if NiFi cannot be used
```

**4. Inject `NifiClient`** and use it. If your application has Actuator, `/actuator/health` now includes `nifi`.

## Using the client

```java
// The instance as a whole
NifiAbout about = nifi.system().about();              // about.version() -> "2.13.0"
FlowStatus status = nifi.system().status();           // running / stopped / invalid counts, queued FlowFiles

// Process groups ("root" is an alias for the top-level group)
List<ProcessGroup> pipelines = nifi.processGroups().children("root");
ProcessGroup group = nifi.processGroups().get(groupId);
nifi.processGroups().start(groupId);
nifi.processGroups().stop(groupId);

// Controller services (enabling is asynchronous: the state is usually ENABLING right after the call)
List<ControllerService> services = nifi.controllerServices().listByProcessGroup(groupId);
ControllerService service = nifi.controllerServices().enable(serviceId);
nifi.controllerServices().disable(serviceId);
```

Every failure is a subclass of `NifiClientException`:

| Exception | When |
|---|---|
| `NifiConnectionException` | NiFi cannot be reached: refused, timeout, unknown host, untrusted certificate |
| `NifiAuthenticationException` | Wrong credentials (401), missing permissions (403) |
| `NifiNotFoundException` | The component does not exist (404) |
| `NifiConflictException` | Someone modified the component at the same time |
| `NifiApiException` | Any other HTTP error; `getStatusCode()` and `getReason()` give the details |

## Configuration

| Property | Default | Description |
|---|---|---|
| `engaidro.enabled` | `true` | Turns EngAidro off without removing the dependency |
| `engaidro.base-url` | — | **Required.** NiFi REST API URL; `/nifi-api` is appended if the URL has no path |
| `engaidro.auth.type` | `none` | `none`, `single-user`, `bearer` or `mtls` |
| `engaidro.auth.username` / `password` | — | Single-user credentials |
| `engaidro.auth.token` | — | Bearer token |
| `engaidro.ssl.bundle` | — | Name of a Spring Boot SSL bundle with NiFi's trust material (and the client key for `mtls`) |
| `engaidro.connect-timeout` | `5s` | Maximum time to connect |
| `engaidro.read-timeout` | `30s` | Maximum time to wait for a response |
| `engaidro.client-id` | `engaidro-${spring.application.name}` | Author that NiFi records for changes made by this application |
| `engaidro.startup.verify-connection` | `false` | Call NiFi during startup and fail with an explanation if it cannot be used |
| `management.health.nifi.enabled` | `true` | NiFi health indicator |

Invalid combinations are rejected at startup, for example `auth.type=single-user` without a password, or a username
without an `auth.type`.

## Customizing

| To... | Declare a bean of type |
|---|---|
| Replace the client entirely | `NifiClient` (EngAidro's backs off) |
| Adjust the client: headers, interceptors, client id | `NifiClientBuilderCustomizer` |
| Take URL, credentials and TLS from somewhere other than properties (secrets manager, rotating tokens, tests) | `NifiConnectionDetails` |
| Change every HTTP client in the application, including NiFi's | Spring Boot's `RestClientCustomizer` |

Examples for each one are in the [user guide](docs/user-guide.md#7-customize-the-client).

## When something goes wrong

With `engaidro.startup.verify-connection=true`, a misconfiguration stops the application with an explanation
instead of a stack trace:

```
***************************
APPLICATION FAILED TO START
***************************

Description:

Apache NiFi at 'https://localhost:8443/nifi-api' presented a TLS certificate that this application does not
trust. NiFi generates a self-signed certificate unless it is given one.

Action:

Trust NiFi's certificate with an SSL bundle and reference the bundle from EngAidro, for example:

    spring.ssl.bundle.pem.nifi.truststore.certificate=classpath:nifi.pem
    engaidro.ssl.bundle=nifi
```

Covered cases: untrusted certificate, certificate that does not match the host name, connection refused, timeout,
unknown host, wrong username or password, missing or expired credentials, missing permissions, and host names or
ports NiFi does not accept (`421 Invalid Port Requested`, `400 Invalid SNI`). The
[troubleshooting section](docs/user-guide.md#9-troubleshooting) of the user guide lists each message and its fix.

## Architecture

EngAidro follows the structure Spring Boot recommends for starters: the logic lives in an *autoconfigure* module,
and the *starter* only gathers dependencies.

```mermaid
flowchart TB
    sample["engaidro-sample<br/>example REST application"]
    starter["engaidro-spring-boot-starter<br/>no code, only dependencies"]
    auto["engaidro-spring-boot-autoconfigure<br/>properties, auto-configuration,<br/>health indicator, failure analyzers"]
    client["engaidro-client<br/>NiFi REST client, no Spring Boot"]
    boot["Spring Boot 4.1"]
    web["Spring Framework RestClient + Jackson 3"]

    sample --> starter --> auto --> client --> web
    auto --> boot
```

Dependencies always point inward: the client knows nothing about Spring Boot, and the auto-configuration knows
nothing about the sample.

| Module | Responsibility |
|---|---|
| [`engaidro-client`](engaidro-client) | Talks to the NiFi REST API: authentication, TLS, error translation, model |
| [`engaidro-spring-boot-autoconfigure`](engaidro-spring-boot-autoconfigure) | Creates the client from `engaidro.*` properties, health indicator, startup diagnostics |
| [`engaidro-spring-boot-starter`](engaidro-spring-boot-starter) | The single dependency applications add |
| [`engaidro-sample`](engaidro-sample) | Example application with a local NiFi in Docker |

The [How it works](docs/how-it-works.md) document explains every piece, and the decisions are recorded as
[architecture decision records](docs/adr/):

| ADR | Decision | Status |
|---|---|---|
| [0001](docs/adr/0001-orchestrate-external-instance-over-rest.md) | Orchestrate an external NiFi instance over REST | Accepted |
| [0002](docs/adr/0002-own-client-on-spring-restclient.md) | Own client on Spring `RestClient` | Accepted |
| [0003](docs/adr/0003-module-layout.md) | Module layout | Accepted |
| [0004](docs/adr/0004-baseline-versions.md) | Baseline versions | Accepted |
| [0005](docs/adr/0005-asynchronous-and-messaging-support.md) | Asynchronous and messaging support | Proposed |
| [0006](docs/adr/0006-project-name-and-trademarks.md) | Project name and trademark usage | Accepted |

## Scope

EngAidro manages NiFi's **control plane**: it does from code what an operator does in the NiFi UI.

| In scope (v0.1) | Out of scope |
|---|---|
| System information and flow status | Processing FlowFiles |
| Start / stop process groups | Writing processors or NAR bundles |
| Enable / disable controller services | Site-to-Site data transfer |
| Authentication and TLS | Running NiFi inside the Spring application |
| Health indicator and startup diagnostics | Creating or deploying flows (see [roadmap](#roadmap-and-ideas-for-contributors)) |

## Requirements

| Component | Version |
|---|---|
| Java | 21 or later |
| Spring Boot | 4.1.x |
| Apache NiFi | 2.x (tested against 2.13.0) |
| Operating system | Linux, Windows or macOS. CI builds and tests on Linux (Ubuntu) |
| Docker | Only for the sample application and the integration tests. On Linux, Docker Engine with the Compose plugin, used from the terminal; on Windows and macOS, Docker Desktop. See [Set up your machine](docs/user-guide.md#set-up-your-machine) |

## State of the art

| Project | What it is | Difference |
|---|---|---|
| `org.apache.nifi:nifi-toolkit-client` | Apache's own Java client | Built on Jersey, a second HTTP stack next to Spring's; tied to one NiFi version; no Spring Boot integration |
| [`nipyapi`](https://github.com/Chaffelson/nipyapi) | Mature Python client and toolkit | Python only; shows how useful such a library is |
| [DataDynamics `nifi-client`](https://github.com/DataDynamics-OSS/nifi-client) | Java client generated from the OpenAPI spec | OkHttp and Gson, no Spring integration, little adoption |
| Swagger-generated clients (several on GitHub) | Generated Java clients | Target NiFi 1.x and are unmaintained |

EngAidro is, as far as we know, the first Spring Boot starter for NiFi. The comparison is in
[ADR-0002](docs/adr/0002-own-client-on-spring-restclient.md).

## Roadmap and ideas for contributors

These are open. Pick one, open an issue to discuss it, and send a pull request.

| Idea | Value |
|---|---|
| Testcontainers and Docker Compose service connections | `@ServiceConnection` on a NiFi container configures EngAidro with no properties |
| Publish to Maven Central | Use EngAidro without a GitHub token |
| Parameter contexts | Change flow parameters (URLs, credentials) per environment |
| Queue management | Inspect and empty connection queues |
| Individual processors | Start, stop and inspect single processors |
| Flow deployment | Import a flow definition or a NiFi Registry version |
| Micrometer metrics | Gauges for queued FlowFiles, active threads and invalid components |
| Asynchronous client | `CompletableFuture` API on virtual threads ([ADR-0005](docs/adr/0005-asynchronous-and-messaging-support.md)) |
| Broker-driven commands | Start or stop flows from Kafka or RabbitMQ messages ([ADR-0005](docs/adr/0005-asynchronous-and-messaging-support.md)) |
| Cluster support | Cluster summary and node-aware operations |
| Version matrix | Run the integration tests against several NiFi 2.x releases |

## Contributing

```shell
./mvnw verify
```

`verify` runs the unit tests and the integration tests. The integration tests start a real NiFi in Docker and are
skipped when Docker is not reachable. On Linux, your user must be in the `docker` group for Testcontainers to reach
Docker ([how](docs/user-guide.md#set-up-your-machine)).

- **Branches** follow [Gitflow](https://nvie.com/posts/a-successful-git-branching-model/): work on
  `feature/<name>` from `develop`; `main` only receives releases.
- **Commits** follow [Conventional Commits](https://www.conventionalcommits.org/): `feat:`, `fix:`, `docs:`,
  `build:`, `test:`.
- **Code** is Java 21 with JSpecify null-safety annotations, an Apache-2.0 header in every source file, and tests for
  every change.
- **Design changes** come with an [ADR](docs/adr/).

## License

Licensed under the [Apache License, Version 2.0](LICENSE).

## Acknowledgements

The module structure follows the approach Patrick Baumgartner presents in his talk *Demystifying Spring Boot Magic*.

## Trademarks

Apache, Apache NiFi, and NiFi are trademarks of the [Apache Software Foundation](https://www.apache.org/). Spring and
Spring Boot are trademarks of Broadcom Inc. and/or its subsidiaries. EngAidro is an independent community project
and is not affiliated with, endorsed by, or sponsored by either organization.
