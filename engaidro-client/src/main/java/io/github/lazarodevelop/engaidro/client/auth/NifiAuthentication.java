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

package io.github.lazarodevelop.engaidro.client.auth;

import java.util.function.Supplier;

/**
 * How the client proves its identity to NiFi.
 * <p>
 * This is a closed set of strategies: create one with the static factory methods and pass it to
 * {@link io.github.lazarodevelop.engaidro.client.NifiClientBuilder#authentication(NifiAuthentication)}.
 *
 * <pre>{@code
 * NifiAuthentication.singleUser("admin", password);
 * NifiAuthentication.bearer(() -> tokenService.currentToken());
 * NifiAuthentication.clientCertificate();   // together with an SSLContext holding the client key
 * }</pre>
 */
public sealed interface NifiAuthentication
        permits NoAuthentication, BearerTokenAuthentication, SingleUserAuthentication, ClientCertificateAuthentication {

    /**
     * No authentication. Only for NiFi instances running over plain HTTP without security.
     */
    static NifiAuthentication none() {
        return NoAuthentication.INSTANCE;
    }

    /**
     * A fixed bearer token, for example issued by an OpenID Connect provider.
     */
    static NifiAuthentication bearer(String token) {
        return BearerTokenAuthentication.of(token);
    }

    /**
     * A bearer token obtained on every request, for tokens that rotate.
     */
    static NifiAuthentication bearer(Supplier<String> tokenSupplier) {
        return new BearerTokenAuthentication(tokenSupplier);
    }

    /**
     * NiFi's single-user login. The client exchanges the credentials for an access token, caches it, and
     * fetches a new one when NiFi reports that it expired.
     */
    static NifiAuthentication singleUser(String username, String password) {
        return new SingleUserAuthentication(username, password);
    }

    /**
     * Mutual TLS. The client certificate is presented during the TLS handshake, so no header is sent.
     * Requires an {@link javax.net.ssl.SSLContext} with the client key material.
     */
    static NifiAuthentication clientCertificate() {
        return ClientCertificateAuthentication.INSTANCE;
    }
}
