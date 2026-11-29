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

import io.github.lazarodevelop.engaidro.autoconfigure.EngaidroProperties.Auth;
import io.github.lazarodevelop.engaidro.client.auth.NifiAuthentication;
import org.jspecify.annotations.Nullable;

import org.springframework.boot.context.properties.source.InvalidConfigurationPropertyValueException;
import org.springframework.boot.ssl.SslBundle;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.util.StringUtils;

/**
 * {@link NifiConnectionDetails} backed by {@link EngaidroProperties}.
 * <p>
 * The base URL is checked here rather than when binding the properties, because a custom
 * {@link NifiConnectionDetails} bean makes {@code engaidro.base-url} unnecessary.
 */
final class PropertiesNifiConnectionDetails implements NifiConnectionDetails {

    private final EngaidroProperties properties;

    private final @Nullable SslBundles sslBundles;

    PropertiesNifiConnectionDetails(EngaidroProperties properties, @Nullable SslBundles sslBundles) {
        this.properties = properties;
        this.sslBundles = sslBundles;
    }

    @Override
    public String getBaseUrl() {
        String baseUrl = this.properties.getBaseUrl();
        if (!StringUtils.hasText(baseUrl)) {
            throw new InvalidConfigurationPropertyValueException("engaidro.base-url", baseUrl,
                    "EngAidro needs the URL of the Apache NiFi REST API, for example "
                            + "https://localhost:8443/nifi-api. Set it, or set engaidro.enabled=false");
        }
        return baseUrl;
    }

    @Override
    public NifiAuthentication getAuthentication() {
        Auth auth = this.properties.getAuth();
        // EngaidroProperties#validate has already checked that the required values are present
        return switch (auth.getType()) {
            case NONE -> NifiAuthentication.none();
            case MTLS -> NifiAuthentication.clientCertificate();
            case SINGLE_USER -> NifiAuthentication.singleUser(required(auth.getUsername()), required(auth.getPassword()));
            case BEARER -> NifiAuthentication.bearer(required(auth.getToken()));
        };
    }

    @Override
    public @Nullable SslBundle getSslBundle() {
        String bundleName = this.properties.getSsl().getBundle();
        if (!StringUtils.hasText(bundleName)) {
            return null;
        }
        if (this.sslBundles == null) {
            throw new InvalidConfigurationPropertyValueException("engaidro.ssl.bundle", bundleName,
                    "SSL bundles are not available in this application");
        }
        return this.sslBundles.getBundle(bundleName);
    }

    private static String required(@Nullable String value) {
        if (value == null) {
            throw new IllegalStateException("EngaidroProperties validation should have rejected a missing value");
        }
        return value;
    }
}
