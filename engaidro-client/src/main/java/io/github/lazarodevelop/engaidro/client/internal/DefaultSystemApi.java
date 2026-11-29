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

import io.github.lazarodevelop.engaidro.client.api.SystemApi;
import io.github.lazarodevelop.engaidro.client.internal.NifiDtos.AboutEntity;
import io.github.lazarodevelop.engaidro.client.internal.NifiDtos.ControllerStatusEntity;
import io.github.lazarodevelop.engaidro.client.model.FlowStatus;
import io.github.lazarodevelop.engaidro.client.model.NifiAbout;

final class DefaultSystemApi implements SystemApi {

    private final NifiHttp http;

    DefaultSystemApi(NifiHttp http) {
        this.http = http;
    }

    @Override
    public NifiAbout about() {
        return NifiMappers.toAbout(this.http.get(AboutEntity.class, "/flow/about"));
    }

    @Override
    public FlowStatus status() {
        return NifiMappers.toFlowStatus(this.http.get(ControllerStatusEntity.class, "/flow/status"));
    }
}
