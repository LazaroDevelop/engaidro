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

import io.github.lazarodevelop.engaidro.client.api.ControllerServiceApi;
import io.github.lazarodevelop.engaidro.client.exception.NifiConflictException;
import io.github.lazarodevelop.engaidro.client.internal.NifiDtos.ControllerServiceEntity;
import io.github.lazarodevelop.engaidro.client.internal.NifiDtos.ControllerServiceRunStatusEntity;
import io.github.lazarodevelop.engaidro.client.internal.NifiDtos.ControllerServicesEntity;
import io.github.lazarodevelop.engaidro.client.internal.NifiDtos.RevisionDto;
import io.github.lazarodevelop.engaidro.client.model.ControllerService;

final class DefaultControllerServiceApi implements ControllerServiceApi {

    private static final String ENABLED = "ENABLED";

    private static final String DISABLED = "DISABLED";

    private final NifiHttp http;

    private final String clientId;

    DefaultControllerServiceApi(NifiHttp http, String clientId) {
        this.http = http;
        this.clientId = clientId;
    }

    @Override
    public ControllerService get(String id) {
        return NifiMappers.toControllerService(fetch(id));
    }

    @Override
    public List<ControllerService> listByProcessGroup(String processGroupId) {
        ControllerServicesEntity entity = this.http.get(ControllerServicesEntity.class,
                "/flow/process-groups/{id}/controller-services?includeAncestorGroups=false&includeDescendantGroups=false",
                processGroupId);
        return NifiMappers.toControllerServices(entity.controllerServices());
    }

    @Override
    public ControllerService enable(String id) {
        return changeRunStatus(id, ENABLED);
    }

    @Override
    public ControllerService disable(String id) {
        return changeRunStatus(id, DISABLED);
    }

    /**
     * Reads the current revision and sends the change with it. If someone else modified the service in
     * between, NiFi rejects the stale revision; the change is retried once with a fresh one.
     */
    private ControllerService changeRunStatus(String id, String state) {
        try {
            return sendRunStatus(id, state);
        }
        catch (NifiConflictException ex) {
            return sendRunStatus(id, state);
        }
    }

    private ControllerService sendRunStatus(String id, String state) {
        RevisionDto current = fetch(id).revision();
        long version = (current != null) ? current.version() : 0;
        ControllerServiceRunStatusEntity request = new ControllerServiceRunStatusEntity(
                new RevisionDto(this.clientId, version), state, false);
        return NifiMappers.toControllerService(this.http.put(request, ControllerServiceEntity.class,
                "/controller-services/{id}/run-status", id));
    }

    private ControllerServiceEntity fetch(String id) {
        return this.http.get(ControllerServiceEntity.class, "/controller-services/{id}", id);
    }
}
