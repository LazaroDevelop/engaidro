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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import io.github.lazarodevelop.engaidro.autoconfigure.health.NifiHealthContributorAutoConfiguration;
import io.github.lazarodevelop.engaidro.autoconfigure.health.NifiHealthIndicator;
import io.github.lazarodevelop.engaidro.client.testsupport.NifiContainer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import io.github.lazarodevelop.engaidro.autoconfigure.diagnostics.RegisteredFailureAnalyzers;

import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.ssl.SslAutoConfiguration;
import org.springframework.boot.diagnostics.FailureAnalysis;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Health and startup diagnostics against a real Apache NiFi in Docker: each misconfiguration is reproduced for
 * real and must produce the matching failure analysis. Skipped when Docker is not available.
 */
@Testcontainers(disabledWithoutDocker = true)
class NifiDiagnosticsIT {

    @Container
    static final NifiContainer nifi = new NifiContainer();

    @TempDir
    static Path tempDir;

    static String certificateFile;

    @BeforeAll
    static void exportCertificate() throws IOException {
        Path pem = tempDir.resolve("nifi.pem");
        Files.writeString(pem, nifi.certificatePem(), StandardCharsets.US_ASCII);
        certificateFile = "file:" + pem.toAbsolutePath().toString().replace('\\', '/');
    }

    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(SslAutoConfiguration.class, NifiAutoConfiguration.class,
                    NifiHealthContributorAutoConfiguration.class))
            .withPropertyValues("engaidro.auth.type=single-user", "engaidro.auth.username=" + nifi.username(),
                    "engaidro.auth.password=" + nifi.password());
    }

    private ApplicationContextRunner trustingRunner() {
        return runner().withPropertyValues("spring.ssl.bundle.pem.nifi.truststore.certificate=" + certificateFile,
                "engaidro.ssl.bundle=nifi");
    }

    @Test
    void healthIsUpWithTrustedCertificateAndValidCredentials() {
        trustingRunner().withPropertyValues("engaidro.base-url=" + nifi.baseUrl(), "engaidro.startup.verify-connection=true")
            .run((context) -> {
                assertThat(context).hasNotFailed();
                Health health = context.getBean(NifiHealthIndicator.class).health();
                assertThat(health.getStatus()).isEqualTo(Status.UP);
                assertThat(health.getDetails()).containsEntry("version", "2.13.0");
            });
    }

    @Test
    void untrustedCertificateIsExplained() {
        runner().withPropertyValues("engaidro.base-url=" + nifi.baseUrl(), "engaidro.startup.verify-connection=true")
            .run((context) -> assertThat(analysisOf(context.getStartupFailure()).getDescription())
                .contains("does not trust"));
    }

    @Test
    void wrongPasswordIsExplained() {
        trustingRunner()
            .withPropertyValues("engaidro.base-url=" + nifi.baseUrl(), "engaidro.auth.password=not-the-password",
                    "engaidro.startup.verify-connection=true")
            .run((context) -> assertThat(analysisOf(context.getStartupFailure()).getDescription())
                .contains("rejected the username or password"));
    }

    @Test
    void portNotAllowedByNifiIsExplained() {
        trustingRunner()
            .withPropertyValues("engaidro.base-url=" + nifi.unlistedPortBaseUrl(),
                    "engaidro.startup.verify-connection=true")
            .run((context) -> assertThat(analysisOf(context.getStartupFailure()).getDescription())
                .contains("refused requests addressed to", "Invalid Port Requested"));
    }

    @Test
    void hostNameNotInCertificateIsExplained() {
        String byIpAddress = nifi.baseUrl().replace("localhost", "127.0.0.1");
        trustingRunner().withPropertyValues("engaidro.base-url=" + byIpAddress, "engaidro.startup.verify-connection=true")
            .run((context) -> assertThat(analysisOf(context.getStartupFailure()).getDescription())
                .contains("does not cover the host name"));
    }

    @Test
    void healthIsDownWhenCredentialsAreWrong() {
        // Without startup verification the application starts, and the health indicator reports the problem
        trustingRunner().withPropertyValues("engaidro.base-url=" + nifi.baseUrl(), "engaidro.auth.password=wrong-password")
            .run((context) -> {
                assertThat(context).hasNotFailed();
                assertThat(context.getBean(NifiHealthIndicator.class).health().getStatus()).isEqualTo(Status.DOWN);
            });
    }

    /**
     * Applies every registered failure analyzer, as Spring Boot does when startup fails.
     */
    private static FailureAnalysis analysisOf(Throwable failure) {
        assertThat(failure).isNotNull();
        return RegisteredFailureAnalyzers.analyze(failure);
    }
}
