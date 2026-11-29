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

import java.util.List;
import java.util.function.Consumer;

import io.github.lazarodevelop.engaidro.client.NifiClient;
import io.github.lazarodevelop.engaidro.client.auth.BearerTokenAuthentication;
import io.github.lazarodevelop.engaidro.client.auth.ClientCertificateAuthentication;
import io.github.lazarodevelop.engaidro.client.auth.NifiAuthentication;
import io.github.lazarodevelop.engaidro.client.auth.NoAuthentication;
import io.github.lazarodevelop.engaidro.client.auth.SingleUserAuthentication;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.web.client.RestClient;

/**
 * Assembles a {@link NifiClient}. Used by {@link io.github.lazarodevelop.engaidro.client.NifiClientBuilder};
 * not intended to be called directly.
 */
public final class NifiClientFactory {

    private NifiClientFactory() {
    }

    /**
     * Creates a client.
     *
     * @param baseUrl normalized base URL of the NiFi REST API
     * @param authentication the authentication strategy
     * @param requestFactory the HTTP transport (timeouts and TLS are configured on it)
     * @param restClientBuilder a builder to start from; it is cloned, never modified
     * @param customizers callbacks applied to the builder before the authentication interceptor is added
     * @param clientId identifier NiFi records as the author of changes
     */
    public static NifiClient create(String baseUrl, NifiAuthentication authentication,
            ClientHttpRequestFactory requestFactory, RestClient.Builder restClientBuilder,
            List<Consumer<RestClient.Builder>> customizers, String clientId) {
        TokenSource tokens = tokenSource(authentication);
        JacksonJsonHttpMessageConverter json = new JacksonJsonHttpMessageConverter(jsonMapper());
        RestClient.Builder builder = restClientBuilder.clone()
            .baseUrl(baseUrl)
            .requestFactory(requestFactory)
            .configureMessageConverters((converters) -> converters.registerDefaults().withJsonConverter(json))
            .defaultStatusHandler(HttpStatusCode::isError, NifiHttp::throwApiException);
        customizers.forEach((customizer) -> customizer.accept(builder));
        if (tokens != null) {
            // Added last on purpose: the retry after a 401 must re-send the request without other interceptors
            builder.requestInterceptors((interceptors) -> interceptors.add(new AuthenticationInterceptor(tokens)));
        }
        NifiHttp http = new NifiHttp(builder.build(), baseUrl);
        if (tokens instanceof AccessTokenSource accessTokens) {
            accessTokens.bind(http);
        }
        return new DefaultNifiClient(http, baseUrl, clientId);
    }

    private static @Nullable TokenSource tokenSource(NifiAuthentication authentication) {
        return switch (authentication) {
            case NoAuthentication none -> null;
            case ClientCertificateAuthentication certificate -> null;
            case BearerTokenAuthentication bearer -> new StaticTokenSource(bearer.tokenSupplier());
            case SingleUserAuthentication singleUser -> new AccessTokenSource(singleUser);
        };
    }

    /**
     * The client owns its JSON settings: the NiFi wire format must not depend on how the application
     * configured Jackson for its own purposes.
     */
    private static JsonMapper jsonMapper() {
        return JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .build();
    }
}
