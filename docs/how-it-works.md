# How EngAidro works

This document explains EngAidro from the ground up: the problem it solves, the Spring Boot mechanisms it is built
on, how each part works inside, and how it is tested and released. It assumes basic Java and no prior knowledge
of Spring Boot starters or NiFi's API.

Read it in order the first time; every part builds on the previous one. To *use* EngAidro, the
[user guide](user-guide.md) is enough.

## Contents

**Part 1. The problem**
1. [What NiFi is](#1-what-nifi-is)
2. [Controlling NiFi from another program](#2-controlling-nifi-from-another-program)
3. [What every application would have to write](#3-what-every-application-would-have-to-write)

**Part 2. Spring Boot, from zero**

4. [Beans and the container](#4-beans-and-the-container)
5. [Configuration classes](#5-configuration-classes)
6. [Properties and binding](#6-properties-and-binding)
7. [Auto-configuration: the "magic"](#7-auto-configuration-the-magic)
8. [What a starter is](#8-what-a-starter-is)

**Part 3. Inside EngAidro**

9. [Modules and the dependency rule](#9-modules-and-the-dependency-rule)
10. [What happens when your application starts](#10-what-happens-when-your-application-starts)
11. [The client](#11-the-client)
12. [The journey of one request](#12-the-journey-of-one-request)
13. [Authentication and tokens](#13-authentication-and-tokens)
14. [Revisions and concurrent changes](#14-revisions-and-concurrent-changes)
15. [The anti-corruption layer](#15-the-anti-corruption-layer)
16. [TLS and SSL bundles](#16-tls-and-ssl-bundles)
17. [Connection details](#17-connection-details)
18. [Customization points](#18-customization-points)
19. [The health indicator](#19-the-health-indicator)
20. [Failure analyzers](#20-failure-analyzers)
21. [NiFi behaviors the code handles](#21-nifi-behaviors-the-code-handles)

**Part 4. Quality and process**

22. [How it is tested](#22-how-it-is-tested)
23. [How it is built](#23-how-it-is-built)
24. [How it is versioned and released](#24-how-it-is-versioned-and-released)

**Part 5. Context**

25. [State of the art](#25-state-of-the-art)
26. [Future improvements](#26-future-improvements)
27. [From the talk to EngAidro](#27-from-the-talk-to-engaidro)
28. [Glossary](#28-glossary)

---

# Part 1. The problem

## 1. What NiFi is

[Apache NiFi](https://nifi.apache.org/) is a server for moving and transforming data. In its web UI you place
**processors** (boxes that do one thing: read files, call an API, convert JSON...) and connect them with **queues**.
Data travels through the flow as **FlowFiles**.

```mermaid
flowchart LR
    subgraph pg["Process group: orders-ingest"]
        direction LR
        a["GetFile"] -->|queue| b["ConvertRecord"] -->|queue| c["PutDatabaseRecord"]
    end
    cs[("Controller service:<br/>JSON reader")]
    b -.uses.-> cs
```

- A **process group** groups part of a flow. Starting or stopping a group starts or stops everything inside it.
- A **controller service** is a shared resource, such as a reader or a connection pool. It must be **enabled**
  before the processors that use it can run.

NiFi has two kinds of work:

| | Data plane | Control plane |
|---|---|---|
| What | FlowFiles moving through processors | Starting, stopping, configuring, monitoring |
| Who does it | NiFi itself | An operator in the UI, or a program |
| EngAidro | Not involved | **This is what EngAidro does** |

## 2. Controlling NiFi from another program

The NiFi web UI is a JavaScript application. Every button it has sends an HTTP request to NiFi's **REST API**
under `/nifi-api`. Any other program can send the same requests.

```mermaid
sequenceDiagram
    participant Op as Operator
    participant UI as NiFi web UI
    participant App as Your application
    participant API as NiFi REST API

    Op->>UI: clicks "Start" on a process group
    UI->>API: PUT /flow/process-groups/{id} {"state":"RUNNING"}
    App->>API: PUT /flow/process-groups/{id} {"state":"RUNNING"}
    Note over App,API: Same request, sent from code instead of the browser
```

Typical reasons to do it from code: start a flow once a deployment finishes, stop it during maintenance, expose
its state in your own monitoring, or let another system trigger it.

NiFi is a separate server with its own runtime, so it cannot live inside a Spring application, just as a
database does not live inside the application that uses it. EngAidro therefore *connects* to NiFi; it never starts
or configures NiFi itself ([ADR-0001](adr/0001-orchestrate-external-instance-over-rest.md)).

## 3. What every application would have to write

Talking to that API looks simple, but a correct client needs a lot of plumbing:

| Concern | Detail |
|---|---|
| Logging in | NiFi does not accept a password on every request. You `POST` it to `/access/token`, receive a JWT, send it as `Authorization: Bearer ...`, and fetch a new one when it expires. |
| TLS | NiFi 2 only speaks HTTPS, usually with a certificate it generated itself, which Java does not trust by default. |
| Revisions | To change a component, you must send its current *revision* number. If someone changed it in the meantime, NiFi rejects your change. |
| Errors | NiFi answers errors as plain text, or as HTML pages when its web server rejects the request. Some statuses are surprising, such as 400 for a wrong password. |
| Configuration | URL, credentials, certificates and timeouts must come from configuration, not code. |
| Diagnostics | "Connection refused", "PKIX path building failed"... these must become messages a person can act on. |

Without a shared library, every team rewrites this. EngAidro writes it once, and Spring Boot's auto-configuration
makes it appear in any application that adds the dependency.

---

# Part 2. Spring Boot, from zero

## 4. Beans and the container

In a plain Java program, you create objects yourself with `new` and pass them around. In Spring, a **container**
(the *application context*) creates the objects for you and hands each one the other objects it needs. These
managed objects are called **beans**, and handing them over is called **dependency injection**.

```mermaid
flowchart LR
    subgraph ctx["Spring application context (the container)"]
        nc["NifiClient bean"]
        ps["PipelineService bean"]
        pc["PipelineController bean"]
    end
    nc -->|"injected into the constructor of"| ps
    ps -->|"injected into the constructor of"| pc
```

```java
@Service
class PipelineService {
    PipelineService(NifiClient nifi) { ... }   // Spring finds the NifiClient bean and passes it in
}
```

Your class asks for a `NifiClient` and does not care who built it. That is what lets EngAidro build it for you.

## 5. Configuration classes

A **configuration class** is a recipe for beans. Each `@Bean` method returns one object, which Spring registers as
a bean. Method parameters are other beans that Spring injects.

```java
@Configuration
class MyNifiConfiguration {

    @Bean
    NifiClient nifiClient() {
        return NifiClient.builder("https://localhost:8443/nifi-api").build();
    }
}
```

EngAidro's auto-configuration is exactly this kind of class. The difference is how Spring finds it (section 7).

## 6. Properties and binding

Applications put settings in `application.yml`, environment variables or command-line arguments, not in code. This
is called **externalized configuration**. When the same property is set in several places, the more specific
source wins:

```mermaid
flowchart TB
    cli["1. Command-line arguments<br/>--engaidro.base-url=..."]
    env["2. Environment variables<br/>ENGAIDRO_BASE_URL=..."]
    prof["3. Profile files<br/>application-local.yml"]
    app["4. application.yml"]
    cli -->|overrides| env -->|overrides| prof -->|overrides| app
```

(Simplified: Spring Boot has more sources, but this is the order that matters day to day.)

**Binding** turns a group of properties into a Java object. EngAidro's `EngaidroProperties` class is annotated
`@ConfigurationProperties(prefix = "engaidro")`, so every property starting with `engaidro.` is copied into it:

```mermaid
flowchart LR
    yml["engaidro:<br/>  base-url: https://...<br/>  read-timeout: 1m<br/>  auth:<br/>    type: single-user"]
    obj["EngaidroProperties<br/>baseUrl = 'https://...'<br/>readTimeout = Duration.ofMinutes(1)<br/>auth.type = AuthType.SINGLE_USER"]
    yml -->|"binding: setters,<br/>type conversion"| obj
```

Binding does three useful things on its own:

- **Relaxed names.** `base-url`, `baseUrl` and the environment variable `ENGAIDRO_BASEURL` all reach the same field.
- **Type conversion.** `1m` becomes a `Duration`; `single-user` becomes the enum value `SINGLE_USER`.
- **Defaults.** A field initialized in Java (`connectTimeout = Duration.ofSeconds(5)`) keeps that value unless a
  property overrides it.

Two extras EngAidro adds on top:

- **Validation.** `EngaidroProperties` implements Spring's `Validator` interface. Spring calls it right after
  binding, so impossible combinations, such as `auth.type=single-user` without a password, stop the application at
  startup. This avoids forcing every user to add Hibernate Validator.
- **IDE metadata.** At compile time, the `spring-boot-configuration-processor` reads the class and its Javadoc and
  writes `META-INF/spring-configuration-metadata.json`. IDEs read that file to offer auto-completion, types,
  defaults and descriptions for `engaidro.*`.

## 7. Auto-configuration: the "magic"

### 7.1 What `@SpringBootApplication` really is

Every Spring Boot application has a class annotated `@SpringBootApplication`. It is shorthand for three
annotations:

```mermaid
flowchart TB
    sba["@SpringBootApplication"]
    sba --> c1["@SpringBootConfiguration<br/>this class is a configuration class"]
    sba --> c2["@ComponentScan<br/>find YOUR @Service, @Controller... in your packages"]
    sba --> c3["@EnableAutoConfiguration<br/>load auto-configurations from the libraries on the classpath"]
```

`@ComponentScan` only looks inside *your* packages, so it would never find EngAidro's classes. That job belongs to
`@EnableAutoConfiguration`.

### 7.2 How Spring finds auto-configurations

There is no scanning and no guessing. Every library that provides auto-configuration ships a plain text file:

```
META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
```

Each line names one auto-configuration class. EngAidro's file contains two:

```
io.github.lazarodevelop.engaidro.autoconfigure.NifiAutoConfiguration
io.github.lazarodevelop.engaidro.autoconfigure.health.NifiHealthContributorAutoConfiguration
```

At startup, Spring Boot reads every file with that name from every jar on the classpath:

```mermaid
flowchart LR
    subgraph cp["Classpath (all the jars of your application)"]
        j1["spring-boot-autoconfigure.jar<br/>.imports: DataSource, Jackson, SSL..."]
        j2["spring-boot-restclient.jar<br/>.imports: RestClient..."]
        j3["engaidro-spring-boot-autoconfigure.jar<br/>.imports: NifiAutoConfiguration,<br/>NifiHealthContributorAutoConfiguration"]
    end
    eac["@EnableAutoConfiguration"] -->|reads every .imports file| cp
    cp --> list["Candidate list:<br/>hundreds of classes"]
    list --> cond{"Conditions<br/>true?"}
    cond -->|yes| used["Applied: beans created"]
    cond -->|no| skipped["Skipped"]
```

That is why adding a dependency is enough: the jar brings its own `.imports` file.

### 7.3 Conditions

A candidate is only applied if its **conditions** are true. Conditions are annotations evaluated before any bean is
created. These are the ones EngAidro uses:

| Condition | True when | Used for |
|---|---|---|
| `@ConditionalOnClass(NifiClient.class)` | The class is on the classpath | Do nothing if the client jar is missing |
| `@ConditionalOnBooleanProperty("engaidro.enabled", matchIfMissing = true)` | The property is `true` or not set | `engaidro.enabled=false` turns everything off |
| `@ConditionalOnMissingBean` | No bean of that type exists yet | Your own bean wins over EngAidro's |
| `@ConditionalOnBean(NifiClient.class)` | A bean of that type exists | Health indicator only if there is a client |
| `@ConditionalOnEnabledHealthIndicator("nifi")` | `management.health.nifi.enabled` is not `false` | Turn the health check off |

You can see the result of every condition by starting an application with `--debug`.

### 7.4 Your beans come first

Spring processes **your** configuration before any auto-configuration. That ordering is what makes
`@ConditionalOnMissingBean` work: by the time EngAidro asks "is there already a `NifiClient`?", your beans are
already registered.

```mermaid
sequenceDiagram
    participant Boot as Spring Boot
    participant You as Your configuration
    participant Auto as NifiAutoConfiguration

    Boot->>You: 1. register your beans
    Note right of You: maybe you declared your own NifiClient
    Boot->>Auto: 2. evaluate @ConditionalOnMissingBean(NifiClient)
    alt you declared one
        Auto-->>Boot: condition false, EngAidro backs off
    else you did not
        Auto-->>Boot: condition true, EngAidro creates its NifiClient
    end
```

This is called **backing off**, and every EngAidro bean does it. You are never stuck with EngAidro's choices.

### 7.5 Ordering between auto-configurations

Auto-configurations can depend on each other. `@AutoConfiguration(after = ...)` guarantees an order:

- `NifiAutoConfiguration` runs **after** Spring Boot's `SslAutoConfiguration` and `RestClientAutoConfiguration`,
  so the SSL bundles and Spring Boot's `RestClient.Builder` already exist when EngAidro needs them.
- `NifiHealthContributorAutoConfiguration` runs **after** `NifiAutoConfiguration`. Its `@ConditionalOnBean(NifiClient)`
  can only see beans from configurations that were already processed. Without `after`, the result would depend
  on luck.

## 8. What a starter is

A starter has two halves, split into two modules on purpose:

| Module | Contains | Analogy |
|---|---|---|
| **autoconfigure** | The logic: properties, auto-configuration classes, `.imports` file | The recipe |
| **starter** | No code. Only dependencies: the autoconfigure module plus every library it configures | The shopping bag |

Applications depend on the starter, so they get everything in one line. Advanced users can depend on the
autoconfigure module alone and choose the libraries themselves.

Naming matters too: Spring reserves names starting with `spring-boot-` for its own modules, so third-party
starters are called `{project}-spring-boot-starter`. That is why EngAidro's starter is
`engaidro-spring-boot-starter`.

---

# Part 3. Inside EngAidro

## 9. Modules and the dependency rule

```mermaid
flowchart TB
    sample["engaidro-sample<br/>REST controllers, compose.yaml"]
    starter["engaidro-spring-boot-starter<br/>(jar without code)"]
    auto["engaidro-spring-boot-autoconfigure<br/>EngaidroProperties, NifiAutoConfiguration,<br/>NifiConnectionDetails, health, diagnostics"]
    client["engaidro-client<br/>NifiClient, auth, model, exceptions"]
    restclient["spring-boot-starter-restclient"]
    framework["Spring Framework spring-web<br/>(RestClient) + Jackson 3"]
    bootauto["spring-boot-autoconfigure"]
    health["spring-boot-health (optional)"]

    sample --> starter
    starter --> auto
    starter --> restclient
    auto --> client
    auto --> bootauto
    auto -.optional.-> health
    client --> framework
```

The arrows only point inward, toward the client. That is the **dependency rule**:

- The **client** knows nothing about Spring Boot. It can be used, and tested, on its own.
- The **autoconfigure** module knows the client, but not the sample.
- **Optional** dependencies (`spring-boot-health`, the configuration processor) are only needed to compile
  EngAidro. They never reach your application unless you add them yourself, for example by adding Actuator.

EngAidro writes its own client instead of reusing Apache's `nifi-toolkit-client`, which is built on a different
HTTP stack (Jersey) and tied to one NiFi version. See [ADR-0002](adr/0002-own-client-on-spring-restclient.md).

## 10. What happens when your application starts

This is the whole sequence, from `SpringApplication.run(...)` to a ready `NifiClient`:

```mermaid
sequenceDiagram
    autonumber
    participant Boot as Spring Boot
    participant Imp as .imports files
    participant Cond as Conditions
    participant Bind as Binder
    participant Auto as NifiAutoConfiguration
    participant Det as PropertiesNifiConnectionDetails
    participant Ver as NifiStartupVerifier
    participant NiFi

    Boot->>Imp: read candidate auto-configurations
    Boot->>Cond: NifiClient on classpath? engaidro.enabled?
    Cond-->>Boot: yes, apply NifiAutoConfiguration
    Boot->>Bind: bind engaidro.* to EngaidroProperties
    Bind->>Bind: validate (EngaidroProperties#validate)
    Boot->>Auto: create NifiConnectionDetails (no custom bean found)
    Auto->>Det: new PropertiesNifiConnectionDetails(properties, sslBundles)
    Boot->>Auto: create NifiClient (no custom bean found)
    Auto->>Det: getBaseUrl(), getAuthentication(), getSslBundle()
    Auto->>Auto: NifiClient.builder(...) + Boot's RestClient.Builder + customizers
    Note over Auto: nothing has been sent to NiFi yet
    Boot->>Ver: all beans created (only if verify-connection=true)
    Ver->>NiFi: GET /flow/about
    NiFi-->>Ver: 200 {"version":"2.13.0"}
    Ver-->>Boot: "Connected to Apache NiFi 2.13.0"
```

Steps 11 to 14 only happen with `engaidro.startup.verify-connection=true`. Without it, creating the client does not
contact NiFi, so your application starts even while NiFi is down.

Which beans you end up with depends on the conditions:

```mermaid
flowchart TB
    start(["Application starts"]) --> c1{"engaidro-client and<br/>RestClient on classpath?"}
    c1 -->|no| none["No EngAidro beans"]
    c1 -->|yes| c2{"engaidro.enabled<br/>is false?"}
    c2 -->|yes| none
    c2 -->|no| props["EngaidroProperties bound and validated"]
    props --> c3{"Your own<br/>NifiConnectionDetails bean?"}
    c3 -->|no| det["PropertiesNifiConnectionDetails<br/>(needs engaidro.base-url)"]
    c3 -->|yes| yours1["Yours is used"]
    det --> c4{"Your own<br/>NifiClient bean?"}
    yours1 --> c4
    c4 -->|no| client["EngAidro's NifiClient"]
    c4 -->|yes| yours2["Yours is used"]
    client --> c5{"verify-connection<br/>= true?"}
    yours2 --> c5
    c5 -->|yes| ver["NifiStartupVerifier calls NiFi"]
    c5 -->|no| c6
    ver --> c6{"Actuator present and<br/>management.health.nifi.enabled?"}
    c6 -->|yes| hi["NifiHealthIndicator"]
    c6 -->|no| done(["Ready"])
    hi --> done
```

## 11. The client

`engaidro-client` exposes a small public API and hides everything else in an `internal` package:

```mermaid
classDiagram
    direction LR
    class NifiClient {
        <<interface>>
        +system() SystemApi
        +processGroups() ProcessGroupApi
        +controllerServices() ControllerServiceApi
        +builder(baseUrl)$ NifiClientBuilder
    }
    class SystemApi {
        <<interface>>
        +about() NifiAbout
        +status() FlowStatus
    }
    class ProcessGroupApi {
        <<interface>>
        +get(id) ProcessGroup
        +root() ProcessGroup
        +children(parentId) List
        +start(id)
        +stop(id)
    }
    class ControllerServiceApi {
        <<interface>>
        +get(id) ControllerService
        +listByProcessGroup(groupId) List
        +enable(id) ControllerService
        +disable(id) ControllerService
    }
    class NifiClientBuilder {
        +authentication(auth)
        +sslContext(context)
        +connectTimeout(duration)
        +readTimeout(duration)
        +customize(consumer)
        +build() NifiClient
    }
    NifiClient --> SystemApi
    NifiClient --> ProcessGroupApi
    NifiClient --> ControllerServiceApi
    NifiClientBuilder ..> NifiClient : builds
```

The design choices, and what each one buys:

| Choice | What it means | Why |
|---|---|---|
| **Facade** | One entry point (`NifiClient`) that groups operations by topic | The API is discoverable with auto-completion |
| **Builder** | Chained, optional settings instead of a constructor with many parameters | Readable; validates early (bad URL, mTLS without an `SSLContext`) |
| **Sealed authentication** | `NifiAuthentication` permits exactly four types | The compiler knows every case; no unknown strategies |
| **Records for the model** | `ProcessGroup`, `ControllerService`... are immutable records | Safe to share between threads; equality for free |
| **One exception hierarchy** | Everything extends `NifiClientException` | Callers never see Spring or Jackson exceptions |
| **`internal` package** | Implementation classes, documented as not public | Can change in any release without breaking users |
| **JSpecify `@NullMarked`** | Nothing is null unless marked `@Nullable` | The IDE warns about null mistakes; same convention as Spring Framework 7 |

## 12. The journey of one request

What happens when your code calls `nifi.processGroups().start(id)`:

```mermaid
sequenceDiagram
    autonumber
    participant You as Your code
    participant PG as DefaultProcessGroupApi
    participant Http as NifiHttp
    participant RC as RestClient
    participant Auth as AuthenticationInterceptor
    participant Jdk as JDK HttpClient (TLS)
    participant NiFi

    You->>PG: start("2f1c...")
    PG->>Http: put(ScheduleComponentsEntity{id, RUNNING})
    Http->>RC: PUT /flow/process-groups/2f1c...
    RC->>RC: serialize body with Jackson
    RC->>Auth: intercept(request)
    Auth->>Auth: add "Authorization: Bearer <token>"
    Auth->>Jdk: execute
    Jdk->>NiFi: HTTPS request
    NiFi-->>Jdk: 200 OK
    Jdk-->>RC: response
    RC-->>Http: deserialized body
    Http-->>PG: result
    PG-->>You: returns normally
```

When something fails, it is translated in one place, `NifiHttp`:

```mermaid
flowchart LR
    f1["I/O error<br/>(refused, timeout, TLS)"] --> e1["NifiConnectionException"]
    f2["HTTP 401 / 403"] --> e2["NifiAuthenticationException"]
    f3["HTTP 404"] --> e3["NifiNotFoundException"]
    f4["HTTP 409, or 400 'not the most<br/>up-to-date revision'"] --> e4["NifiConflictException"]
    f5["Any other HTTP error"] --> e5["NifiApiException"]
    f6["Unreadable or empty response"] --> e6["NifiClientException"]
```

## 13. Authentication and tokens

`NifiAuthentication` has four implementations. Each one becomes something different inside the client:

| Type | What the client does |
|---|---|
| `none` | Sends no credentials |
| `bearer` | Adds `Authorization: Bearer <token>`, asking the supplier for the token on every request |
| `singleUser` | Exchanges username and password for a JWT, caches it, renews it when NiFi rejects it |
| `clientCertificate` | Sends no header; the certificate travels in the TLS handshake (needs an `SSLContext` with the key) |

The single-user flow, including what happens when the token expires:

```mermaid
sequenceDiagram
    autonumber
    participant Auth as AuthenticationInterceptor
    participant Tok as AccessTokenSource
    participant NiFi

    Auth->>Tok: token()
    Tok->>NiFi: POST /access/token (username, password)
    NiFi-->>Tok: 201 eyJhbGciOi... (JWT)
    Tok-->>Auth: JWT (now cached)
    Auth->>NiFi: GET /flow/about + Bearer JWT
    NiFi-->>Auth: 200

    Note over Auth,NiFi: hours later, the JWT has expired

    Auth->>Tok: token()
    Tok-->>Auth: cached JWT (no request)
    Auth->>NiFi: GET /flow/status + Bearer expired JWT
    NiFi-->>Auth: 401 Unauthorized
    Auth->>Tok: invalidate(expired JWT)
    Auth->>Tok: token()
    Tok->>NiFi: POST /access/token
    NiFi-->>Tok: 201 new JWT
    Auth->>NiFi: GET /flow/status + Bearer new JWT (one retry only)
    NiFi-->>Auth: 200
```

Details worth knowing:

- **One retry only.** If the fresh token is also rejected, the 401 reaches your code. Retrying forever would hide
  a real problem.
- **Thread safety.** If ten threads need a token at once, only one asks NiFi. The others wait and reuse it
  (`synchronized` with a `volatile` field, the classic double-checked locking).
- **The token request skips the interceptor's header.** It carries credentials in its form body instead.
- **Wrong password: NiFi answers 400, not 401.** `AccessTokenSource` turns that into a `NifiAuthenticationException`
  with a clear message.
- **No secrets in logs.** `toString()` of the credential classes prints `******` instead of the password or token.

## 14. Revisions and concurrent changes

NiFi protects components with **optimistic locking**. Each component has a revision number that increases with
every change. To change a component, you must send the revision you based your change on. If it is no longer the
current one, someone else changed the component first, and NiFi rejects your change instead of silently
overwriting theirs.

EngAidro reads the revision right before each change and retries once if it went stale in between:

```mermaid
sequenceDiagram
    autonumber
    participant CS as DefaultControllerServiceApi
    participant NiFi
    participant Other as Someone else

    CS->>NiFi: GET /controller-services/{id}
    NiFi-->>CS: revision version 1
    Other->>NiFi: changes the service (now version 2)
    CS->>NiFi: PUT run-status {revision: 1, state: ENABLED}
    NiFi-->>CS: 400 "is not the most up-to-date revision"
    Note over CS: NifiConflictException, retry once
    CS->>NiFi: GET /controller-services/{id}
    NiFi-->>CS: revision version 2
    CS->>NiFi: PUT run-status {revision: 2, state: ENABLED}
    NiFi-->>CS: 200 state ENABLING
```

Each change also carries a **client id**, which NiFi records as the author. EngAidro uses
`engaidro-<spring.application.name>` by default, so NiFi's history shows which application stopped a flow.

## 15. The anti-corruption layer

NiFi's JSON is large and nested: a single process group response has dozens of fields. EngAidro does not expose
it. Internally it reads the JSON into **DTOs** that mirror NiFi's shape, then **maps** them into small public
records:

```mermaid
flowchart LR
    json["NiFi JSON<br/>{ id, revision, component: { name,<br/>parentGroupId, 30 more... },<br/>status: { aggregateSnapshot: {...} } }"]
    dto["Internal DTO<br/>ProcessGroupEntity<br/>(only the fields used)"]
    model["Public model<br/>ProcessGroup(id, name, parentGroupId,<br/>runningCount, ..., flowFilesQueued)"]
    json -->|"Jackson 3<br/>unknown fields ignored"| dto -->|NifiMappers| model
```

This is called an **anti-corruption layer**: the outside system's model cannot leak into, and "corrupt", your own.

- When NiFi adds fields in a new version, nothing breaks, because unknown fields are ignored.
- When NiFi renames or moves a field, only the DTO and the mapper change. Your code does not.
- Unknown enum values, such as a new state in a future NiFi, become `UNKNOWN` instead of crashing.

The client creates its own Jackson `JsonMapper` instead of reusing the application's, so the NiFi wire format never
depends on how your application configured Jackson for its own JSON.

## 16. TLS and SSL bundles

Java only opens HTTPS connections to servers whose certificate it trusts. NiFi's generated certificate is not
trusted by default, so the application must be given that certificate, or the authority that issued it.

Spring Boot's way to describe certificates is an **SSL bundle**: a named set of trust material (and optionally a
client key) declared in properties. EngAidro just references a bundle by name:

```mermaid
flowchart LR
    pem["nifi.pem<br/>(NiFi's certificate)"]
    prop["spring.ssl.bundle.pem.nifi.<br/>truststore.certificate"]
    bundles["SslBundles<br/>(Spring Boot)"]
    eng["engaidro.ssl.bundle=nifi"]
    ctx["SSLContext"]
    jdk["JDK HttpClient"]
    nifi["NiFi HTTPS"]

    pem --> prop --> bundles
    eng -->|"getBundle('nifi')"| bundles
    bundles -->|"createSslContext()"| ctx --> jdk -->|"trusted handshake"| nifi
```

Reusing SSL bundles instead of inventing `engaidro.truststore.*` properties means certificate configuration works
the same as for every other Spring Boot client, including PEM files, PKCS#12 keystores and certificate reloading.

## 17. Connection details

Spring Boot separates **where connection settings come from** from **how the client is built**, through an
interface called `ConnectionDetails`. EngAidro follows the same pattern with `NifiConnectionDetails`:

```mermaid
flowchart LR
    subgraph sources["Possible sources"]
        props["engaidro.* properties<br/>(default)"]
        custom["Your own bean<br/>(secrets manager, rotating token)"]
        future["Testcontainers / Docker Compose<br/>(future, see roadmap)"]
    end
    det["NifiConnectionDetails<br/>getBaseUrl()<br/>getAuthentication()<br/>getSslBundle()"]
    auto["NifiAutoConfiguration<br/>builds the NifiClient"]
    props -->|PropertiesNifiConnectionDetails| det
    custom --> det
    future -.-> det
    det --> auto
```

`NifiAutoConfiguration` only talks to the interface, so a new source never requires changing it.

This is also why "the base URL is missing" is checked inside `PropertiesNifiConnectionDetails` and not during
property validation: with a custom `NifiConnectionDetails` bean, `engaidro.base-url` is not needed at all. When it is
missing and needed, EngAidro throws Spring Boot's own `InvalidConfigurationPropertyValueException`, whose built-in
failure analyzer prints the property name and where every value came from.

## 18. Customization points

When EngAidro builds the client, each source of configuration is applied in a fixed order. Later steps can
override earlier ones:

```mermaid
flowchart LR
    p["1. engaidro.* properties<br/>(timeouts, client id)"]
    d["2. NifiConnectionDetails<br/>(URL, auth, TLS)"]
    b["3. Spring Boot's<br/>RestClient.Builder<br/>(+ RestClientCustomizer beans,<br/>observability)"]
    c["4. Your<br/>NifiClientBuilderCustomizer<br/>beans, in order"]
    a["5. Authentication<br/>interceptor<br/>(always last)"]
    client(["NifiClient"])
    p --> d --> b --> c --> a --> client
```

The authentication interceptor is added last on purpose. When it retries after a 401, it re-sends the request
directly, so it must be the final step before the network.

| Need | Mechanism |
|---|---|
| Small adjustment | `NifiClientBuilderCustomizer` bean |
| Different source of URL, credentials or TLS | `NifiConnectionDetails` bean |
| Total control | Your own `NifiClient` bean |
| Change all HTTP clients of the application | Spring Boot `RestClientCustomizer` bean |
| Turn it off | `engaidro.enabled=false` |

## 19. The health indicator

Spring Boot Actuator's `/actuator/health` endpoint asks every `HealthIndicator` bean for its status and combines
the answers. EngAidro contributes `NifiHealthIndicator`, named `nifi` after its bean name `nifiHealthIndicator`:

```mermaid
sequenceDiagram
    participant Probe as Monitoring / Kubernetes
    participant Act as /actuator/health
    participant HI as NifiHealthIndicator
    participant NiFi

    Probe->>Act: GET /actuator/health
    Act->>HI: health()
    HI->>NiFi: GET /flow/about, GET /flow/status
    alt NiFi answers
        NiFi-->>HI: version, counts
        HI-->>Act: UP + details
    else NiFi fails
        HI-->>Act: DOWN + error
    end
    Act-->>Probe: overall status
```

Design decisions:

- **Stopped or invalid components do not make it `DOWN`.** They describe your flow, not the connection.
  Restarting your application would not fix a misconfigured processor, so a probe should not react to it.
- **It only exists with Actuator.** `spring-boot-health` is an optional dependency of EngAidro; the auto-configuration
  is conditional on its classes being present.

## 20. Failure analyzers

When a Spring Boot application fails to start, Spring Boot passes the exception to every registered
**failure analyzer**. The first one that recognizes it prints a *Description* and an *Action* instead of a raw stack
trace.

```mermaid
flowchart TB
    fail["Startup fails<br/>(exception, often wrapped several times)"]
    a1{"NifiAuthenticationFailureAnalyzer:<br/>NifiAuthenticationException<br/>anywhere in the causes?"}
    a2{"NifiConnectionFailureAnalyzer:<br/>NifiConnectionException?"}
    a3{"NifiHostRejectedFailureAnalyzer:<br/>HTTP 421 or 400 'Invalid SNI'?"}
    boot{"Other analyzers<br/>(Spring Boot's own, other libraries)"}
    out["APPLICATION FAILED TO START<br/>Description: ...<br/>Action: ..."]
    raw["Plain stack trace"]

    fail --> a1
    a1 -->|yes| out
    a1 -->|no| a2
    a2 -->|yes| out
    a2 -->|no| a3
    a3 -->|yes| out
    a3 -->|no| boot
    boot -->|recognized| out
    boot -->|not recognized| raw
```

The diagram shows one possible order. Spring Boot does not guarantee the order between analyzers, and it does not
need to: each of EngAidro's analyzers recognizes a different exception, so at most one of them matches.

`NifiConnectionFailureAnalyzer` looks deeper into the cause chain to tell cases apart:

| Cause found in the chain | Explained as |
|---|---|
| `SSLException` mentioning PKIX | Certificate not trusted, with the SSL bundle to configure |
| `SSLException` mentioning subject alternative names | Certificate does not cover the host name |
| `UnknownHostException` | Host name cannot be resolved |
| `HttpTimeoutException` | NiFi did not respond in time |
| `ConnectException` | Connection refused: NiFi not running, or wrong port |

Two files register extensions, and they are easy to confuse:

| File | Registers | EngAidro's entries |
|---|---|---|
| `META-INF/spring/...AutoConfiguration.imports` | Auto-configurations **only** | `NifiAutoConfiguration`, `NifiHealthContributorAutoConfiguration` |
| `META-INF/spring.factories` | Other extension points, such as failure analyzers | The three analyzers |

Failure analyzers only act at startup. That is why `engaidro.startup.verify-connection=true` is useful: it moves
connection problems to startup, where they can be explained.

## 21. NiFi behaviors the code handles

These were discovered by running a real NiFi 2.13.0 and are covered by integration tests:

| Situation | What NiFi does | What EngAidro does |
|---|---|---|
| Wrong single-user password | 400 (not 401) from `/access/token` | `NifiAuthenticationException` with a clear message |
| Stale revision from another client | 400 with "is not the most up-to-date revision" (not 409) | `NifiConflictException`, one retry with a fresh revision |
| Port not in `nifi.web.proxy.host` | 421 with an HTML page "Invalid Port Requested" | Reason extracted from the HTML title; dedicated failure analysis |
| Host name not accepted | 400 with an HTML page "Invalid SNI" | Same |
| Expired token | 401 | New token and one retry |
| Enabling an already enabled service | 200 | Nothing special: idempotent |
| `root` alias in a schedule request body | Rejected | The real root id is looked up first |
| NiFi inside Docker | Listens only on the container host name | The sample sets `NIFI_WEB_HTTPS_HOST=0.0.0.0` |

---

# Part 4. Quality and process

## 22. How it is tested

Each kind of test answers a different question, and the fast ones far outnumber the slow ones:

```mermaid
flowchart TB
    it["Integration tests (12)<br/>Testcontainers + real NiFi 2.13.0<br/>Does it work against the real thing?"]
    web["Web tests (7)<br/>@WebMvcTest<br/>Does the sample's HTTP API behave?"]
    ctx["Context tests (about 30)<br/>ApplicationContextRunner<br/>Are the right beans created under each condition?"]
    unit["Unit tests (about 50)<br/>MockRestServiceServer, plain JUnit<br/>Is each request and translation correct?"]
    it --- web --- ctx --- unit
```

| Tool | What it does | Example |
|---|---|---|
| `MockRestServiceServer` | Plays the role of NiFi at the HTTP level, answering with JSON captured from a real NiFi | `AuthenticationTests` checks the token is fetched once and renewed after a 401 |
| `ApplicationContextRunner` | Starts a tiny Spring context in milliseconds with exactly the configuration and properties a test gives | `NifiAutoConfigurationTests` checks that your own `NifiClient` makes EngAidro back off |
| `FilteredClassLoader` | Hides classes from the context, to simulate a missing library | No health indicator without Actuator |
| `@WebMvcTest` + `@MockitoBean` | Starts only the web layer, with the client replaced by a mock | `PipelineControllerTests` |
| Testcontainers | Starts `apache/nifi:2.13.0` in Docker for the duration of the test | `NifiDiagnosticsIT` reproduces every startup failure for real |

Two techniques in the integration tests:

- **Fixed ports.** NiFi rejects requests whose port is not in its allowed list, but Testcontainers normally picks a
  random port after start. `NifiContainer` picks free ports first and configures NiFi with them, plus one extra port
  that is deliberately not allowed, to reproduce the 421 error.
- **A real certificate.** The tests export NiFi's certificate and configure it as a real SSL bundle, rather than
  disabling certificate checks.

`ApplicationContextRunner` is how the Spring Boot team tests its own auto-configurations. It is much faster than
`@SpringBootTest`, which starts the whole application.

## 23. How it is built

| Piece | Role |
|---|---|
| Parent POM | Defines versions once for all modules. Imports `spring-boot-dependencies` as a **BOM** (bill of materials: a list of versions known to work together), so dependencies need no versions. It does not inherit `spring-boot-starter-parent`, which is meant for applications, not libraries. |
| Maven Wrapper (`mvnw`) | Downloads and uses Maven 3.9.16, so every machine and CI builds with the same version |
| Enforcer plugin | Fails immediately on Java < 21 or Maven < 3.9 |
| Surefire / Failsafe | Run unit tests (`*Tests`) in `test` and integration tests (`*IT`) in `verify` |
| Test-jar | `engaidro-client` publishes `NifiContainer` as a test jar, so other modules reuse it |
| `Automatic-Module-Name` | Gives each jar a stable Java module name |
| GitHub Actions | Runs `./mvnw verify`, integration tests included, on every push and pull request |
| Sources jar | Every module also publishes a `-sources.jar`, so an IDE can show EngAidro's code when you open a class |
| Publish workflow | When a GitHub release is published, `publish.yml` checks that the tag matches the version (`v0.1.1` for `0.1.1`), runs `./mvnw deploy` with every test, and uploads the parent POM, the client, the auto-configuration and the starter to GitHub Packages. The sample is never published. |

```mermaid
flowchart LR
    push["git push"] --> ci["GitHub Actions"]
    ci --> jdk["Java 21 (Temurin)"]
    jdk --> mvnw["./mvnw verify"]
    mvnw --> u["Unit and context tests"]
    mvnw --> i["Integration tests<br/>(NiFi in Docker)"]
    u --> ok{"All green?"}
    i --> ok
    ok -->|yes| pass["Check passes"]
    ok -->|no| failed["Check fails"]
```

### Why it builds the same on Linux, Windows and macOS

Java code runs on any system, but the files around it do not always: a shell script with Windows line endings fails
on Linux, and a script without its executable flag cannot be run. Four details keep the project portable:

| Detail | Problem it avoids |
|---|---|
| `.gitattributes` stores every text file with Unix line endings (LF), except `.cmd` and `.bat` files, which keep Windows ones (CRLF) | `./mvnw` failing on Linux with `/usr/bin/env: 'sh\r': No such file or directory` after someone edits it on Windows |
| `mvnw` and the `.sh` scripts are stored in Git with the executable flag | `Permission denied` when a Linux user runs them right after `git clone` |
| Two wrappers: `mvnw` (shell, for Linux and macOS) and `mvnw.cmd` (for Windows) | The same `./mvnw` command works in a Linux terminal and in PowerShell, which runs `mvnw.cmd` |
| Two certificate scripts: `export-nifi-certificate.sh` (openssl) and `export-nifi-certificate.ps1` (.NET) | Windows rarely has openssl; Linux has no PowerShell by default |

```mermaid
flowchart LR
    cmd["./mvnw install"] --> os{"Which system?"}
    os -->|"Linux, macOS"| sh["mvnw<br/>(shell script, LF, executable)"]
    os -->|"Windows PowerShell"| win["mvnw.cmd"]
    sh --> maven["Maven 3.9.16<br/>from .mvn/wrapper"]
    win --> maven
    maven --> same["Same build, same result"]
```

Linux is also the reference system: GitHub Actions runs every build on `ubuntu-latest`, where Docker is available
without Docker Desktop, so the integration tests against a real NiFi run there on every push.

## 24. How it is versioned and released

The repository follows **Gitflow**:

| Branch | Purpose |
|---|---|
| `main` | Released versions only, each one tagged (`v0.1.0`) |
| `develop` | Integration of finished work; always `x.y.z-SNAPSHOT` |
| `feature/<name>` | One piece of work, merged into `develop` when done |
| `release/<version>` | Stabilizing a release: final version number, changelog |
| `hotfix/<version>` | Urgent fix to a released version |

```mermaid
gitGraph
    commit id: "bootstrap"
    branch develop
    checkout develop
    commit id: "skeleton"
    branch feature
    checkout feature
    commit id: "nifi client"
    checkout develop
    merge feature
    commit id: "more features"
    branch release
    checkout release
    commit id: "version 0.1.0"
    checkout main
    merge release tag: "v0.1.0"
    checkout develop
    merge release
    commit id: "0.2.0-SNAPSHOT"
```

(In the real repository the branches are named `feature/<name>` and `release/<version>`.)

A `-SNAPSHOT` version means "work in progress": Maven treats it as changing. A release removes the suffix, so the
version can never change again. Commit messages follow
[Conventional Commits](https://www.conventionalcommits.org/) (`feat:`, `fix:`, `docs:`...), which makes changelogs
easy to write.

---

# Part 5. Context

## 25. State of the art

A survey of Maven Central and GitHub in November 2026 found no Spring Boot starter for NiFi.

| Project | Language | Approach | Limitation |
|---|---|---|---|
| `nifi-toolkit-client` (Apache) | Java | Official client | Jersey/JAX-RS: a second HTTP stack next to Spring's; pulls internal NiFi modules; tied to one NiFi version |
| [nipyapi](https://github.com/Chaffelson/nipyapi) | Python | Mature client and toolkit | Not usable from Java |
| [DataDynamics nifi-client](https://github.com/DataDynamics-OSS/nifi-client) | Java | Generated from the OpenAPI spec | OkHttp and Gson; no Spring integration; little adoption |
| Swagger-generated clients | Java | Generated | NiFi 1.x; unmaintained |
| Tutorials (DZone, Cloudera community) | Java | Hand-written `RestTemplate` calls in each project | Copy and paste; no reuse |

What EngAidro adds: Spring-native HTTP (one stack, Spring Boot's observability and SSL bundles), auto-configuration,
diagnostics, and a model that survives NiFi upgrades.

## 26. Future improvements

Ideas open to contributors, with a sketch of how each fits the existing design:

| Idea | How it fits |
|---|---|
| **Testcontainers `@ServiceConnection`** | Implement a `ContainerConnectionDetailsFactory` that returns `NifiConnectionDetails` from a NiFi container. Section 17 already allows it. |
| **Docker Compose service connection** | Same idea for `spring-boot-docker-compose`: detect the `apache/nifi` service in `compose.yaml` |
| **Maven Central publishing** | Javadoc jars, GPG signing and a release profile; sources jars and a publish workflow already exist for GitHub Packages. Removes the GitHub token users need today. |
| **Parameter contexts** | New `ParameterContextApi`; updates are asynchronous requests in NiFi, so it needs polling |
| **Queue management** | Inspect and empty connection queues (also asynchronous drop requests) |
| **Processors** | `ProcessorApi` to start, stop and inspect single processors |
| **Flow deployment** | Import flow definitions, or versions from NiFi Registry or a Git-based registry |
| **Micrometer metrics** | Gauges for queued FlowFiles, active threads and invalid components, from `/flow/status` |
| **Asynchronous client** | `CompletableFuture` API on virtual threads ([ADR-0005](adr/0005-asynchronous-and-messaging-support.md)) |
| **Broker-driven commands** | An optional module with a Spring Cloud Stream consumer that turns messages into start and stop operations. Operations are already idempotent, which suits at-least-once delivery ([ADR-0005](adr/0005-asynchronous-and-messaging-support.md)). |
| **Cluster support** | Cluster summary, `disconnectedNodeAcknowledged`, per-node status |
| **NiFi version matrix** | Run the integration tests against several 2.x releases in CI |

## 27. From the talk to EngAidro

EngAidro follows the five steps from Patrick Baumgartner's talk *Demystifying Spring Boot Magic*, whose example
starter configures the JavaFaker library:

| Step in the talk | JavaFaker example | EngAidro |
|---|---|---|
| 1. Define modules | `javafaker-spring-boot-autoconfigure` + `-starter` | `engaidro-spring-boot-autoconfigure` + `-starter`, plus `engaidro-client`, because no suitable library existed |
| 2. `@ConfigurationProperties` + configuration processor | `JavaFakerProperties` (`javafaker.locale`) | `EngaidroProperties` (`engaidro.*`), self-validating, with value hints |
| 3. `@AutoConfiguration` + conditions | `@ConditionalOnClass(Faker)`, `@ConditionalOnMissingBean` | The same, plus `@ConditionalOnBooleanProperty`, `@ConditionalOnBean`, `@ConditionalOnEnabledHealthIndicator` |
| 4. Register in `AutoConfiguration.imports` | One line | Two lines, ordered with `after` |
| 5. Package the starter | POM packaging | Jar packaging, like Spring Boot's own starters, so it works as a normal dependency |
| `FailureAnalyzer` | Mentioned | Three analyzers, registered in `spring.factories` |
| `--debug` report | Mentioned | Shows every EngAidro condition |

Differences from the talk's code, and why:

- **Constructor and parameter injection** instead of `@Autowired` fields: no hidden state, easier to test.
- **Spring Boot 4.1** instead of 3.5: several classes moved (for example `HealthIndicator` is now in
  `org.springframework.boot.health.contributor`), and Jackson 3 uses the package `tools.jackson.databind`.
- **The `ConnectionDetails` pattern**, which the talk does not cover, so other sources can supply the connection.

## 28. Glossary

| Term | Meaning |
|---|---|
| Anti-corruption layer | Translation layer that keeps an external system's model out of your own |
| Application context | Spring's container: it creates beans and wires them together |
| Auto-configuration | A configuration class that Spring Boot applies automatically when its conditions are true |
| Backing off | An auto-configured bean not being created because the application defined its own |
| Bean | An object created and managed by Spring |
| BOM | Bill of materials: a POM that only lists dependency versions known to work together |
| Condition | An annotation that decides whether a configuration or bean is applied |
| Connection details | An object that says where and how to connect, separate from how the client is built |
| Controller service | Shared NiFi resource used by processors; must be enabled |
| Control plane | Operating a system (start, stop, configure) as opposed to the data it processes |
| DTO | Data transfer object: a class that mirrors a wire format |
| Failure analyzer | Spring Boot component that turns a startup exception into a human explanation |
| FlowFile | A unit of data travelling through NiFi |
| Health indicator | Component that reports the status of a dependency to Actuator |
| Idempotent | Repeating the operation has no further effect |
| JWT | JSON Web Token: the access token NiFi issues after login |
| mTLS | Mutual TLS: both sides present certificates |
| Optimistic locking | Detecting concurrent changes through a version number instead of locking |
| Process group | Container of part of a NiFi flow |
| Relaxed binding | Spring Boot accepting several spellings of a property name |
| Revision | NiFi's version number of a component, used for optimistic locking |
| Snapshot | A Maven version that is still changing (`-SNAPSHOT`) |
| SSL bundle | Named set of certificates and keys configured in Spring Boot |
| Starter | Dependency that brings an auto-configuration and the libraries it configures |
