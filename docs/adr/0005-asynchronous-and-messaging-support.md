# ADR-0005: Asynchronous and messaging support

- **Status:** Proposed. Not part of v0.1.
- **Date:** 2026-11-29

## Context

The NiFi REST API is synchronous request/response. It has no webhooks or push notifications for control-plane changes. Some users want to:

1. call NiFi without blocking the calling thread, and
2. trigger NiFi operations from a message broker (Kafka, RabbitMQ, ...) instead of an HTTP call into their application.

## Options

**A. Non-blocking client API**

- *A1:* an `AsyncNifiClient` that returns `CompletableFuture` and runs the blocking client on virtual threads. Cheap, and needs no new dependencies.
- *A2:* a `ReactiveNifiClient` on `WebClient`, auto-configured only when WebFlux is on the classpath. Fits reactive applications, but every API has to be implemented twice.

**B. Broker-driven commands (inbound)**

An optional module, `engaidro-spring-boot-messaging`, auto-configures a Spring Cloud Stream `Consumer<NifiCommand>`. Messages such as `{"type":"START_PROCESS_GROUP","id":"..."}` arriving on a configured destination run through `NifiClient`. A reply or result event can be sent with the same correlation id. Because Spring Cloud Stream abstracts the binder, Kafka, RabbitMQ, and others work with no broker-specific code.

**C. Status events (outbound)**

A scheduled poller compares `/flow/status` snapshots and publishes Spring `ApplicationEvent`s, such as `ProcessGroupStateChangedEvent`. Those events can optionally be forwarded to a broker.

## Considerations

- **Security:** anyone who can publish to the command destination can stop production flows. Inbound commands must be opt-in, use an explicit allow-list of command types, and depend on the broker's own authorization.
- **Delivery:** brokers deliver at least once, so commands must be idempotent. Start and stop already are, because their target is a state rather than a toggle.
- **Ordering and conflicts:** NiFi rejects stale revisions with HTTP 409. The command handler must re-read the revision and retry once.
- **Data vs control:** moving data between brokers and NiFi is NiFi's own job (`ConsumeKafka`, `PublishKafka`, ...). This ADR is about control commands only.

## Proposal

1. v0.1 stays synchronous. Its operations target a desired state (`start`, `stop`, `enable`, `disable`) rather than toggling one, so they are idempotent and can later be driven by messages without changes to the client API.
2. Next, add A1, which is small and needs no new dependencies.
3. After that, add B and C in a separate opt-in module, conditional on Spring Cloud Stream being on the classpath and `engaidro.messaging.enabled=true`.
