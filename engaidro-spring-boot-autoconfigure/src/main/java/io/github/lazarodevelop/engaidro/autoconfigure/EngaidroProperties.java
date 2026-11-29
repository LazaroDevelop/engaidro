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

package io.github.lazarodevelop.engaidro.autoconfigure;

import java.time.Duration;
import java.util.Locale;

import org.jspecify.annotations.Nullable;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;
import org.springframework.validation.Errors;
import org.springframework.validation.Validator;

/**
 * Configuration properties for EngAidro, bound from {@code engaidro.*}.
 * <p>
 * The class validates itself (it implements {@link Validator}), so applications get clear startup errors without
 * having to add a Bean Validation implementation.
 */
@ConfigurationProperties(prefix = "engaidro")
public class EngaidroProperties implements Validator {

    /**
     * Whether to enable the EngAidro auto-configuration.
     */
    private boolean enabled = true;

    /**
     * Base URL of the NiFi REST API, for example 'https://localhost:8443/nifi-api'. If the URL has no path,
     * '/nifi-api' is appended.
     */
    private @Nullable String baseUrl;

    /**
     * Maximum time to establish a connection to NiFi.
     */
    private Duration connectTimeout = Duration.ofSeconds(5);

    /**
     * Maximum time to wait for a response from NiFi.
     */
    private Duration readTimeout = Duration.ofSeconds(30);

    /**
     * Identifier that NiFi records as the author of changes made by this application. Defaults to
     * 'engaidro-' followed by 'spring.application.name', or a random identifier.
     */
    private @Nullable String clientId;

    private final Auth auth = new Auth();

    private final Ssl ssl = new Ssl();

    private final Startup startup = new Startup();

    public boolean isEnabled() {
        return this.enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public @Nullable String getBaseUrl() {
        return this.baseUrl;
    }

    public void setBaseUrl(@Nullable String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public Duration getConnectTimeout() {
        return this.connectTimeout;
    }

    public void setConnectTimeout(Duration connectTimeout) {
        this.connectTimeout = connectTimeout;
    }

    public Duration getReadTimeout() {
        return this.readTimeout;
    }

    public void setReadTimeout(Duration readTimeout) {
        this.readTimeout = readTimeout;
    }

    public @Nullable String getClientId() {
        return this.clientId;
    }

    public void setClientId(@Nullable String clientId) {
        this.clientId = clientId;
    }

    public Auth getAuth() {
        return this.auth;
    }

    public Ssl getSsl() {
        return this.ssl;
    }

    public Startup getStartup() {
        return this.startup;
    }

    @Override
    public boolean supports(Class<?> type) {
        return EngaidroProperties.class.isAssignableFrom(type);
    }

    @Override
    public void validate(Object target, Errors errors) {
        EngaidroProperties properties = (EngaidroProperties) target;
        if (!properties.isEnabled()) {
            return;
        }
        validateBaseUrl(properties.getBaseUrl(), errors);
        validatePositive(properties.getConnectTimeout(), "connectTimeout", errors);
        validatePositive(properties.getReadTimeout(), "readTimeout", errors);
        properties.getAuth().validate(properties.getSsl(), errors);
    }

    private static void validateBaseUrl(@Nullable String baseUrl, Errors errors) {
        if (!StringUtils.hasText(baseUrl)) {
            // Not an error here: a custom NifiConnectionDetails bean may provide the URL instead.
            // PropertiesNifiConnectionDetails reports it when the properties are actually used.
            return;
        }
        String lower = baseUrl.strip().toLowerCase(Locale.ROOT);
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            errors.rejectValue("baseUrl", "invalid", "must start with http:// or https://");
        }
    }

    private static void validatePositive(@Nullable Duration duration, String field, Errors errors) {
        if (duration == null || duration.isNegative() || duration.isZero()) {
            errors.rejectValue(field, "invalid", "must be a positive duration, for example 5s");
        }
    }

    /**
     * How EngAidro authenticates to NiFi.
     */
    public static class Auth {

        /**
         * Authentication type.
         */
        private AuthType type = AuthType.NONE;

        /**
         * Username for single-user authentication.
         */
        private @Nullable String username;

        /**
         * Password for single-user authentication.
         */
        private @Nullable String password;

        /**
         * Bearer token for bearer authentication, for example issued by an OpenID Connect provider.
         */
        private @Nullable String token;

        public AuthType getType() {
            return this.type;
        }

        public void setType(AuthType type) {
            this.type = type;
        }

        public @Nullable String getUsername() {
            return this.username;
        }

        public void setUsername(@Nullable String username) {
            this.username = username;
        }

        public @Nullable String getPassword() {
            return this.password;
        }

        public void setPassword(@Nullable String password) {
            this.password = password;
        }

        public @Nullable String getToken() {
            return this.token;
        }

        public void setToken(@Nullable String token) {
            this.token = token;
        }

        void validate(Ssl ssl, Errors errors) {
            switch (this.type) {
                case NONE -> {
                    if (StringUtils.hasText(this.username) || StringUtils.hasText(this.token)) {
                        errors.rejectValue("auth.type", "mismatch",
                                "is 'none' but credentials are configured; set it to 'single-user' or 'bearer'");
                    }
                }
                case SINGLE_USER -> {
                    if (!StringUtils.hasText(this.username)) {
                        errors.rejectValue("auth.username", "required", "is required when auth.type is 'single-user'");
                    }
                    if (!StringUtils.hasLength(this.password)) {
                        errors.rejectValue("auth.password", "required", "is required when auth.type is 'single-user'");
                    }
                }
                case BEARER -> {
                    if (!StringUtils.hasText(this.token)) {
                        errors.rejectValue("auth.token", "required", "is required when auth.type is 'bearer'");
                    }
                }
                case MTLS -> {
                    if (!StringUtils.hasText(ssl.getBundle())) {
                        errors.rejectValue("ssl.bundle", "required",
                                "is required when auth.type is 'mtls'; it must hold the client certificate and key");
                    }
                }
            }
        }
    }

    /**
     * Supported authentication types.
     */
    public enum AuthType {

        /**
         * No authentication, for NiFi running over plain HTTP without security.
         */
        NONE,

        /**
         * NiFi single-user login with username and password.
         */
        SINGLE_USER,

        /**
         * A bearer token sent with every request.
         */
        BEARER,

        /**
         * Mutual TLS with a client certificate from the configured SSL bundle.
         */
        MTLS

    }

    /**
     * TLS settings.
     */
    public static class Ssl {

        /**
         * Name of the SSL bundle (configured under 'spring.ssl.bundle') holding the trust material for NiFi's
         * certificate and, for mutual TLS, the client key.
         */
        private @Nullable String bundle;

        public @Nullable String getBundle() {
            return this.bundle;
        }

        public void setBundle(@Nullable String bundle) {
            this.bundle = bundle;
        }
    }

    /**
     * Behavior while the application starts.
     */
    public static class Startup {

        /**
         * Whether to call NiFi during startup and fail the application if it cannot be reached or rejects the
         * credentials.
         */
        private boolean verifyConnection;

        public boolean isVerifyConnection() {
            return this.verifyConnection;
        }

        public void setVerifyConnection(boolean verifyConnection) {
            this.verifyConnection = verifyConnection;
        }
    }
}
