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

import java.net.URI;

import io.github.lazarodevelop.engaidro.client.exception.NifiApiException;
import org.jspecify.annotations.Nullable;

import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

/**
 * Explains NiFi's host checks. NiFi's web server only accepts requests addressed to host names and ports it
 * knows; anything else is rejected before it reaches the REST API, with "421 Invalid Port Requested" or
 * "400 Invalid SNI".
 */
class NifiHostRejectedFailureAnalyzer extends AbstractFailureAnalyzer<NifiApiException> {

    private static final int MISDIRECTED_REQUEST = 421;

    @Override
    protected @Nullable FailureAnalysis analyze(Throwable rootFailure, NifiApiException cause) {
        boolean rejectedPort = cause.getStatusCode() == MISDIRECTED_REQUEST;
        boolean rejectedHost = cause.getStatusCode() == 400 && cause.getReason().contains("Invalid SNI");
        if (!rejectedPort && !rejectedHost) {
            return null;
        }
        String authority = authority(cause.getUri());
        return new FailureAnalysis("Apache NiFi refused requests addressed to '" + authority + "' ("
                + cause.getReason() + "). NiFi only accepts the host names and ports listed in its "
                + "'nifi.web.proxy.host' property, and host names covered by its TLS certificate.",
                "Add '" + authority + "' to 'nifi.web.proxy.host' in nifi.properties (NIFI_WEB_PROXY_HOST for the "
                        + "apache/nifi Docker image) and restart NiFi, or change 'engaidro.base-url' to an address "
                        + "NiFi already accepts.",
                cause);
    }

    private static String authority(String uri) {
        try {
            String authority = URI.create(uri).getRawAuthority();
            return (authority != null) ? authority : uri;
        }
        catch (IllegalArgumentException ex) {
            return uri;
        }
    }
}
