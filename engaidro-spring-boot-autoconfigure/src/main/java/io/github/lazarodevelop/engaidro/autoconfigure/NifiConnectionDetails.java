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

import io.github.lazarodevelop.engaidro.client.auth.NifiAuthentication;
import org.jspecify.annotations.Nullable;

import org.springframework.boot.autoconfigure.service.connection.ConnectionDetails;
import org.springframework.boot.ssl.SslBundle;

/**
 * Where and how to connect to Apache NiFi.
 * <p>
 * By default these details come from the {@code engaidro.*} properties. Declare a bean of this type to take them
 * from somewhere else, for example a Testcontainers container or a service registry; the properties are then
 * ignored.
 */
public interface NifiConnectionDetails extends ConnectionDetails {

    /**
     * Returns the base URL of the NiFi REST API.
     */
    String getBaseUrl();

    /**
     * Returns how to authenticate. Default: no authentication.
     */
    default NifiAuthentication getAuthentication() {
        return NifiAuthentication.none();
    }

    /**
     * Returns the TLS material to use, or {@code null} for the JVM defaults.
     */
    default @Nullable SslBundle getSslBundle() {
        return null;
    }
}
