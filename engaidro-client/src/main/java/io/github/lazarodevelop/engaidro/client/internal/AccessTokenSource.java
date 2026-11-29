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

package io.github.lazarodevelop.engaidro.client.internal;

import io.github.lazarodevelop.engaidro.client.auth.SingleUserAuthentication;
import io.github.lazarodevelop.engaidro.client.exception.NifiApiException;
import io.github.lazarodevelop.engaidro.client.exception.NifiAuthenticationException;
import io.github.lazarodevelop.engaidro.client.exception.NifiClientException;
import org.jspecify.annotations.Nullable;

import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

/**
 * Token source for NiFi single-user login.
 * <p>
 * Exchanges the credentials for a JWT at {@code POST /access/token}, caches it, and drops it when NiFi
 * rejects it, so the next request fetches a fresh one. Thread-safe: concurrent requests share one token
 * fetch.
 */
final class AccessTokenSource implements TokenSource {

    static final String TOKEN_PATH = "/access/token";

    private final SingleUserAuthentication credentials;

    private final Object lock = new Object();

    private volatile @Nullable NifiHttp http;

    private volatile @Nullable String token;

    AccessTokenSource(SingleUserAuthentication credentials) {
        this.credentials = credentials;
    }

    /**
     * Connects this source to the HTTP layer. Needed because both are built from the same
     * {@link org.springframework.web.client.RestClient}.
     */
    void bind(NifiHttp http) {
        this.http = http;
    }

    @Override
    public String token() {
        String current = this.token;
        if (current != null) {
            return current;
        }
        synchronized (this.lock) {
            if (this.token == null) {
                this.token = fetchToken();
            }
            return this.token;
        }
    }

    @Override
    public boolean invalidate(String rejectedToken) {
        synchronized (this.lock) {
            if (rejectedToken.equals(this.token)) {
                this.token = null;
            }
        }
        return true;
    }

    private String fetchToken() {
        NifiHttp http = this.http;
        if (http == null) {
            throw new IllegalStateException("AccessTokenSource is not bound to an HTTP client");
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("username", this.credentials.username());
        form.add("password", this.credentials.password());
        String issued;
        try {
            issued = http.postForm(form, TOKEN_PATH);
        }
        catch (NifiApiException ex) {
            // NiFi answers 400 (not 401) when the username or password is wrong
            if (ex.getStatusCode() == 400 || ex.getStatusCode() == 401 || ex.getStatusCode() == 403) {
                throw new NifiAuthenticationException(ex.getStatusCode(), ex.getMethod(), ex.getUri(),
                        "Invalid username or password for user '" + this.credentials.username() + "'");
            }
            throw ex;
        }
        if (issued.isBlank()) {
            throw new NifiClientException("Apache NiFi returned an empty access token");
        }
        return issued.strip();
    }
}
