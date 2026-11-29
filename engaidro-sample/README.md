# EngAidro sample application

A Spring Boot application that orchestrates a local [Apache NiFi](https://nifi.apache.org/) through EngAidro. It
contains no NiFi configuration code: the `NifiClient` its controllers use is auto-configured from properties.

## Run it

Requirements: Java 21+ and Docker (Docker Engine with the Compose plugin on Linux, Docker Desktop on Windows and
macOS). The [user guide](../docs/user-guide.md#set-up-your-machine) explains how to install them. Run every command
from the repository root; commands without a label are the same on every system.

1. Choose the NiFi credentials. Copy the example file, then set your own password (at least 12 characters):

   Linux and macOS:

   ```bash
   cp engaidro-sample/.env.example engaidro-sample/.env
   ```

   Windows (PowerShell):

   ```powershell
   Copy-Item engaidro-sample/.env.example engaidro-sample/.env
   ```

2. Start NiFi. It takes about a minute to become healthy:

   ```shell
   docker compose -f engaidro-sample/compose.yaml up -d
   ```

3. Trust NiFi's self-signed certificate. This writes `engaidro-sample/config/nifi.pem`, which git ignores:

   Linux and macOS (needs `openssl`):

   ```bash
   ./engaidro-sample/scripts/export-nifi-certificate.sh
   ```

   Windows (PowerShell):

   ```powershell
   powershell -ExecutionPolicy Bypass -File engaidro-sample/scripts/export-nifi-certificate.ps1
   ```

   The certificate is kept in the `nifi-conf` Docker volume, so it survives restarts. Export it again only after
   removing the volume (`docker compose -f engaidro-sample/compose.yaml down -v`).

4. Build the modules once, then start the application with the `local` profile:

   ```shell
   ./mvnw install -DskipTests
   ```

   ```shell
   ./mvnw -pl engaidro-sample spring-boot:run "-Dspring-boot.run.profiles=local"
   ```

   On startup it logs `Connected to Apache NiFi 2.13.0`. If something is wrong, startup fails with an explanation
   of the cause and how to fix it.

## Try it

| Request | What it does |
|---|---|
| `GET http://localhost:8080/actuator/health` | NiFi health, version and flow counts under `components.nifi` |
| `GET http://localhost:8080/api/pipelines` | Process groups directly under the NiFi root |
| `GET http://localhost:8080/api/pipelines/{id}` | One process group |
| `POST http://localhost:8080/api/pipelines/{id}/start` | Starts every component in the group |
| `POST http://localhost:8080/api/pipelines/{id}/stop` | Stops every component in the group |
| `GET http://localhost:8080/api/pipelines/{id}/controller-services` | Controller services of the group |
| `POST http://localhost:8080/api/controller-services/{id}/enable` | Enables a controller service |
| `POST http://localhost:8080/api/controller-services/{id}/disable` | Disables a controller service |

Linux and macOS:

```bash
curl http://localhost:8080/api/pipelines
```

```bash
curl -i -X POST http://localhost:8080/api/pipelines/<id>/start
```

Windows (PowerShell):

```powershell
Invoke-RestMethod http://localhost:8080/api/pipelines
```

```powershell
Invoke-WebRequest -UseBasicParsing -Method Post http://localhost:8080/api/pipelines/<id>/start
```

NiFi errors come back as [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) problem responses:

| Status | Meaning |
|---|---|
| 404 | The component does not exist in NiFi |
| 409 | The component was modified concurrently |
| 502 | NiFi rejected the request or this application's credentials |
| 503 | NiFi cannot be reached |

Create a process group in the NiFi UI at <https://localhost:8443/nifi> to see it in `/api/pipelines`.

## How it is configured

- [`application.yml`](src/main/resources/application.yml) works without NiFi; the tests use it.
- [`application-local.yml`](src/main/resources/application-local.yml) adds the single-user login and the SSL bundle,
  and turns on startup verification. It reads `NIFI_USERNAME` and `NIFI_PASSWORD` from the same `.env` file
  that `compose.yaml` uses, so NiFi and the application always agree.
