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

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;

import io.github.lazarodevelop.engaidro.client.exception.NifiApiException;
import io.github.lazarodevelop.engaidro.client.exception.NifiAuthenticationException;
import io.github.lazarodevelop.engaidro.client.exception.NifiClientException;
import io.github.lazarodevelop.engaidro.client.exception.NifiConnectionException;
import io.github.lazarodevelop.engaidro.client.exception.NifiNotFoundException;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import static io.github.lazarodevelop.engaidro.client.MockNifi.url;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ErrorHandlingTests {

    private final MockNifi nifi = MockNifi.create();

    @Test
    void notFoundKeepsNifiMessage() {
        this.nifi.server.expect(requestTo(url("/process-groups/missing")))
            .andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.TEXT_PLAIN)
                .body("Unable to locate group with id 'missing'."));

        assertThatExceptionOfType(NifiNotFoundException.class)
            .isThrownBy(() -> this.nifi.client.processGroups().get("missing"))
            .satisfies((ex) -> {
                assertThat(ex.getStatusCode()).isEqualTo(404);
                assertThat(ex.getMethod()).isEqualTo("GET");
                assertThat(ex.getUri()).isEqualTo(url("/process-groups/missing"));
                assertThat(ex.getResponseBody()).isEqualTo("Unable to locate group with id 'missing'.");
            });
    }

    @Test
    void forbiddenIsAnAuthenticationFailure() {
        this.nifi.server.expect(requestTo(url("/flow/status"))).andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThatExceptionOfType(NifiAuthenticationException.class)
            .isThrownBy(() -> this.nifi.client.system().status());
    }

    @Test
    void misdirectedRequestIsReportedWithItsStatus() {
        // NiFi answers 421 when the Host header is not in nifi.web.proxy.host
        // NiFi's web server answers with an HTML page, as captured from NiFi 2.13.0
        this.nifi.server.expect(requestTo(url("/flow/about")))
            .andRespond(withStatus(HttpStatus.valueOf(421)).contentType(MediaType.TEXT_HTML)
                .body("""
                        <html>
                        <head><title>Error 421 Invalid Port Requested</title></head>
                        <body><h2>HTTP ERROR 421 Invalid Port Requested</h2></body>
                        </html>
                        """));

        assertThatExceptionOfType(NifiApiException.class)
            .isThrownBy(() -> this.nifi.client.system().about())
            .satisfies((ex) -> {
                assertThat(ex.getStatusCode()).isEqualTo(421);
                assertThat(ex.getReason()).isEqualTo("Error 421 Invalid Port Requested");
                assertThat(ex.getResponseBody()).contains("<html>");
            })
            .withMessageEndingWith("/flow/about: Error 421 Invalid Port Requested");
    }

    @Test
    void malformedResponseIsAClientException() {
        this.nifi.server.expect(requestTo(url("/flow/about")))
            .andRespond(withSuccess("{\"about\": {}}", MediaType.APPLICATION_JSON));

        assertThatExceptionOfType(NifiClientException.class)
            .isThrownBy(() -> this.nifi.client.system().about())
            .withMessageContaining("missing about.version");
    }

    @Test
    void unreachableNifiIsAConnectionFailure() throws IOException {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }
        String baseUrl = "http://localhost:" + closedPort + "/nifi-api";
        NifiClient client = NifiClient.builder(baseUrl).connectTimeout(Duration.ofSeconds(2)).build();

        assertThatExceptionOfType(NifiConnectionException.class)
            .isThrownBy(() -> client.system().about())
            .satisfies((ex) -> assertThat(ex.getBaseUrl()).isEqualTo(baseUrl))
            .withMessage("Could not connect to Apache NiFi at " + baseUrl + ": the connection was refused "
                    + "(is NiFi running and listening on that host and port?)");
    }
}
