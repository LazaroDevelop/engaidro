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

import io.github.lazarodevelop.engaidro.client.api.ProcessGroupApi;
import io.github.lazarodevelop.engaidro.client.internal.NifiDtos.ProcessGroupEntity;
import io.github.lazarodevelop.engaidro.client.internal.NifiDtos.ProcessGroupsEntity;
import io.github.lazarodevelop.engaidro.client.internal.NifiDtos.ScheduleComponentsEntity;
import io.github.lazarodevelop.engaidro.client.model.ProcessGroup;

final class DefaultProcessGroupApi implements ProcessGroupApi {

    private static final String RUNNING = "RUNNING";

    private static final String STOPPED = "STOPPED";

    private final NifiHttp http;

    DefaultProcessGroupApi(NifiHttp http) {
        this.http = http;
    }

    @Override
    public ProcessGroup get(String id) {
        return NifiMappers.toProcessGroup(this.http.get(ProcessGroupEntity.class, "/process-groups/{id}", id));
    }

    @Override
    public ProcessGroup root() {
        return get(ROOT);
    }

    @Override
    public List<ProcessGroup> children(String parentId) {
        ProcessGroupsEntity entity = this.http.get(ProcessGroupsEntity.class, "/process-groups/{id}/process-groups",
                parentId);
        return NifiMappers.toProcessGroups(entity.processGroups());
    }

    @Override
    public void start(String id) {
        schedule(id, RUNNING);
    }

    @Override
    public void stop(String id) {
        schedule(id, STOPPED);
    }

    private void schedule(String id, String state) {
        // The schedule endpoint requires the real identifier in the body; it does not accept the "root" alias
        String groupId = ROOT.equals(id) ? root().id() : id;
        this.http.put(new ScheduleComponentsEntity(groupId, state, false), ScheduleComponentsEntity.class,
                "/flow/process-groups/{id}", groupId);
    }
}
