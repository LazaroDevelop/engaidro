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

package io.github.lazarodevelop.engaidro.client.api;

import java.util.List;

import io.github.lazarodevelop.engaidro.client.model.ControllerService;

/**
 * Reading, enabling and disabling NiFi controller services.
 */
public interface ControllerServiceApi {

    /**
     * Returns the controller service with the given identifier.
     *
     * @throws io.github.lazarodevelop.engaidro.client.exception.NifiNotFoundException if no such service exists
     */
    ControllerService get(String id);

    /**
     * Returns the controller services defined directly in the given process group, excluding those inherited
     * from ancestor groups and those defined in nested groups.
     */
    List<ControllerService> listByProcessGroup(String processGroupId);

    /**
     * Requests the service to be enabled and returns its state right after the request.
     * <p>
     * Enabling is asynchronous in NiFi, so the returned state is often
     * {@link io.github.lazarodevelop.engaidro.client.model.ControllerServiceState#ENABLING}. Enabling a service
     * that is already enabled has no effect.
     */
    ControllerService enable(String id);

    /**
     * Requests the service to be disabled and returns its state right after the request.
     * <p>
     * NiFi refuses to disable a service while running components still reference it.
     */
    ControllerService disable(String id);
}
