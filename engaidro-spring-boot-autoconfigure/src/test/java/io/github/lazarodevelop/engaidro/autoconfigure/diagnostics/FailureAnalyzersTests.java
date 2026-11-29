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

package io.github.lazarodevelop.engaidro.autoconfigure.diagnostics;

import java.net.ConnectException;
import java.net.http.HttpConnectTimeoutException;
import java.nio.channels.UnresolvedAddressException;

import javax.net.ssl.SSLHandshakeException;

import io.github.lazarodevelop.engaidro.client.exception.NifiApiException;
import io.github.lazarodevelop.engaidro.client.exception.NifiAuthenticationException;
import io.github.lazarodevelop.engaidro.client.exception.NifiConnectionException;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.BeanCreationException;
import org.springframework.boot.diagnostics.FailureAnalysis;
import org.springframework.boot.diagnostics.FailureAnalyzer;
import org.springframework.web.client.ResourceAccessException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Each analyzer receives the startup failure (here wrapped as Spring would wrap it) and must find the NiFi
 * exception in the cause chain.
 */
class FailureAnalyzersTests {

    private static final String BASE_URL = "https://nifi.example.test:8443/nifi-api";

    @Test
    void analyzersAreRegisteredInSpringFactories() {
        assertThat(RegisteredFailureAnalyzers.all())
            .hasAtLeastOneElementOfType(NifiConnectionFailureAnalyzer.class)
            .hasAtLeastOneElementOfType(NifiAuthenticationFailureAnalyzer.class)
            .hasAtLeastOneElementOfType(NifiHostRejectedFailureAnalyzer.class);
    }

    @Test
    void refusedConnection() {
        FailureAnalysis analysis = analyzeConnection(new ConnectException("Connection refused"));

        assertThat(analysis.getDescription()).isEqualTo(
                "Apache NiFi is not reachable at '" + BASE_URL + "': the connection was refused.");
        assertThat(analysis.getAction()).contains("engaidro.base-url", "engaidro.startup.verify-connection=false");
    }

    @Test
    void untrustedCertificate() {
        FailureAnalysis analysis = analyzeConnection(new SSLHandshakeException(
                "PKIX path building failed: unable to find valid certification path to requested target"));

        assertThat(analysis.getDescription()).contains("does not trust");
        assertThat(analysis.getAction()).contains("spring.ssl.bundle.pem.nifi.truststore.certificate",
                "engaidro.ssl.bundle=nifi");
    }

    @Test
    void certificateDoesNotCoverHostName() {
        FailureAnalysis analysis = analyzeConnection(
                new SSLHandshakeException("No subject alternative names matching IP address 127.0.0.1 found"));

        assertThat(analysis.getDescription()).contains("does not cover the host name");
    }

    @Test
    void timeout() {
        FailureAnalysis analysis = analyzeConnection(new HttpConnectTimeoutException("HTTP connect timed out"));

        assertThat(analysis.getAction()).contains("engaidro.connect-timeout", "engaidro.read-timeout");
    }

    @Test
    void unknownHost() {
        ConnectException connect = new ConnectException();
        connect.initCause(new UnresolvedAddressException());

        FailureAnalysis analysis = analyzeConnection(connect);

        assertThat(analysis.getDescription()).contains("could not be resolved");
    }

    @Test
    void wrongSingleUserCredentials() {
        FailureAnalysis analysis = analyze(new NifiAuthenticationFailureAnalyzer(),
                new NifiAuthenticationException(400, "POST", BASE_URL + "/access/token", "Invalid username or password"));

        assertThat(analysis.getDescription()).contains("rejected the username or password");
        assertThat(analysis.getAction()).contains("SINGLE_USER_CREDENTIALS_PASSWORD");
    }

    @Test
    void missingOrInvalidCredentials() {
        FailureAnalysis analysis = analyze(new NifiAuthenticationFailureAnalyzer(),
                new NifiAuthenticationException(401, "GET", BASE_URL + "/flow/about", "Unauthorized"));

        assertThat(analysis.getDescription()).contains("requires authentication", "HTTP 401");
        assertThat(analysis.getAction()).contains("engaidro.auth.type");
    }

    @Test
    void missingPermissions() {
        FailureAnalysis analysis = analyze(new NifiAuthenticationFailureAnalyzer(),
                new NifiAuthenticationException(403, "GET", BASE_URL + "/flow/about", "Forbidden"));

        assertThat(analysis.getDescription()).contains("denied access (HTTP 403)");
    }

    @Test
    void rejectedPort() {
        FailureAnalysis analysis = analyze(new NifiHostRejectedFailureAnalyzer(), new NifiApiException(421, "GET",
                "https://localhost:9999/nifi-api/flow/about", "<html><title>Error 421 Invalid Port Requested</title>"));

        assertThat(analysis.getDescription())
            .startsWith("Apache NiFi refused requests addressed to 'localhost:9999' (Error 421 Invalid Port Requested)");
        assertThat(analysis.getAction()).contains("'localhost:9999'", "NIFI_WEB_PROXY_HOST");
    }

    @Test
    void rejectedHostName() {
        FailureAnalysis analysis = analyze(new NifiHostRejectedFailureAnalyzer(), new NifiApiException(400, "GET",
                "https://nifi:8443/nifi-api/flow/about", "<html><title>Error 400 Invalid SNI</title>"));

        assertThat(analysis.getDescription()).contains("'nifi:8443'");
    }

    @Test
    void otherApiErrorsAreLeftToOtherAnalyzers() {
        FailureAnalysis analysis = new NifiHostRejectedFailureAnalyzer().analyze(
                new NifiApiException(400, "PUT", BASE_URL + "/flow/process-groups/x", "Invalid request"));

        assertThat(analysis).isNull();
    }

    private static FailureAnalysis analyzeConnection(Throwable ioCause) {
        return analyze(new NifiConnectionFailureAnalyzer(),
                new NifiConnectionException(BASE_URL, new ResourceAccessException("I/O error", wrapIo(ioCause))));
    }

    private static java.io.IOException wrapIo(Throwable cause) {
        return (cause instanceof java.io.IOException io) ? io : new java.io.IOException(cause);
    }

    private static FailureAnalysis analyze(FailureAnalyzer analyzer, Exception nifiException) {
        FailureAnalysis analysis = analyzer.analyze(new BeanCreationException("nifiStartupVerifier", "failed",
                nifiException));
        assertThat(analysis).isNotNull();
        assertThat(analysis.getCause()).isSameAs(nifiException);
        return analysis;
    }
}
