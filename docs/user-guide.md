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

EngAidro works on **Linux, Windows and macOS**. Every build on GitHub runs on Linux (Ubuntu).

| Tool | Why | Check |
|---|---|---|
| Java 21 or later | EngAidro and Spring Boot 4 need it | `java -version` |
| Git | To download EngAidro | `git --version` |
| Docker with Compose | Only to run a local NiFi (the sample and the integration tests use it) | `docker compose version` |
| A Spring Boot 4.1 application | The application that will control NiFi. Create one at [start.spring.io](https://start.spring.io) if you have none | — |

You do **not** need to install Maven: the project includes the Maven Wrapper (`mvnw`), which downloads the right
Maven version the first time you use it.

### Set up your machine

Skip the steps for anything that the *Check* column above already shows as installed.

**Linux.** On Linux, Docker is a system service that you use from the terminal; you do not need Docker Desktop. The
commands below are for Ubuntu and Debian; other distributions have the same packages under similar names.

1. Install Java and Git:

   ```bash
   sudo apt update && sudo apt install -y openjdk-21-jdk git curl openssl
   ```

   On Fedora, use `sudo dnf install java-21-openjdk-devel git curl openssl`. If your distribution has no Java 21
   package (Debian 12, for example, stops at 17), install Java with [SDKMAN!](https://sdkman.io) instead, which
   works on any distribution: `sdk list java` shows the available builds, and
   `sdk install java <identifier>` installs one, for example the newest `21.x.y-tem` (Temurin 21).

2. Install Docker Engine and its Compose plugin. Docker's convenience script detects your distribution and adds
   Docker's own package repository, which is the quickest way on a developer machine:

   ```bash
   curl -fsSL https://get.docker.com -o get-docker.sh && sudo sh get-docker.sh
   ```

   If you prefer to add the repository yourself, or the machine is a server, follow
   [Install Docker Engine](https://docs.docker.com/engine/install/) for your distribution. Avoid mixing these
   packages with your distribution's own Docker packages (`docker.io`, `docker-compose`), which may conflict
   with them.

3. Make sure the Docker service is running, and that it starts with the machine:

   ```bash
   sudo systemctl enable --now docker
   ```

4. Let your user run Docker without `sudo`. Testcontainers, which runs the integration tests, needs this:

   ```bash
   sudo usermod -aG docker $USER
   ```

   Log out and back in (or run `newgrp docker` in the current terminal) for the change to apply. Members of the
   `docker` group have root-level control of the machine; on a shared machine, read Docker's
   [post-installation steps](https://docs.docker.com/engine/install/linux-postinstall/) first, which also describe
   rootless mode.

5. Check: `docker run --rm hello-world` prints "Hello from Docker!" without `sudo`.

**Windows.** Install a JDK 21 (for example [Eclipse Temurin](https://adoptium.net), or
`winget install EclipseAdoptium.Temurin.21.JDK`), [Git for Windows](https://git-scm.com) and
[Docker Desktop](https://www.docker.com/products/docker-desktop/). Start Docker Desktop before using Docker: its
whale icon in the taskbar must say it is running.

**macOS.** Install a JDK 21 (`brew install --cask temurin@21`, or SDKMAN!) and Docker Desktop, or another Docker
runtime such as [Colima](https://github.com/abiosoft/colima). macOS uses the same commands as Linux in the rest of
this guide.

### Commands in this guide

Most commands are the same on every system. When they differ, the guide shows two versions:

- **Linux and macOS**: run them in a terminal (bash or zsh).
- **Windows**: run them in PowerShell.

Commands with no label work in both. Always run them from the folder the step says, usually the repository root.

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

```shell
git clone --branch v0.1.1 https://github.com/LazaroDevelop/engaidro.git
```

```shell
cd engaidro
```

**Step 2: choose a password for your local NiFi.** NiFi requires at least 12 characters. Copy the example file:

Linux and macOS:

```bash
cp engaidro-sample/.env.example engaidro-sample/.env
```

Windows:

```powershell
Copy-Item engaidro-sample/.env.example engaidro-sample/.env
```

Open `engaidro-sample/.env` in any editor (for example `nano engaidro-sample/.env` in a Linux terminal) and replace
`change-me-please` with your own password. Both NiFi and the sample read this file, so they always agree. Git
ignores it, so it is never committed.

**Step 3: start NiFi in Docker.** On Windows and macOS, start Docker Desktop first; on Linux, the Docker service is
already running if you followed [Set up your machine](#set-up-your-machine).

```shell
docker compose -f engaidro-sample/compose.yaml up -d
```

The first time, Docker downloads the NiFi image (about 1.3 GB). NiFi then needs about a minute to start. It is
ready when this command shows `healthy`:

```shell
docker inspect -f '{{.State.Health.Status}}' engaidro-nifi
```

You can now open the NiFi UI at <https://localhost:8443/nifi>. Your browser will warn about the certificate,
because NiFi created its own. Log in with `admin` and your password.

**Step 4: make the sample trust NiFi's certificate.** The script saves the certificate to
`engaidro-sample/config/nifi.pem` and prints its fingerprint.

Linux and macOS (needs `openssl`, which most systems include):

```bash
./engaidro-sample/scripts/export-nifi-certificate.sh
```

Windows:

```powershell
powershell -ExecutionPolicy Bypass -File engaidro-sample/scripts/export-nifi-certificate.ps1
```

Windows blocks unsigned scripts by default; `-ExecutionPolicy Bypass` lifts that block only for this one run and
changes no setting.

**Step 5: build and start the sample.**

```shell
./mvnw install -DskipTests
```

```shell
./mvnw -pl engaidro-sample spring-boot:run "-Dspring-boot.run.profiles=local"
```

The first build downloads Maven and every dependency, so it takes a few minutes. On Linux, if `./mvnw` answers
`Permission denied`, the file lost its executable flag (this happens when you download a ZIP instead of using
`git clone`); fix it with `chmod +x mvnw engaidro-sample/scripts/*.sh`.

Look for this line in the output. It means EngAidro connected and logged in:

```
Connected to Apache NiFi 2.13.0 (NifiClient[https://localhost:8443/nifi-api])
```

**Step 6: use it.** In the NiFi UI, drag a *Process Group* onto the canvas and give it a name. Then, in another
terminal:

Linux and macOS:

```bash
curl http://localhost:8080/api/pipelines
```

```bash
curl http://localhost:8080/actuator/health
```

Windows:

```powershell
Invoke-RestMethod http://localhost:8080/api/pipelines
```

```powershell
Invoke-RestMethod http://localhost:8080/actuator/health
```

The first command lists your process group; the second shows NiFi's version and status under `components.nifi`.
To start the group, copy its `id` from the first answer and send a `POST`:

Linux and macOS:

```bash
curl -i -X POST http://localhost:8080/api/pipelines/<id>/start
```

Windows:

```powershell
Invoke-WebRequest -UseBasicParsing -Method Post http://localhost:8080/api/pipelines/<id>/start
```

The answer is `204 No Content`, and the group shows as running in the NiFi UI. The
[sample README](../engaidro-sample/README.md) lists every endpoint.

To stop NiFi later, run `docker compose -f engaidro-sample/compose.yaml down`. Your flow and NiFi's certificate are
kept in a Docker volume; add `-v` to delete them too.

---

## 3. Install EngAidro

EngAidro is published to [GitHub Packages](https://github.com/LazaroDevelop/engaidro/packages), GitHub's own
Maven repository. It is not on Maven Central yet. You have two ways to get it:

| Option | When to choose it |
|---|---|
| [A. From GitHub Packages](#a-from-github-packages) | You want Maven to download EngAidro like any other dependency |
| [B. Build it yourself](#b-build-it-yourself) | You do not want a GitHub token, or you want a version that is not released |

### A. From GitHub Packages

GitHub Packages asks for a login before it hands out any file, even for public projects. That is how GitHub
works, not an EngAidro setting. You do this once per machine.

**Step 1: create a GitHub token that can only read packages.**

1. Sign in to GitHub and open **Settings** > **Developer settings** > **Personal access tokens** >
   **Tokens (classic)**.
2. Choose **Generate new token (classic)**.
3. Give it a name (for example `maven-read-packages`), an expiration date, and tick only **`read:packages`**.
4. Choose **Generate token** and copy it. GitHub shows it only once.

The token must be a *classic* one: GitHub Packages does not accept fine-grained tokens for Maven. With only
`read:packages` it cannot change anything in your account.

**Step 2: keep the token in environment variables**, never in a file you commit. Set your GitHub user name and
the token for the terminal you build from:

Linux and macOS:

```bash
export GITHUB_USER='your-github-user'
export GITHUB_TOKEN='the-token-you-copied'
```

Windows:

```powershell
$env:GITHUB_USER = 'your-github-user'
$env:GITHUB_TOKEN = 'the-token-you-copied'
```

To keep them across terminals, add the two `export` lines to `~/.bashrc` (or `~/.zshrc` on macOS). On Windows,
run `[Environment]::SetEnvironmentVariable('GITHUB_TOKEN', 'the-token-you-copied', 'User')` once (and the same
for `GITHUB_USER`), then open a new terminal.

**Step 3: tell Maven how to log in.** Maven reads logins from `~/.m2/settings.xml`. Create the file if it does
not exist. If it exists, add only the `<server>` element inside its `<servers>`:

```xml
<settings>
    <servers>
        <server>
            <id>github-engaidro</id>
            <username>${env.GITHUB_USER}</username>
            <password>${env.GITHUB_TOKEN}</password>
        </server>
    </servers>
</settings>
```

`${env.GITHUB_TOKEN}` makes Maven read the token from the environment variable, so the file holds no secret.

**Step 4: tell your project where EngAidro is.** Add this to your application's `pom.xml`, next to
`<dependencies>`. The `<id>` must be the same as the server's `<id>` in `settings.xml`: that is how Maven knows
which login to use for this repository.

```xml
<repositories>
    <repository>
        <id>github-engaidro</id>
        <url>https://maven.pkg.github.com/LazaroDevelop/engaidro</url>
    </repository>
</repositories>
```

Maven still downloads everything else from Maven Central, as before. Only EngAidro comes from GitHub Packages.

Using Gradle? Add the repository with the same credentials:

```kotlin
repositories {
    mavenCentral()
    maven {
        url = uri("https://maven.pkg.github.com/LazaroDevelop/engaidro")
        credentials {
            username = System.getenv("GITHUB_USER")
            password = System.getenv("GITHUB_TOKEN")
        }
    }
}
```

If the build later fails with `401 Unauthorized` or `Could not find artifact io.github.lazarodevelop:...`, see
[Troubleshooting](#problems-with-your-machine).

### B. Build it yourself

Build EngAidro once on your machine, from the repository you cloned in
[section 2](#2-try-it-in-five-minutes-with-the-sample):

```shell
./mvnw install -DskipTests
```

`install` builds every module and copies the jars to your local Maven repository (`~/.m2/repository`). From then
on, any project on your machine can use EngAidro as a normal dependency, with no `<repositories>` entry and no
token.

The `--branch v0.1.1` in `git clone` downloads the released version 0.1.1, which is the version your `pom.xml` will
ask for in the next section. Without it you get `develop`, where work in progress lives under a `-SNAPSHOT`
version. To move to a later release, check out its tag (`git fetch --tags`, then `git checkout v<version>`), run
`install` again, and change the version in your `pom.xml`. The [releases page](https://github.com/LazaroDevelop/engaidro/releases)
lists them all.

To also run the tests, use `./mvnw install` instead. It takes a few minutes, and the integration tests need Docker
running. On Linux they also need your user in the `docker` group (see [Set up your machine](#set-up-your-machine));
otherwise Testcontainers cannot reach Docker and skips them.

`~/.m2` is your home folder's `.m2` directory: `/home/<you>/.m2` on Linux, `/Users/<you>/.m2` on macOS and
`C:\Users\<you>\.m2` on Windows.

---

## 4. Add EngAidro to your application

Add **one** dependency to your application's `pom.xml`:

```xml
<dependency>
    <groupId>io.github.lazarodevelop</groupId>
    <artifactId>engaidro-spring-boot-starter</artifactId>
    <version>0.1.1</version>
</dependency>
```

That single dependency brings in:

- `engaidro-client`, the code that talks to NiFi;
- `engaidro-spring-boot-autoconfigure`, the code that creates the client for you;
- Spring's `RestClient` and Jackson, if your application did not have them already.

Using Gradle? The equivalent is `implementation("io.github.lazarodevelop:engaidro-spring-boot-starter:0.1.1")`,
with the GitHub Packages repository from [section 3](#a-from-github-packages), or `mavenLocal()` if you built
EngAidro yourself.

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
  EngAidro repository. Run it from **your application's** folder, so the file lands in its `src/main/resources`,
  and set the host and port of your NiFi. Replace `../engaidro` with the place where you cloned EngAidro.

  Linux and macOS:

  ```bash
  ../engaidro/engaidro-sample/scripts/export-nifi-certificate.sh localhost 8443 src/main/resources/nifi.pem
  ```

  Windows:

  ```powershell
  powershell -ExecutionPolicy Bypass -File ../engaidro/engaidro-sample/scripts/export-nifi-certificate.ps1 -NifiHost localhost -Port 8443 -OutFile src/main/resources/nifi.pem
  ```

  Without the script, `openssl` does the same in one line (Linux and macOS):

  ```bash
  openssl s_client -connect localhost:8443 -servername localhost </dev/null 2>/dev/null | openssl x509 -out src/main/resources/nifi.pem
  ```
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

To set an environment variable for the terminal you start the application from:

Linux and macOS:

```bash
export NIFI_PASSWORD='your-password'
```

Windows:

```powershell
$env:NIFI_PASSWORD = 'your-password'
```

The variable lasts until you close that terminal. On a Linux server, where the application usually runs as a
systemd service, put it in the unit's `Environment=` or `EnvironmentFile=` setting instead.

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

### Problems with your machine

These come from the tools around EngAidro, not from EngAidro itself:

| The message contains | System | Cause | Fix |
|---|---|---|---|
| `permission denied while trying to connect to the Docker daemon socket` | Linux | Your user is not in the `docker` group | `sudo usermod -aG docker $USER`, then log out and back in ([Set up your machine](#set-up-your-machine)) |
| `Cannot connect to the Docker daemon ... Is the docker daemon running?` | Linux | The Docker service is stopped | `sudo systemctl start docker` |
| `Cannot connect to the Docker daemon` or `docker: command not found` | Windows, macOS | Docker Desktop is not running | Start Docker Desktop and wait until it says it is running |
| `Could not find a valid Docker environment` (in the tests) | All | Testcontainers cannot reach Docker | Same fixes as the two rows above; the integration tests are skipped until Docker is reachable |
| `./mvnw: Permission denied` | Linux, macOS | The executable flag was lost, usually after downloading a ZIP | `chmod +x mvnw engaidro-sample/scripts/*.sh` |
| `running scripts is disabled on this system` | Windows | PowerShell blocks unsigned scripts | Run the script with `powershell -ExecutionPolicy Bypass -File <script>` |
| `No compiler is provided in this environment` or `release version 21 not supported` | All | Maven runs with an older Java, or a JRE without a compiler | Install a JDK 21 and check `java -version`; on Linux, `sudo update-alternatives --config java` picks the default |
| `port is already allocated` or `Address already in use` | All | Another program uses port 8443 (NiFi) or 8080 (the sample) | Stop that program, or change the port in `compose.yaml` and `NIFI_WEB_PROXY_HOST` |
| `status code: 401` or `Unauthorized` from `maven.pkg.github.com` | All | Maven sent no token, or a wrong one, to GitHub Packages | Check that `GITHUB_USER` and `GITHUB_TOKEN` are set in this terminal (`echo $GITHUB_TOKEN`, or `$env:GITHUB_TOKEN` in PowerShell), that the token is a classic one with `read:packages` and has not expired, and that the `<id>` in `settings.xml` and in `pom.xml` match ([section 3](#a-from-github-packages)) |
| `Could not find artifact io.github.lazarodevelop:...` | All | Maven did not look in GitHub Packages, or that version was never published | Add the `<repositories>` entry from [section 3](#a-from-github-packages), and check the version on the [packages page](https://github.com/LazaroDevelop/engaidro/packages) |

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
    <version>0.1.1</version>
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

**Does it work on Linux?**
Yes. EngAidro is plain Java, so it runs wherever Java 21 runs. Linux is in fact the system it is tested on: every
build on GitHub runs on Ubuntu, integration tests with a real NiFi included. On Linux you need Docker Engine
only, not Docker Desktop (see [Set up your machine](#set-up-your-machine)).

**Can I use Podman instead of Docker?**
Probably, through Podman's Docker-compatible socket, but it is not tested. Reports and fixes are welcome.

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
