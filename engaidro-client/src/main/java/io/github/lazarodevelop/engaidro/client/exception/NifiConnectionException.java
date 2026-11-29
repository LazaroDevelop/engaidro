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

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.net.http.HttpTimeoutException;
import java.nio.channels.UnresolvedAddressException;
import java.util.Locale;

import javax.net.ssl.SSLException;

import org.jspecify.annotations.Nullable;

/**
 * Thrown when NiFi cannot be reached at all: connection refused, timeout, unknown host, or a failed
 * TLS handshake (for example, an untrusted certificate).
 * <p>
 * The original I/O exception is available through {@link #getCause()}.
 */
public class NifiConnectionException extends NifiClientException {

    private final String baseUrl;

    public NifiConnectionException(String baseUrl, Throwable cause) {
        super("Could not connect to Apache NiFi at " + baseUrl + ": " + describe(cause), cause);
        this.baseUrl = baseUrl;
    }

    /**
     * Returns the base URL of the NiFi REST API the client tried to reach.
     */
    public String getBaseUrl() {
        return this.baseUrl;
    }

    /**
     * Describes the failure in plain words. The low-level exceptions are not always helpful on their own: the JDK
     * HTTP client reports a refused connection on Windows as a {@code ConnectException} without a message, caused by
     * a {@code ClosedChannelException}.
     */
    private static String describe(Throwable cause) {
        if (find(cause, SSLException.class) != null) {
            return "the TLS handshake failed (" + deepestMessage(cause) + ")";
        }
        if (find(cause, UnknownHostException.class) != null || find(cause, UnresolvedAddressException.class) != null) {
            return "the host name could not be resolved";
        }
        if (find(cause, HttpTimeoutException.class) != null || find(cause, SocketTimeoutException.class) != null) {
            return "it did not respond in time";
        }
        ConnectException connectFailure = find(cause, ConnectException.class);
        if (connectFailure != null) {
            String message = connectFailure.getMessage();
            return (message == null || message.isBlank() || message.toLowerCase(Locale.ROOT).contains("refused"))
                    ? "the connection was refused (is NiFi running and listening on that host and port?)"
                    : "the connection failed (" + message + ")";
        }
        return deepestMessage(cause);
    }

    private static <T extends Throwable> @Nullable T find(Throwable throwable, Class<T> type) {
        for (Throwable current = throwable; current != null; current = current.getCause()) {
            if (type.isInstance(current)) {
                return type.cast(current);
            }
            if (current.getCause() == current) {
                break;
            }
        }
        return null;
    }

    /**
     * Returns the message closest to the root cause, skipping exceptions that have none.
     */
    private static String deepestMessage(Throwable throwable) {
        @Nullable String message = null;
        Throwable last = throwable;
        for (Throwable current = throwable; current != null; current = current.getCause()) {
            if (current.getMessage() != null && !current.getMessage().isBlank()) {
                message = current.getMessage();
            }
            last = current;
            if (current.getCause() == current) {
                break;
            }
        }
        return (message != null) ? message : last.getClass().getSimpleName();
    }
}
