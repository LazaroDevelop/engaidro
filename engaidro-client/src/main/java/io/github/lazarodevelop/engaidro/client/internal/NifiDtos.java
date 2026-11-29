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

import org.jspecify.annotations.Nullable;

/**
 * Wire format of the NiFi REST API: JSON-shaped records holding only the fields the client reads or
 * writes. Unknown fields are ignored when reading.
 * <p>
 * They never leave the {@code internal} package; {@link NifiMappers} turns them into the public model.
 */
final class NifiDtos {

    private NifiDtos() {
    }

    record RevisionDto(@Nullable String clientId, long version) {
    }

    // GET /flow/about

    record AboutEntity(@Nullable AboutDto about) {
    }

    record AboutDto(@Nullable String title, @Nullable String version, @Nullable String buildTag,
            @Nullable String timezone) {
    }

    // GET /flow/status

    record ControllerStatusEntity(@Nullable ControllerStatusDto controllerStatus) {
    }

    record ControllerStatusDto(int activeThreadCount, long flowFilesQueued, long bytesQueued, int runningCount,
            int stoppedCount, int invalidCount, int disabledCount) {
    }

    // GET /process-groups/{id}, GET /process-groups/{id}/process-groups

    record ProcessGroupEntity(@Nullable String id, @Nullable ProcessGroupDto component, int runningCount,
            int stoppedCount, int invalidCount, int disabledCount, @Nullable ProcessGroupStatusDto status) {
    }

    record ProcessGroupDto(@Nullable String id, @Nullable String name, @Nullable String parentGroupId) {
    }

    record ProcessGroupStatusDto(@Nullable ProcessGroupStatusSnapshotDto aggregateSnapshot) {
    }

    record ProcessGroupStatusSnapshotDto(long flowFilesQueued, long bytesQueued) {
    }

    record ProcessGroupsEntity(@Nullable List<ProcessGroupEntity> processGroups) {
    }

    // PUT /flow/process-groups/{id}

    record ScheduleComponentsEntity(String id, String state, boolean disconnectedNodeAcknowledged) {
    }

    // GET /controller-services/{id}, GET /flow/process-groups/{id}/controller-services

    record ControllerServiceEntity(@Nullable String id, @Nullable RevisionDto revision,
            @Nullable String parentGroupId, @Nullable ControllerServiceDto component,
            @Nullable ControllerServiceStatusDto status) {
    }

    record ControllerServiceDto(@Nullable String id, @Nullable String name, @Nullable String type,
            @Nullable String parentGroupId, @Nullable String state, @Nullable String validationStatus) {
    }

    record ControllerServiceStatusDto(@Nullable String runStatus, @Nullable String validationStatus) {
    }

    record ControllerServicesEntity(@Nullable List<ControllerServiceEntity> controllerServices) {
    }

    // PUT /controller-services/{id}/run-status

    record ControllerServiceRunStatusEntity(RevisionDto revision, String state,
            boolean disconnectedNodeAcknowledged) {
    }
}
