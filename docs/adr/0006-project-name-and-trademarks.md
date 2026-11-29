# ADR-0006: Project name and trademark usage

- **Status:** Accepted
- **Date:** 2026-11-29

## Context

The project integrates two trademarked technologies:

- **Apache NiFi.** The [ASF trademark FAQ](https://www.apache.org/foundation/marks/faq/) says third parties may not use ASF project names in the primary or secondary branding of their products. It allows descriptive forms such as "X for Apache NiFi" or "X, powered by Apache NiFi", provided that "Apache NiFi" is written in full and linked to the project site, an attribution is included, and the project logo is not used.
- **Spring / Spring Boot.** The [Spring trademark guidelines](https://spring.io/trademarks) allow nominative references to the word "Spring". They do not allow product names that combine "Spring" with another word (for example "Spring NiFi"), names that imply Broadcom authorship or endorsement, or the Spring logo. Separately, the Spring Boot reference documentation reserves the `spring-boot` artifact prefix and tells third parties to use `{project}-spring-boot-starter`.

An earlier working name, "NiFi Spring Boot Starter", put the NiFi mark in the product name.

## Decision

- The product name is **EngAidro**. A check in November 2026 found no repositories, users, or packages with this name on GitHub, Maven Central, npm, or PyPI.
- Tagline: "EngAidro — Spring Boot starter for Apache NiFi". "Apache NiFi" is linked to <https://nifi.apache.org/> wherever it first appears.
- Repository: `engaidro`. Artifacts: `engaidro-client`, `engaidro-spring-boot-autoconfigure`, `engaidro-spring-boot-starter`, `engaidro-sample`.
- No Apache NiFi or Spring logos anywhere in the project.
- No `org.springframework` or `org.apache` groupId or package. The project uses `io.github.lazarodevelop`.
- The README carries a trademark attribution and a statement that the project is not affiliated with either organization.
- Code may refer to NiFi descriptively, as in `NifiClient`. This names what the code talks to and is not product branding.

## Consequences

- The project follows both trademark policies and can be promoted publicly without renaming later.
- Search discoverability for "nifi" comes from the tagline, the README, and the GitHub topics (`apache-nifi`, `spring-boot-starter`), not from the name itself.
- This ADR records an engineering reading of public policies. It is not legal advice.
