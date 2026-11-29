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
package io.github.lazarodevelop.engaidro.client.exception;

import java.io.IOException;
import java.net.ConnectException;
import java.net.UnknownHostException;
import java.net.http.HttpConnectTimeoutException;
import java.nio.channels.ClosedChannelException;

import javax.net.ssl.SSLHandshakeException;

import org.junit.jupiter.api.Test;

import org.springframework.web.client.ResourceAccessException;

import static org.assertj.core.api.Assertions.assertThat;

class NifiConnectionExceptionTests {

    private static final String BASE_URL = "https://nifi:8443/nifi-api";

    private static final String PREFIX = "Could not connect to Apache NiFi at " + BASE_URL + ": ";

    @Test
    void refusedConnectionWithoutMessageIsDescribed() {
        // What the JDK HTTP client throws on Windows when nothing listens on the port
        ConnectException refused = new ConnectException();
        refused.initCause(new ClosedChannelException());

        assertThat(messageFor(refused)).isEqualTo(PREFIX
                + "the connection was refused (is NiFi running and listening on that host and port?)");
    }

    @Test
    void refusedConnectionWithMessageIsDescribed() {
        assertThat(messageFor(new ConnectException("Connection refused"))).isEqualTo(PREFIX
                + "the connection was refused (is NiFi running and listening on that host and port?)");
    }

    @Test
    void otherConnectFailureKeepsItsMessage() {
        assertThat(messageFor(new ConnectException("No route to host")))
            .isEqualTo(PREFIX + "the connection failed (No route to host)");
    }

    @Test
    void timeoutIsDescribed() {
        assertThat(messageFor(new HttpConnectTimeoutException("HTTP connect timed out")))
            .isEqualTo(PREFIX + "it did not respond in time");
    }

    @Test
    void unknownHostIsDescribed() {
        assertThat(messageFor(new UnknownHostException("nifi")))
            .isEqualTo(PREFIX + "the host name could not be resolved");
    }

    @Test
    void tlsFailureKeepsTheDeepestMessage() {
        SSLHandshakeException handshake = new SSLHandshakeException("PKIX path building failed");
        handshake.initCause(new IOException("unable to find valid certification path to requested target"));

        assertThat(messageFor(handshake)).isEqualTo(PREFIX
                + "the TLS handshake failed (unable to find valid certification path to requested target)");
    }

    @Test
    void unknownFailureFallsBackToTheDeepestMessage() {
        assertThat(messageFor(new IOException("stream closed"))).isEqualTo(PREFIX + "stream closed");
    }

    @Test
    void failureWithoutAnyMessageFallsBackToTheClassName() {
        NifiConnectionException exception = new NifiConnectionException(BASE_URL, new IOException());

        assertThat(exception).hasMessage(PREFIX + "IOException");
    }

    private static String messageFor(IOException ioCause) {
        // RestClient wraps I/O failures in a ResourceAccessException, as NifiHttp receives them
        return new NifiConnectionException(BASE_URL, new ResourceAccessException("I/O error", ioCause)).getMessage();
    }
}
