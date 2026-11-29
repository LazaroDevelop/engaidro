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

package io.github.lazarodevelop.engaidro.client.model;

import org.jspecify.annotations.Nullable;

/**
 * A NiFi controller service: a shared resource, such as a connection pool or a record reader, used by
 * processors.
 *
 * @param id the unique identifier of the service
 * @param name the service name, or {@code null} if the client may not read the service's details
 * @param type the fully qualified implementation class, or {@code null} if not readable
 * @param parentGroupId the identifier of the process group that owns the service, if any
 * @param state the current run state
 * @param validationStatus whether the service configuration is valid
 */
public record ControllerService(String id, @Nullable String name, @Nullable String type,
        @Nullable String parentGroupId, ControllerServiceState state, ValidationStatus validationStatus) {

    /**
     * Returns whether the service is fully enabled.
     */
    public boolean isEnabled() {
        return this.state == ControllerServiceState.ENABLED;
    }
}
