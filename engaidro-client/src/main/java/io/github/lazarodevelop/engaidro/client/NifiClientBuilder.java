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

package io.github.lazarodevelop.engaidro.client;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

import javax.net.ssl.SSLContext;

import io.github.lazarodevelop.engaidro.client.auth.ClientCertificateAuthentication;
import io.github.lazarodevelop.engaidro.client.auth.NifiAuthentication;
import io.github.lazarodevelop.engaidro.client.internal.NifiClientFactory;
import org.jspecify.annotations.Nullable;

import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Builds a {@link NifiClient}. Obtain one with {@link NifiClient#builder(String)}.
 * <p>
 * Defaults: no authentication, 5 second connect timeout, 30 second read timeout, the JVM's default TLS
 * trust store, and the JDK {@link HttpClient} as transport.
 */
public final class NifiClientBuilder {

    private static final String DEFAULT_API_PATH = "/nifi-api";

    private final String baseUrl;

    private NifiAuthentication authentication = NifiAuthentication.none();

    private Duration connectTimeout = Duration.ofSeconds(5);

    private Duration readTimeout = Duration.ofSeconds(30);

    private @Nullable SSLContext sslContext;

    private @Nullable ClientHttpRequestFactory requestFactory;

    private RestClient.Builder restClientBuilder = RestClient.builder();

    private final List<Consumer<RestClient.Builder>> customizers = new ArrayList<>();

    private String clientId = "engaidro-" + UUID.randomUUID();

    NifiClientBuilder(String baseUrl) {
        this.baseUrl = normalizeBaseUrl(baseUrl);
    }

    /**
     * Sets how the client authenticates. Default: {@link NifiAuthentication#none()}.
     */
    public NifiClientBuilder authentication(NifiAuthentication authentication) {
        this.authentication = Objects.requireNonNull(authentication, "authentication must not be null");
        return this;
    }

    /**
     * Sets the maximum time to establish a connection. Ignored if a custom request factory is set.
     */
    public NifiClientBuilder connectTimeout(Duration connectTimeout) {
        this.connectTimeout = requirePositive(connectTimeout, "connectTimeout");
        return this;
    }

    /**
     * Sets the maximum time to wait for a response. Ignored if a custom request factory is set.
     */
    public NifiClientBuilder readTimeout(Duration readTimeout) {
        this.readTimeout = requirePositive(readTimeout, "readTimeout");
        return this;
    }

    /**
     * Sets the TLS context: the trust store for NiFi's certificate and, for mutual TLS, the client key.
     * Ignored if a custom request factory is set.
     */
    public NifiClientBuilder sslContext(SSLContext sslContext) {
        this.sslContext = Objects.requireNonNull(sslContext, "sslContext must not be null");
        return this;
    }

    /**
     * Uses the given HTTP transport instead of the default JDK client. Timeouts and TLS must then be configured on
     * the factory itself.
     */
    public NifiClientBuilder requestFactory(ClientHttpRequestFactory requestFactory) {
        this.requestFactory = Objects.requireNonNull(requestFactory, "requestFactory must not be null");
        return this;
    }

    /**
     * Starts from the given {@link RestClient.Builder}, for example one pre-configured with observability. The
     * builder is cloned, never modified.
     */
    public NifiClientBuilder restClientBuilder(RestClient.Builder restClientBuilder) {
        this.restClientBuilder = Objects.requireNonNull(restClientBuilder, "restClientBuilder must not be null");
        return this;
    }

    /**
     * Adds a callback that can further configure the underlying {@link RestClient.Builder}, for example to add
     * headers or interceptors.
     */
    public NifiClientBuilder customize(Consumer<RestClient.Builder> customizer) {
        this.customizers.add(Objects.requireNonNull(customizer, "customizer must not be null"));
        return this;
    }

    /**
     * Sets the identifier NiFi records as the author of changes made by this client. Default: a random
     * {@code engaidro-<uuid>}.
     */
    public NifiClientBuilder clientId(String clientId) {
        if (clientId == null || clientId.isBlank()) {
            throw new IllegalArgumentException("clientId must not be blank");
        }
        this.clientId = clientId;
        return this;
    }

    /**
     * Creates the client.
     *
     * @throws IllegalStateException if client certificate authentication is used without an SSL context or a
     * custom request factory
     */
    public NifiClient build() {
        if (this.authentication instanceof ClientCertificateAuthentication && this.sslContext == null
                && this.requestFactory == null) {
            throw new IllegalStateException(
                    "Client certificate authentication requires an SSLContext holding the client key material");
        }
        ClientHttpRequestFactory factory = (this.requestFactory != null) ? this.requestFactory
                : defaultRequestFactory();
        return NifiClientFactory.create(this.baseUrl, this.authentication, factory, this.restClientBuilder,
                List.copyOf(this.customizers), this.clientId);
    }

    private ClientHttpRequestFactory defaultRequestFactory() {
        HttpClient.Builder httpClient = HttpClient.newBuilder().connectTimeout(this.connectTimeout);
        if (this.sslContext != null) {
            httpClient.sslContext(this.sslContext);
        }
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient.build());
        factory.setReadTimeout(this.readTimeout);
        return factory;
    }

    static String normalizeBaseUrl(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalArgumentException("baseUrl must not be blank");
        }
        String trimmed = baseUrl.strip();
        URI uri;
        try {
            uri = URI.create(trimmed);
        }
        catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("baseUrl is not a valid URL: " + baseUrl, ex);
        }
        String scheme = (uri.getScheme() != null) ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw new IllegalArgumentException("baseUrl must start with http:// or https://: " + baseUrl);
        }
        if (uri.getHost() == null) {
            throw new IllegalArgumentException("baseUrl has no host: " + baseUrl);
        }
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        String path = uri.getPath();
        return (path == null || path.isEmpty() || path.equals("/")) ? trimmed + DEFAULT_API_PATH : trimmed;
    }

    private static Duration requirePositive(Duration duration, String name) {
        Objects.requireNonNull(duration, name + " must not be null");
        if (duration.isNegative() || duration.isZero()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
        return duration;
    }
}
