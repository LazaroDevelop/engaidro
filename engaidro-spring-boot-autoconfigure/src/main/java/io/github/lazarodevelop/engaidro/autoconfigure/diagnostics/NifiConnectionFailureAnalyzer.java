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
import java.net.UnknownHostException;
import java.net.http.HttpTimeoutException;
import java.nio.channels.UnresolvedAddressException;
import java.util.Locale;

import javax.net.ssl.SSLException;

import io.github.lazarodevelop.engaidro.client.exception.NifiConnectionException;
import org.jspecify.annotations.Nullable;

import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

/**
 * Explains why Apache NiFi could not be reached: untrusted or mismatched TLS certificate, unknown host, refused
 * connection, or timeout.
 */
class NifiConnectionFailureAnalyzer extends AbstractFailureAnalyzer<NifiConnectionException> {

    @Override
    protected FailureAnalysis analyze(Throwable rootFailure, NifiConnectionException cause) {
        String baseUrl = cause.getBaseUrl();
        if (findCause(cause, SSLException.class) != null) {
            return analyzeTls(baseUrl, cause);
        }
        if (findCause(cause, UnknownHostException.class) != null
                || findCause(cause, UnresolvedAddressException.class) != null) {
            return new FailureAnalysis("The host name in '" + baseUrl + "' could not be resolved.",
                    "Check the host name in 'engaidro.base-url'.", cause);
        }
        if (findCause(cause, HttpTimeoutException.class) != null) {
            return new FailureAnalysis("Apache NiFi at '" + baseUrl + "' did not respond in time.",
                    "Check that the application can reach NiFi over the network. If NiFi is slow to respond, "
                            + "increase 'engaidro.connect-timeout' or 'engaidro.read-timeout'.",
                    cause);
        }
        if (findCause(cause, ConnectException.class) != null) {
            return new FailureAnalysis(
                    "Apache NiFi is not reachable at '" + baseUrl + "': the connection was refused.",
                    "Check that NiFi is running and listening on that host and port, and that 'engaidro.base-url' "
                            + "is correct. If NiFi may be unavailable while the application starts, set "
                            + "'engaidro.startup.verify-connection=false'.",
                    cause);
        }
        return new FailureAnalysis(cause.getMessage(),
                "Check 'engaidro.base-url' and the network path between this application and NiFi.", cause);
    }

    private FailureAnalysis analyzeTls(String baseUrl, NifiConnectionException cause) {
        String messages = allMessages(cause).toLowerCase(Locale.ROOT);
        if (messages.contains("pkix") || messages.contains("unable to find valid certification path")) {
            return new FailureAnalysis("Apache NiFi at '" + baseUrl + "' presented a TLS certificate that this "
                    + "application does not trust. NiFi generates a self-signed certificate unless it is given one.",
                    """
                            Trust NiFi's certificate with an SSL bundle and reference the bundle from EngAidro, \
                            for example:

                                spring.ssl.bundle.pem.nifi.truststore.certificate=classpath:nifi.pem
                                engaidro.ssl.bundle=nifi

                            The certificate can be exported with: openssl s_client -connect <host>:<port>""",
                    cause);
        }
        if (messages.contains("subject alternative") || messages.contains("no name matching")) {
            return new FailureAnalysis("The TLS certificate of Apache NiFi does not cover the host name used in '"
                    + baseUrl + "'.",
                    "Use a host name listed in the certificate's subject alternative names (the certificate NiFi "
                            + "generates covers 'localhost' and the machine's host name), or give NiFi a "
                            + "certificate for this host name.",
                    cause);
        }
        return new FailureAnalysis("The TLS handshake with Apache NiFi at '" + baseUrl + "' failed: "
                + rootMessage(cause),
                "Check the TLS settings of NiFi and the SSL bundle named by 'engaidro.ssl.bundle'.", cause);
    }

    private static String allMessages(Throwable throwable) {
        StringBuilder messages = new StringBuilder();
        for (Throwable current = throwable; current != null; current = current.getCause()) {
            messages.append(current.getMessage()).append('\n');
            if (current.getCause() == current) {
                break;
            }
        }
        return messages.toString();
    }

    private static @Nullable String rootMessage(Throwable throwable) {
        Throwable root = throwable;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root.getMessage();
    }
}
