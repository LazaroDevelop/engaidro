# EngAidro user guide

This guide takes you from nothing to a Spring Boot application that controls Apache NiFi. It assumes you know
some Java, but not NiFi's REST API or how Spring Boot starters work. Each step says what to do, why, and how to
check that it worked.

If you would rather understand the internals first, read [How it works](how-it-works.md).

## Contents

1. [Before you start](#1-before-you-start)
2. [Try it in five minutes with the sample](#2-try-it-in-five-minutes-with-the-sample)
3. [Install EngAidro](#3-install-engaidro)
4. [Add EngAidro to your application](#4-add-engaidro-to-your-application)
5. [Connect to your NiFi](#5-connect-to-your-nifi)
6. [Use NifiClient in your code](#6-use-nificlient-in-your-code)
7. [Customize the client](#7-customize-the-client)
8. [Health and monitoring](#8-health-and-monitoring)
9. [Troubleshooting](#9-troubleshooting)
10. [Using the client without Spring Boot](#10-using-the-client-without-spring-boot)
11. [Frequently asked questions](#11-frequently-asked-questions)

---

## 1. Before you start

### What you need

| Tool | Why | Check |
|---|---|---|
| Java 21 or later | EngAidro and Spring Boot 4 need it | `java -version` |
| Git | To download EngAidro | `git --version` |
| Docker Desktop | Only to run a local NiFi (the sample and the integration tests use it) | `docker --version` |
| A Spring Boot 4.1 application | The application that will control NiFi. Create one at [start.spring.io](https://start.spring.io) if you have none | — |

You do **not** need to install Maven: the project includes the Maven Wrapper (`mvnw`), which downloads the right
Maven version the first time you use it.

### Five words you will see everywhere

| Word | Meaning |
|---|---|
| **NiFi** | A server that moves and transforms data. You build *flows* in its web UI by connecting boxes. |
| **Process group** | A box in NiFi that contains part of a flow. Starting a group starts everything inside it. Think of it as a "pipeline". |
| **Controller service** | A shared resource that processors use, for example a database connection pool or a JSON reader. It must be *enabled* before the processors that use it can run. |
| **Starter** | A dependency that, when added to a Spring Boot application, configures something automatically. EngAidro is one. |
| **Bean** | An object that Spring creates and hands to your code. `NifiClient` is a bean that EngAidro creates. |

---

## 2. Try it in five minutes with the sample

The repository contains a small application that already uses EngAidro. Running it first shows what the end
result looks like. Run every command from the repository root.

**Step 1: download the project.**

```powershell
git clone https://github.com/LazaroDevelop/engaidro.git
```

```powershell
cd engaidro
```

**Step 2: choose a password for your local NiFi.** NiFi requires at least 12 characters.

```powershell
Copy-Item engaidro-sample/.env.example engaidro-sample/.env
```

Open `engaidro-sample/.env` and replace `change-me-please` with your own password. Both NiFi and the sample read
this file, so they always agree. Git ignores it, so it is never committed.

**Step 3: start NiFi in Docker.**

```powershell
docker compose -f engaidro-sample/compose.yaml up -d
```

The first time, Docker downloads the NiFi image (about 1.3 GB). NiFi then needs about a minute to start. It is
ready when this command shows `healthy`:

```powershell
docker inspect -f '{{.State.Health.Status}}' engaidro-nifi
```

You can now open the NiFi UI at <https://localhost:8443/nifi>. Your browser will warn about the certificate,
because NiFi created its own. Log in with `admin` and your password.

**Step 4: make the sample trust NiFi's certificate.**

```powershell
./engaidro-sample/scripts/export-nifi-certificate.ps1
```

On Linux or macOS, run `./engaidro-sample/scripts/export-nifi-certificate.sh` instead. The script saves the
certificate to `engaidro-sample/config/nifi.pem` and prints its fingerprint.

**Step 5: build and start the sample.**

```powershell
./mvnw install -DskipTests
```

```powershell
./mvnw -pl engaidro-sample spring-boot:run "-Dspring-boot.run.profiles=local"
```

Look for this line in the output. It means EngAidro connected and logged in:

```
Connected to Apache NiFi 2.13.0 (NifiClient[https://localhost:8443/nifi-api])
```

**Step 6: use it.** In the NiFi UI, drag a *Process Group* onto the canvas and give it a name. Then, in another
terminal:

```powershell
Invoke-RestMethod http://localhost:8080/api/pipelines
```

```powershell
Invoke-RestMethod http://localhost:8080/actuator/health
```

The first command lists your process group; the second shows NiFi's version and status under `components.nifi`.
The [sample README](../engaidro-sample/README.md) lists every endpoint, including start and stop.

To stop NiFi later, run `docker compose -f engaidro-sample/compose.yaml down`. Your flow and NiFi's certificate are
kept in a Docker volume; add `-v` to delete them too.

---

## 3. Install EngAidro

EngAidro is not published to Maven Central yet. Until it is, build it once on your machine:

```powershell
./mvnw install -DskipTests
```

`install` builds every module and copies the jars to your local Maven repository (`~/.m2/repository`). From then
on, any project on your machine can use EngAidro as a normal dependency. Run the command again after you pull a new
version.

To also run the tests, use `./mvnw install` instead. It takes a few minutes, and the integration tests need Docker
running.

---

## 4. Add EngAidro to your application

Add **one** dependency to your application's `pom.xml`:

```xml
<dependency>
    <groupId>io.github.lazarodevelop</groupId>
    <artifactId>engaidro-spring-boot-starter</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

That single dependency brings in:

- `engaidro-client`, the code that talks to NiFi;
- `engaidro-spring-boot-autoconfigure`, the code that creates the client for you;
- Spring's `RestClient` and Jackson, if your application did not have them already.

Using Gradle? The equivalent is `implementation("io.github.lazarodevelop:engaidro-spring-boot-starter:0.1.0-SNAPSHOT")`,
with `mavenLocal()` in your repositories.

If you start your application now, it **fails on purpose** and tells you what is missing:

```
Invalid value '' for configuration property 'engaidro.base-url' ...
EngAidro needs the URL of the Apache NiFi REST API, for example https://localhost:8443/nifi-api.
Set it, or set engaidro.enabled=false
```

The next section fixes that.

---

## 5. Connect to your NiFi

All settings go in your application's `application.yml` (or `application.properties`). Your IDE suggests them
as you type `engaidro.`.

### 5.1 Set the base URL

The base URL is the address of NiFi's REST API: the address of the NiFi UI with `/nifi-api` instead of `/nifi`.

| NiFi UI address | `engaidro.base-url` |
|---|---|
| `https://localhost:8443/nifi` | `https://localhost:8443/nifi-api` |
| `https://nifi.example.com/nifi` | `https://nifi.example.com/nifi-api` |

If you leave the path out (`https://localhost:8443`), EngAidro adds `/nifi-api` for you.

```yaml
engaidro:
  base-url: https://localhost:8443/nifi-api
```

NiFi only answers on host names and ports it knows. If you use an address other than the one in NiFi's
`nifi.web.proxy.host` setting, NiFi rejects every request. See [section 9](#9-troubleshooting).

### 5.2 Trust NiFi's certificate

NiFi 2 always uses HTTPS. Java only connects to servers whose certificate it trusts, and NiFi's own certificate is
self-signed, so you have to tell your application to trust it.

**Step 1: get the certificate.** Pick the case that matches your NiFi:

- **NiFi created its own certificate** (default, typical in development): export it with the script from the
  repository. Set the host and port of your NiFi:

  ```powershell
  ./engaidro-sample/scripts/export-nifi-certificate.ps1 -NifiHost localhost -Port 8443 -OutFile src/main/resources/nifi.pem
  ```

  Or with openssl:

  ```powershell
  openssl s_client -connect localhost:8443 -showcerts
  ```

  Then copy the block from `-----BEGIN CERTIFICATE-----` to `-----END CERTIFICATE-----` into `nifi.pem`.
- **Your organization's certificate authority issued NiFi's certificate**: ask for the authority's certificate in
  PEM format. Trusting it trusts every server it issued certificates for.

**Step 2: declare an SSL bundle.** An SSL bundle is Spring Boot's standard way to name a set of certificates. Here
the bundle is called `nifi`:

```yaml
spring:
  ssl:
    bundle:
      pem:
        nifi:
          truststore:
            certificate: classpath:nifi.pem     # file in src/main/resources; or file:/path/to/nifi.pem
```

**Step 3: tell EngAidro to use it.**

```yaml
engaidro:
  ssl:
    bundle: nifi
```

If NiFi's certificate is issued by an authority that Java already trusts, as with a public certificate, skip this
section entirely.

### 5.3 Choose how to log in

Set `engaidro.auth.type` to match how your NiFi is secured.

**Single user** (NiFi's default: one username and password).

```yaml
engaidro:
  auth:
    type: single-user
    username: admin
    password: ${NIFI_PASSWORD}
```

EngAidro exchanges the password for an access token, reuses the token, and gets a new one when it expires. With
the official Docker image, the credentials are the values of `SINGLE_USER_CREDENTIALS_USERNAME` and
`SINGLE_USER_CREDENTIALS_PASSWORD`.

**Bearer token** (NiFi connected to an identity provider such as Keycloak or another OpenID Connect provider).

```yaml
engaidro:
  auth:
    type: bearer
    token: ${NIFI_TOKEN}
```

A token in a property never changes, so this suits long-lived tokens. For tokens that expire, supply them from code
(see [section 7.3](#73-take-connection-details-from-somewhere-else)).

**Mutual TLS** (NiFi identifies the application by a client certificate). The SSL bundle must also hold the client
key; a PKCS#12 file is the most common format:

```yaml
spring:
  ssl:
    bundle:
      jks:
        nifi:
          keystore:
            location: file:/secrets/client.p12
            password: ${CLIENT_KEYSTORE_PASSWORD}
            type: PKCS12
          truststore:
            location: file:/secrets/truststore.p12
            password: ${TRUSTSTORE_PASSWORD}
            type: PKCS12

engaidro:
  auth:
    type: mtls
  ssl:
    bundle: nifi
```

In NiFi, grant the certificate's identity (its distinguished name) the policies it needs.

**None** (`type: none`, the default) only fits a NiFi running over plain HTTP without security, which should only
exist on a developer machine.

### 5.4 Keep secrets out of your files

Never write a password or token directly in `application.yml`. Two common options:

- **A placeholder** such as `${NIFI_PASSWORD}`, as in the examples above. Spring Boot replaces it with the
  environment variable `NIFI_PASSWORD`.
- **The property itself as an environment variable.** Spring Boot maps `ENGAIDRO_AUTH_PASSWORD` to
  `engaidro.auth.password` automatically. This works for every property, which is handy in Docker and Kubernetes.

EngAidro never prints passwords or tokens, not even in its own `toString()` output.

### 5.5 A complete configuration

```yaml
spring:
  application:
    name: orders-service              # NiFi records changes as made by "engaidro-orders-service"
  ssl:
    bundle:
      pem:
        nifi:
          truststore:
            certificate: classpath:nifi.pem

engaidro:
  base-url: https://localhost:8443/nifi-api
  auth:
    type: single-user
    username: admin
    password: ${NIFI_PASSWORD}
  ssl:
    bundle: nifi
  connect-timeout: 5s                 # optional
  read-timeout: 30s                   # optional
  startup:
    verify-connection: true           # recommended while you set things up
```

### 5.6 Check that it works

With `engaidro.startup.verify-connection: true`, EngAidro calls NiFi while your application starts:

- **If everything is right**, you see `Connected to Apache NiFi 2.13.0 (...)` in the log.
- **If something is wrong**, the application stops with a message that explains the problem and the fix. See
  [section 9](#9-troubleshooting).

Once the connection works, you can set it back to `false`. Then your application also starts while NiFi is down
(for example during a NiFi restart), and the health indicator reports the problem instead.

---

## 6. Use NifiClient in your code

### 6.1 Get the client

Ask for `NifiClient` in a constructor, like any other bean:

```java
@Service
class PipelineService {

    private final NifiClient nifi;

    PipelineService(NifiClient nifi) {
        this.nifi = nifi;
    }
}
```

There is a single shared instance. It is thread-safe, so you can use it from anywhere.

### 6.2 Find the identifiers

Operations take NiFi identifiers such as `2f1c6e4a-0190-1000-...`. To find them:

- In the NiFi UI, right-click a process group or controller service and choose **Configure**: the dialog shows its
  **Id**.
- From code, list them: `nifi.processGroups().children("root")` returns the groups at the top level, each with its
  `id()` and `name()`.

The alias `"root"` always means the top-level group, so `nifi.processGroups().start("root")` starts the whole flow.

### 6.3 What you can do

```java
// The instance as a whole
NifiAbout about = nifi.system().about();
String version = about.version();                       // "2.13.0"

FlowStatus status = nifi.system().status();
int running = status.runningCount();
long queued = status.flowFilesQueued();

// Process groups
List<ProcessGroup> groups = nifi.processGroups().children("root");
ProcessGroup group = nifi.processGroups().get(groupId);
boolean anythingInvalid = group.invalidCount() > 0;

nifi.processGroups().start(groupId);                    // starts everything inside, nested groups included
nifi.processGroups().stop(groupId);

// Controller services
List<ControllerService> services = nifi.controllerServices().listByProcessGroup(groupId);
ControllerService service = nifi.controllerServices().enable(serviceId);
nifi.controllerServices().disable(serviceId);
```

Things to know:

- **Start and stop can be repeated safely.** Starting a group that is already running does nothing.
- **Components that cannot run stay stopped.** `start` skips processors that are invalid or that use a disabled
  controller service. Check `invalidCount()` if something does not start.
- **Enabling a controller service takes a moment.** NiFi does it in the background, so right after `enable(...)` the
  state is usually `ENABLING`. If you must wait, poll:

  ```java
  nifi.controllerServices().enable(serviceId);
  while (!nifi.controllerServices().get(serviceId).isEnabled()) {
      Thread.sleep(500);                                // add a timeout in real code
  }
  ```

- **Disabling a controller service fails while running processors still use it.** Stop the group first.

### 6.4 Handle errors

Every failure is a `NifiClientException`, so one `catch` covers everything. Catch a subclass when you want to react
to a specific case:

```java
try {
    nifi.processGroups().start(groupId);
}
catch (NifiNotFoundException ex) {
    // the group does not exist (deleted, or wrong id)
}
catch (NifiConnectionException ex) {
    // NiFi is unreachable: retry later
}
catch (NifiClientException ex) {
    // anything else; ex.getMessage() explains what happened
}
```

| Exception | Meaning | Useful methods |
|---|---|---|
| `NifiConnectionException` | NiFi cannot be reached at all | `getBaseUrl()`, `getCause()` |
| `NifiAuthenticationException` | NiFi rejected the credentials (401) or permissions (403) | `getStatusCode()` |
| `NifiNotFoundException` | The component does not exist (404) | `getReason()` |
| `NifiConflictException` | Someone else changed the component at the same moment, even after one automatic retry | `getReason()` |
| `NifiApiException` | Any other error answered by NiFi | `getStatusCode()`, `getReason()`, `getResponseBody()` |

---

## 7. Customize the client

EngAidro creates its beans only when your application has not created them already. That gives you several ways
to change its behavior, from a small tweak to a full replacement.

### 7.1 Adjust the client

Declare a `NifiClientBuilderCustomizer` to change the client while keeping everything else EngAidro configures:

```java
@Bean
NifiClientBuilderCustomizer nifiHeaders() {
    return (builder) -> builder
        .clientId("orders-service")
        .customize((rest) -> rest.defaultHeader("X-Request-Source", "orders-service"));
}
```

### 7.2 Replace the client

Declare your own `NifiClient` bean. EngAidro sees it and does not create one:

```java
@Bean
NifiClient nifiClient() {
    return NifiClient.builder("https://nifi.example.com")
        .authentication(NifiAuthentication.singleUser("admin", password))
        .sslContext(sslContext)
        .build();
}
```

### 7.3 Take connection details from somewhere else

Declare a `NifiConnectionDetails` bean when the URL, the credentials or the certificates do not come from
properties: a secrets manager, a token that rotates, or a container in a test. `engaidro.base-url`,
`engaidro.auth.*` and `engaidro.ssl.bundle` are then ignored, while timeouts and the other settings still apply.

```java
@Bean
NifiConnectionDetails nifiConnectionDetails(TokenService tokens, SslBundles sslBundles) {
    return new NifiConnectionDetails() {

        @Override
        public String getBaseUrl() {
            return "https://nifi.example.com/nifi-api";
        }

        @Override
        public NifiAuthentication getAuthentication() {
            // Asked on every request, so a refreshed token is picked up immediately
            return NifiAuthentication.bearer(tokens::currentAccessToken);
        }

        @Override
        public SslBundle getSslBundle() {
            return sslBundles.getBundle("nifi");
        }
    };
}
```

### 7.4 Change every HTTP client at once

EngAidro builds on Spring Boot's `RestClient.Builder`. Spring Boot's `RestClientCustomizer` beans therefore apply to
NiFi calls too, and so do Spring Boot's HTTP client metrics and tracing.

### 7.5 Turn EngAidro off

Set `engaidro.enabled=false`, for example in tests that do not need NiFi. No EngAidro bean is created, and no
settings are checked.

---

## 8. Health and monitoring

If your application includes Spring Boot Actuator (`spring-boot-starter-actuator`), EngAidro adds a `nifi` health
indicator. To see its details over HTTP:

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health
  endpoint:
    health:
      show-details: always      # or "when-authorized" in production
```

`GET /actuator/health` then includes:

```json
"nifi": {
  "status": "UP",
  "details": {
    "version": "2.13.0",
    "activeThreads": 0,
    "flowFilesQueued": 0,
    "bytesQueued": 0,
    "running": 1,
    "stopped": 0,
    "invalid": 0,
    "disabled": 0
  }
}
```

- `UP` means NiFi answered and accepted the credentials.
- `DOWN` means it did not. The `error` detail says why.
- Invalid or stopped components do **not** make it `DOWN`: they describe your flow, not the connection. Restarting
  your application would not fix them, so a Kubernetes probe should not react to them.

To turn the indicator off: `management.health.nifi.enabled=false`.

---

## 9. Troubleshooting

Turn on `engaidro.startup.verify-connection: true` while you investigate. Problems then appear at startup, with an
explanation, instead of on the first call.

| The message contains | Cause | Fix |
|---|---|---|
| `Invalid value '' for configuration property 'engaidro.base-url'` | No base URL | Set `engaidro.base-url`, or `engaidro.enabled=false` |
| `... presented a TLS certificate that this application does not trust` | Java does not trust NiFi's certificate | [Section 5.2](#52-trust-nifis-certificate) |
| `The TLS certificate of Apache NiFi does not cover the host name` | You connect by a name or IP address that is not in the certificate, for example `127.0.0.1` instead of `localhost` | Use a host name listed in the certificate |
| `Apache NiFi is not reachable at ... the connection was refused` | NiFi is not running, or the host or port is wrong | Start NiFi; check the URL |
| `... did not respond in time` | Network problem, or NiFi overloaded | Check access to NiFi; raise `engaidro.connect-timeout` / `read-timeout` |
| `The host name in ... could not be resolved` | Typo in the host name, or DNS problem | Check `engaidro.base-url` |
| `Apache NiFi rejected the username or password` | Wrong single-user credentials | Check `engaidro.auth.username` and `password` |
| `Apache NiFi requires authentication and rejected the request` (HTTP 401) | No credentials configured, or the token expired | Set `engaidro.auth.type` and its credentials |
| `... authenticated the request ... but denied access (HTTP 403)` | The user or certificate lacks NiFi permissions | Grant policies in NiFi (for example "view the user interface", "operate the component") |
| `Apache NiFi refused requests addressed to 'host:port'` | NiFi does not accept that host name or port (`421 Invalid Port Requested` or `400 Invalid SNI`) | Add `host:port` to `nifi.web.proxy.host` in NiFi (`NIFI_WEB_PROXY_HOST` in Docker) and restart NiFi |
| `... is 'none' but credentials are configured` | Username or token set, `auth.type` forgotten | Set `engaidro.auth.type` |
| `... is required when auth.type is ...` | A required credential is missing | Add the property the message names |
| `SSL bundle name '...' cannot be found` | `engaidro.ssl.bundle` names a bundle that is not declared | Declare it under `spring.ssl.bundle` |
| `required a bean of type 'NifiClient' that could not be found` | EngAidro is disabled, or the starter is not a dependency | Check `engaidro.enabled` and your `pom.xml` |

### See what Spring Boot decided

Start your application with `--debug`. Spring Boot then prints a *condition evaluation report* that says, for each
auto-configuration, whether it was applied and why:

```
NifiAutoConfiguration matched:
   - @ConditionalOnClass found required classes 'io.github.lazarodevelop.engaidro.client.NifiClient', ...
   - @ConditionalOnBooleanProperty (engaidro.enabled=true) matched
```

---

## 10. Using the client without Spring Boot

`engaidro-client` does not depend on Spring Boot, only on Spring Framework's `RestClient` and Jackson. Add it
instead of the starter:

```xml
<dependency>
    <groupId>io.github.lazarodevelop</groupId>
    <artifactId>engaidro-client</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

Then build the client yourself:

```java
// Trust NiFi's certificate (nifi.pem) with plain Java
KeyStore trustStore = KeyStore.getInstance(KeyStore.getDefaultType());
trustStore.load(null, null);
try (InputStream pem = Files.newInputStream(Path.of("nifi.pem"))) {
    trustStore.setCertificateEntry("nifi", CertificateFactory.getInstance("X.509").generateCertificate(pem));
}
TrustManagerFactory trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
trust.init(trustStore);
SSLContext sslContext = SSLContext.getInstance("TLS");
sslContext.init(null, trust.getTrustManagers(), null);

NifiClient nifi = NifiClient.builder("https://localhost:8443/nifi-api")
    .authentication(NifiAuthentication.singleUser("admin", System.getenv("NIFI_PASSWORD")))
    .sslContext(sslContext)
    .connectTimeout(Duration.ofSeconds(5))
    .readTimeout(Duration.ofSeconds(30))
    .build();

System.out.println(nifi.system().about().version());
```

Create the client once and share it: it is thread-safe and reuses connections.

---

## 11. Frequently asked questions

**Does EngAidro start or install NiFi?**
No. NiFi runs as its own server. EngAidro connects to it, the same way a database driver connects to a database.

**Does it work with NiFi 1.x?**
No. It targets NiFi 2.x, which is what Apache maintains.

**Can I connect to several NiFi instances?**
Yes. Create one `NifiClient` bean per instance with `NifiClient.builder(...)`. EngAidro then backs off, because
clients already exist. Mark one of them `@Primary` if you also want the health indicator, which uses a single client.

**Will my application fail to start if NiFi is down?**
Only if `engaidro.startup.verify-connection` is `true`. With the default (`false`), the client is created without
contacting NiFi, and the first call fails with a `NifiConnectionException`.

**How do I write tests for my application without a NiFi?**
Set `engaidro.enabled=false` in the test configuration, or replace `NifiClient` with a mock (`@MockitoBean`). The
sample's `PipelineControllerTests` shows the second approach.

**What happens when the access token expires?**
With `single-user`, EngAidro gets a new token and repeats the request once, without your code noticing.

**Is it safe to call `start` twice?**
Yes. Operations set a state (running, stopped, enabled, disabled) rather than toggle it, so repeating them has no
further effect.
