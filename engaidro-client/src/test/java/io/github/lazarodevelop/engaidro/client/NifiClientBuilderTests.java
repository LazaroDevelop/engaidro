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

package io.github.lazarodevelop.engaidro.client;

import java.time.Duration;

import io.github.lazarodevelop.engaidro.client.auth.NifiAuthentication;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class NifiClientBuilderTests {

    @ParameterizedTest
    @CsvSource({
            "https://nifi:8443, https://nifi:8443/nifi-api",
            "https://nifi:8443/, https://nifi:8443/nifi-api",
            "https://nifi:8443/nifi-api, https://nifi:8443/nifi-api",
            "https://nifi:8443/nifi-api/, https://nifi:8443/nifi-api",
            "http://proxy.example.test/tenant-a/nifi-api, http://proxy.example.test/tenant-a/nifi-api" })
    void baseUrlIsNormalized(String input, String expected) {
        assertThat(NifiClientBuilder.normalizeBaseUrl(input)).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = { "", " ", "localhost:8443", "ftp://nifi:8443", "https:///nifi-api" })
    void invalidBaseUrlIsRejected(String input) {
        assertThatIllegalArgumentException().isThrownBy(() -> NifiClient.builder(input));
    }

    @Test
    void clientCertificateRequiresSslContext() {
        NifiClientBuilder builder = NifiClient.builder("https://nifi:8443")
            .authentication(NifiAuthentication.clientCertificate());

        assertThatIllegalStateException().isThrownBy(builder::build).withMessageContaining("SSLContext");
    }

    @Test
    void nonPositiveTimeoutIsRejected() {
        NifiClientBuilder builder = NifiClient.builder("https://nifi:8443");

        assertThatIllegalArgumentException().isThrownBy(() -> builder.readTimeout(Duration.ZERO));
        assertThatIllegalArgumentException().isThrownBy(() -> builder.connectTimeout(Duration.ofSeconds(-1)));
    }

    @Test
    void toStringShowsBaseUrl() {
        assertThat(NifiClient.builder("https://nifi:8443").build()).hasToString("NifiClient[https://nifi:8443/nifi-api]");
    }
}
