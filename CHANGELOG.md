# Changelog

All notable changes to EngAidro are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project follows
[Semantic Versioning](https://semver.org/spec/v2.0.0.html). Before 1.0.0, minor versions may change the public API.

## [Unreleased]

## [0.1.1] - 2026-11-29

No changes to the code or its behavior.

### Added

- Releases are published to [GitHub Packages](https://github.com/LazaroDevelop/engaidro/packages) by a GitHub
  Actions workflow, so applications can depend on EngAidro without building it. The user guide explains the
  token and the Maven or Gradle setup it needs.
- Each module also publishes a `-sources.jar`.

## [0.1.0] - 2026-11-29

First release. Built and tested against Spring Boot 4.1.2, Java 21 and Apache NiFi 2.13.0.

### Added

- **`engaidro-client`**, a Java client for the NiFi 2.x REST API built on Spring Framework's `RestClient`, usable
  with or without Spring Boot:
  - system: `about()` and `status()` of the NiFi instance;
  - process groups: get, root, children, start and stop;
  - controller services: get, list by process group, enable and disable;
  - authentication: none, single user (token obtained, cached and renewed after a 401), bearer token (fixed or
    supplied) and mutual TLS;
  - NiFi revisions handled for the caller, with one retry on a concurrent modification;
  - a typed exception hierarchy (`NifiConnectionException`, `NifiAuthenticationException`,
    `NifiNotFoundException`, `NifiConflictException`, `NifiApiException`) that hides HTTP and JSON details and
    describes connection failures in plain words (refused, timed out, unknown host, TLS handshake).
- **`engaidro-spring-boot-autoconfigure`**, the auto-configuration:
  - a `NifiClient` bean configured from `engaidro.*` properties, validated at startup;
  - TLS through Spring Boot SSL bundles (`engaidro.ssl.bundle`);
  - reuse of Spring Boot's `RestClient.Builder` and its customizers, plus `NifiClientBuilderCustomizer`;
  - `NifiConnectionDetails`, to take connection details from somewhere other than properties;
  - backs off when the application defines its own `NifiClient`, and can be turned off with
    `engaidro.enabled=false`;
  - optional startup verification (`engaidro.startup.verify-connection`);
  - a `nifi` health indicator when Spring Boot Actuator is present;
  - failure analyzers that explain unreachable NiFi, untrusted or mismatched certificates, rejected credentials
    and rejected host names, with how to fix each one;
  - configuration metadata, so IDEs complete and document every property.
- **`engaidro-spring-boot-starter`**, the single dependency applications add.
- **`engaidro-sample`**, a Spring MVC application that lists, starts and stops process groups and enables and
  disables controller services, with a Docker Compose file for a local NiFi and certificate export scripts for
  Linux, macOS and Windows.
- Documentation: README, user guide (Linux, Windows and macOS), technical explanation with diagrams, and
  architecture decision records.
- Continuous integration on GitHub Actions, with integration tests against a real NiFi in Docker.

[Unreleased]: https://github.com/LazaroDevelop/engaidro/compare/v0.1.1...HEAD
[0.1.1]: https://github.com/LazaroDevelop/engaidro/compare/v0.1.0...v0.1.1
[0.1.0]: https://github.com/LazaroDevelop/engaidro/releases/tag/v0.1.0
