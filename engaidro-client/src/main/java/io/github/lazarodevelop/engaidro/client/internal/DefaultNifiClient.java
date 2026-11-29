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

import io.github.lazarodevelop.engaidro.client.NifiClient;
import io.github.lazarodevelop.engaidro.client.api.ControllerServiceApi;
import io.github.lazarodevelop.engaidro.client.api.ProcessGroupApi;
import io.github.lazarodevelop.engaidro.client.api.SystemApi;

final class DefaultNifiClient implements NifiClient {

    private final String baseUrl;

    private final SystemApi system;

    private final ProcessGroupApi processGroups;

    private final ControllerServiceApi controllerServices;

    DefaultNifiClient(NifiHttp http, String baseUrl, String clientId) {
        this.baseUrl = baseUrl;
        this.system = new DefaultSystemApi(http);
        this.processGroups = new DefaultProcessGroupApi(http);
        this.controllerServices = new DefaultControllerServiceApi(http, clientId);
    }

    @Override
    public SystemApi system() {
        return this.system;
    }

    @Override
    public ProcessGroupApi processGroups() {
        return this.processGroups;
    }

    @Override
    public ControllerServiceApi controllerServices() {
        return this.controllerServices;
    }

    @Override
    public String toString() {
        return "NifiClient[" + this.baseUrl + "]";
    }
}
