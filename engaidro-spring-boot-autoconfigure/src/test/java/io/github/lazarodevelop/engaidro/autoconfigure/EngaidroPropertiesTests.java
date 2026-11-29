/*
 * Copyright 2026 The EngAidro Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.github.lazarodevelop.engaidro.autoconfigure;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;

import io.github.lazarodevelop.engaidro.autoconfigure.EngaidroProperties.AuthType;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.validation.BindValidationException;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Binding and validation of {@link EngaidroProperties}.
 * <p>
 * {@link ApplicationContextRunner} starts a minimal Spring context per test in milliseconds, with exactly the
 * configuration and properties given, which is how Spring Boot tests its own auto-configurations.
 */
class EngaidroPropertiesTests {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withUserConfiguration(PropertiesConfiguration.class);

    @Test
    void defaultsApplyWhenOnlyBaseUrlIsSet() {
        this.runner.withPropertyValues("engaidro.base-url=https://localhost:8443/nifi-api").run((context) -> {
            EngaidroProperties properties = context.getBean(EngaidroProperties.class);
            assertThat(properties.isEnabled()).isTrue();
            assertThat(properties.getConnectTimeout()).isEqualTo(Duration.ofSeconds(5));
            assertThat(properties.getReadTimeout()).isEqualTo(Duration.ofSeconds(30));
            assertThat(properties.getAuth().getType()).isEqualTo(AuthType.NONE);
            assertThat(properties.getSsl().getBundle()).isNull();
            assertThat(properties.getStartup().isVerifyConnection()).isFalse();
        });
    }

    @Test
    void relaxedBindingAcceptsKebabCaseValuesAndDurations() {
        this.runner
            .withPropertyValues("engaidro.base-url=https://nifi:8443", "engaidro.connect-timeout=2s",
                    "engaidro.read-timeout=1m", "engaidro.auth.type=single-user", "engaidro.auth.username=admin",
                    "engaidro.auth.password=secret", "engaidro.ssl.bundle=nifi",
                    "engaidro.startup.verify-connection=true", "engaidro.client-id=orders-service")
            .run((context) -> {
                EngaidroProperties properties = context.getBean(EngaidroProperties.class);
                assertThat(properties.getConnectTimeout()).isEqualTo(Duration.ofSeconds(2));
                assertThat(properties.getReadTimeout()).isEqualTo(Duration.ofMinutes(1));
                assertThat(properties.getAuth().getType()).isEqualTo(AuthType.SINGLE_USER);
                assertThat(properties.getAuth().getUsername()).isEqualTo("admin");
                assertThat(properties.getSsl().getBundle()).isEqualTo("nifi");
                assertThat(properties.getStartup().isVerifyConnection()).isTrue();
                assertThat(properties.getClientId()).isEqualTo("orders-service");
            });
    }

    @Test
    void environmentVariableStyleIsBound() {
        // ENGAIDRO_AUTH_TYPE=BEARER, as it would be set in a container
        this.runner
            .withPropertyValues("engaidro.base-url=https://nifi:8443", "engaidro.auth.type=BEARER",
                    "engaidro.auth.token=abc")
            .run((context) -> assertThat(context.getBean(EngaidroProperties.class).getAuth().getType())
                .isEqualTo(AuthType.BEARER));
    }

    @Test
    void missingBaseUrlIsAllowedWhenBinding() {
        // A custom NifiConnectionDetails bean can supply the URL; see NifiAutoConfigurationTests
        this.runner.run((context) -> assertThat(context).hasNotFailed());
    }

    @Test
    void baseUrlWithoutSchemeFailsStartup() {
        this.runner.withPropertyValues("engaidro.base-url=localhost:8443")
            .run((context) -> assertInvalid(context, "baseUrl", "must start with http:// or https://"));
    }

    @Test
    void nonPositiveTimeoutFailsStartup() {
        this.runner.withPropertyValues("engaidro.base-url=https://nifi:8443", "engaidro.read-timeout=0s")
            .run((context) -> assertInvalid(context, "readTimeout", "must be a positive duration"));
    }

    @Test
    void singleUserWithoutPasswordFailsStartup() {
        this.runner
            .withPropertyValues("engaidro.base-url=https://nifi:8443", "engaidro.auth.type=single-user",
                    "engaidro.auth.username=admin")
            .run((context) -> assertInvalid(context, "auth.password", "is required when auth.type is 'single-user'"));
    }

    @Test
    void bearerWithoutTokenFailsStartup() {
        this.runner.withPropertyValues("engaidro.base-url=https://nifi:8443", "engaidro.auth.type=bearer")
            .run((context) -> assertInvalid(context, "auth.token", "is required when auth.type is 'bearer'"));
    }

    @Test
    void mtlsWithoutSslBundleFailsStartup() {
        this.runner.withPropertyValues("engaidro.base-url=https://nifi:8443", "engaidro.auth.type=mtls")
            .run((context) -> assertInvalid(context, "ssl.bundle", "is required when auth.type is 'mtls'"));
    }

    @Test
    void credentialsWithoutAuthTypeFailStartup() {
        // A common mistake: username and password set, auth.type forgotten
        this.runner
            .withPropertyValues("engaidro.base-url=https://nifi:8443", "engaidro.auth.username=admin",
                    "engaidro.auth.password=secret")
            .run((context) -> assertInvalid(context, "auth.type", "is 'none' but credentials are configured"));
    }

    @Test
    void disabledSkipsValidation() {
        this.runner.withPropertyValues("engaidro.enabled=false")
            .run((context) -> assertThat(context).hasNotFailed());
    }

    @Test
    void metadataDescribesPropertiesForTheIde() throws IOException {
        // Generated at compile time by spring-boot-configuration-processor
        JsonNode metadata;
        try (InputStream input = new ClassPathResource("META-INF/spring-configuration-metadata.json").getInputStream()) {
            metadata = JsonMapper.builder().build().readTree(input);
        }
        assertThat(metadata.get("properties").valueStream().map((p) -> p.get("name").asString()))
            .contains("engaidro.enabled", "engaidro.base-url", "engaidro.connect-timeout", "engaidro.read-timeout",
                    "engaidro.client-id", "engaidro.auth.type", "engaidro.auth.username", "engaidro.auth.password",
                    "engaidro.auth.token", "engaidro.ssl.bundle", "engaidro.startup.verify-connection");
        assertThat(metadata.get("hints").valueStream().map((h) -> h.get("name").asString()))
            .contains("engaidro.auth.type");
    }

    private static void assertInvalid(AssertableApplicationContext context, String field, String message) {
        assertThat(context).hasFailed();
        assertThat(context.getStartupFailure()).rootCause()
            .isInstanceOf(BindValidationException.class)
            .satisfies((ex) -> assertThat(((BindValidationException) ex).getValidationErrors().getAllErrors())
                .anySatisfy((error) -> {
                    assertThat(error.getDefaultMessage()).contains(message);
                    assertThat(error.toString()).contains("'" + field + "'");
                }));
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(EngaidroProperties.class)
    static class PropertiesConfiguration {

    }
}
