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

import java.io.IOException;

import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

/**
 * Adds the bearer token to every request and retries once with a fresh token when NiFi answers 401.
 * <p>
 * Must be the last interceptor in the chain, so that the retry re-sends the request directly.
 */
final class AuthenticationInterceptor implements ClientHttpRequestInterceptor {

    private final TokenSource tokens;

    AuthenticationInterceptor(TokenSource tokens) {
        this.tokens = tokens;
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        if (request.getURI().getPath().endsWith(AccessTokenSource.TOKEN_PATH)) {
            // The token request itself carries credentials in its body, not a bearer token
            return execution.execute(request, body);
        }
        String token = this.tokens.token();
        request.getHeaders().setBearerAuth(token);
        ClientHttpResponse response = execution.execute(request, body);
        if (response.getStatusCode().isSameCodeAs(HttpStatus.UNAUTHORIZED) && this.tokens.invalidate(token)) {
            response.close();
            request.getHeaders().setBearerAuth(this.tokens.token());
            return execution.execute(request, body);
        }
        return response;
    }
}
