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
 * A NiFi process group: a container of processors, connections and nested groups.
 * <p>
 * The counts cover the components directly and indirectly contained in the group.
 *
 * @param id the unique identifier of the group
 * @param name the group name, or {@code null} if the client may not read the group's details
 * @param parentGroupId the identifier of the parent group, or {@code null} for the root group
 * @param runningCount components in the running state
 * @param stoppedCount components in the stopped state
 * @param invalidCount components that cannot run because their configuration is invalid
 * @param disabledCount components that are disabled
 * @param flowFilesQueued FlowFiles waiting in the group's connections
 * @param bytesQueued bytes waiting in the group's connections
 */
public record ProcessGroup(String id, @Nullable String name, @Nullable String parentGroupId, int runningCount,
        int stoppedCount, int invalidCount, int disabledCount, long flowFilesQueued, long bytesQueued) {

    /**
     * Returns whether this is the root group of the flow.
     */
    public boolean isRoot() {
        return this.parentGroupId == null;
    }
}
