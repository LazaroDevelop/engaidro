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

/**
 * Thrown when NiFi cannot be reached at all: connection refused, timeout, unknown host, or a failed
 * TLS handshake (for example, an untrusted certificate).
 * <p>
 * The original I/O exception is available through {@link #getCause()}.
 */
public class NifiConnectionException extends NifiClientException {

    private final String baseUrl;

    public NifiConnectionException(String baseUrl, Throwable cause) {
        super("Could not connect to Apache NiFi at " + baseUrl + ": " + rootCauseMessage(cause), cause);
        this.baseUrl = baseUrl;
    }

    /**
     * Returns the base URL of the NiFi REST API the client tried to reach.
     */
    public String getBaseUrl() {
        return this.baseUrl;
    }

    private static String rootCauseMessage(Throwable throwable) {
        Throwable root = throwable;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String message = root.getMessage();
        return (message != null && !message.isBlank()) ? message : root.getClass().getSimpleName();
    }
}
