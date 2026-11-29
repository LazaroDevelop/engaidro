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

import io.github.lazarodevelop.engaidro.client.api.ControllerServiceApi;
import io.github.lazarodevelop.engaidro.client.api.ProcessGroupApi;
import io.github.lazarodevelop.engaidro.client.api.SystemApi;

/**
 * Entry point for orchestrating an Apache NiFi instance through its REST API.
 * <p>
 * Instances are thread-safe and meant to be shared. Create one with {@link #builder(String)}:
 *
 * <pre>{@code
 * NifiClient nifi = NifiClient.builder("https://localhost:8443/nifi-api")
 *         .authentication(NifiAuthentication.singleUser("admin", password))
 *         .sslContext(sslContext)
 *         .build();
 *
 * nifi.processGroups().start("2f1c...");
 * }</pre>
 * <p>
 * Every operation throws a subclass of
 * {@link io.github.lazarodevelop.engaidro.client.exception.NifiClientException} on failure.
 */
public interface NifiClient {

    /**
     * Operations about the instance as a whole.
     */
    SystemApi system();

    /**
     * Operations on process groups.
     */
    ProcessGroupApi processGroups();

    /**
     * Operations on controller services.
     */
    ControllerServiceApi controllerServices();

    /**
     * Starts building a client for the NiFi REST API at the given base URL, for example
     * {@code https://localhost:8443/nifi-api}. If the URL has no path, {@code /nifi-api} is appended.
     */
    static NifiClientBuilder builder(String baseUrl) {
        return new NifiClientBuilder(baseUrl);
    }
}
