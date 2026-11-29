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

import io.github.lazarodevelop.engaidro.client.exception.NifiAuthenticationException;

import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

/**
 * Explains why Apache NiFi rejected the application's identity: wrong single-user credentials, missing or
 * invalid credentials (401), or missing permissions (403).
 */
class NifiAuthenticationFailureAnalyzer extends AbstractFailureAnalyzer<NifiAuthenticationException> {

    private static final String TOKEN_PATH = "/access/token";

    @Override
    protected FailureAnalysis analyze(Throwable rootFailure, NifiAuthenticationException cause) {
        if (cause.getUri().endsWith(TOKEN_PATH)) {
            return new FailureAnalysis(
                    "Apache NiFi rejected the username or password set in 'engaidro.auth.username' and "
                            + "'engaidro.auth.password'.",
                    "Use the credentials of the NiFi single user. With the apache/nifi Docker image they are set by "
                            + "SINGLE_USER_CREDENTIALS_USERNAME and SINGLE_USER_CREDENTIALS_PASSWORD (the password "
                            + "must have at least 12 characters).",
                    cause);
        }
        if (cause.getStatusCode() == 403) {
            return new FailureAnalysis("Apache NiFi authenticated the request to '" + cause.getUri()
                    + "' but denied access (HTTP 403).",
                    "Grant the identity EngAidro uses the NiFi access policies it needs, such as 'view the user "
                            + "interface' and 'operate the component'.",
                    cause);
        }
        return new FailureAnalysis("Apache NiFi requires authentication and rejected the request to '"
                + cause.getUri() + "' (HTTP " + cause.getStatusCode() + "): " + cause.getReason(),
                "Set 'engaidro.auth.type' and its credentials: 'single-user' with 'engaidro.auth.username' and "
                        + "'engaidro.auth.password', 'bearer' with a valid, unexpired 'engaidro.auth.token', or "
                        + "'mtls' with a client certificate in the SSL bundle named by 'engaidro.ssl.bundle'.",
                cause);
    }
}
