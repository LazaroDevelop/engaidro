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
import java.util.Locale;

import io.github.lazarodevelop.engaidro.client.exception.NifiClientException;
import io.github.lazarodevelop.engaidro.client.internal.NifiDtos.AboutDto;
import io.github.lazarodevelop.engaidro.client.internal.NifiDtos.AboutEntity;
import io.github.lazarodevelop.engaidro.client.internal.NifiDtos.ControllerServiceDto;
import io.github.lazarodevelop.engaidro.client.internal.NifiDtos.ControllerServiceEntity;
import io.github.lazarodevelop.engaidro.client.internal.NifiDtos.ControllerStatusDto;
import io.github.lazarodevelop.engaidro.client.internal.NifiDtos.ControllerStatusEntity;
import io.github.lazarodevelop.engaidro.client.internal.NifiDtos.ProcessGroupDto;
import io.github.lazarodevelop.engaidro.client.internal.NifiDtos.ProcessGroupEntity;
import io.github.lazarodevelop.engaidro.client.internal.NifiDtos.ProcessGroupStatusSnapshotDto;
import io.github.lazarodevelop.engaidro.client.model.ControllerService;
import io.github.lazarodevelop.engaidro.client.model.ControllerServiceState;
import io.github.lazarodevelop.engaidro.client.model.FlowStatus;
import io.github.lazarodevelop.engaidro.client.model.NifiAbout;
import io.github.lazarodevelop.engaidro.client.model.ProcessGroup;
import io.github.lazarodevelop.engaidro.client.model.ValidationStatus;
import org.jspecify.annotations.Nullable;

/**
 * Translates the NiFi wire format into the public model (the anti-corruption layer).
 */
final class NifiMappers {

    private NifiMappers() {
    }

    static NifiAbout toAbout(AboutEntity entity) {
        AboutDto about = required(entity.about(), "about");
        return new NifiAbout(orDefault(about.title(), "NiFi"), required(about.version(), "about.version"),
                about.buildTag(), about.timezone());
    }

    static FlowStatus toFlowStatus(ControllerStatusEntity entity) {
        ControllerStatusDto status = required(entity.controllerStatus(), "controllerStatus");
        return new FlowStatus(status.activeThreadCount(), status.flowFilesQueued(), status.bytesQueued(),
                status.runningCount(), status.stoppedCount(), status.invalidCount(), status.disabledCount());
    }

    static ProcessGroup toProcessGroup(ProcessGroupEntity entity) {
        ProcessGroupDto component = entity.component();
        String id = firstNonNull(entity.id(), (component != null) ? component.id() : null, "process group id");
        ProcessGroupStatusSnapshotDto snapshot = (entity.status() != null) ? entity.status().aggregateSnapshot() : null;
        return new ProcessGroup(id, (component != null) ? component.name() : null,
                (component != null) ? component.parentGroupId() : null, entity.runningCount(),
                entity.stoppedCount(), entity.invalidCount(), entity.disabledCount(),
                (snapshot != null) ? snapshot.flowFilesQueued() : 0, (snapshot != null) ? snapshot.bytesQueued() : 0);
    }

    static List<ProcessGroup> toProcessGroups(@Nullable List<ProcessGroupEntity> entities) {
        return (entities != null) ? entities.stream().map(NifiMappers::toProcessGroup).toList() : List.of();
    }

    static ControllerService toControllerService(ControllerServiceEntity entity) {
        ControllerServiceDto component = entity.component();
        String id = firstNonNull(entity.id(), (component != null) ? component.id() : null, "controller service id");
        String state = (component != null && component.state() != null) ? component.state()
                : (entity.status() != null) ? entity.status().runStatus() : null;
        String validation = (component != null && component.validationStatus() != null) ? component.validationStatus()
                : (entity.status() != null) ? entity.status().validationStatus() : null;
        String parentGroupId = (component != null && component.parentGroupId() != null) ? component.parentGroupId()
                : entity.parentGroupId();
        return new ControllerService(id, (component != null) ? component.name() : null,
                (component != null) ? component.type() : null, parentGroupId,
                parseEnum(ControllerServiceState.class, state, ControllerServiceState.UNKNOWN),
                parseEnum(ValidationStatus.class, validation, ValidationStatus.UNKNOWN));
    }

    static List<ControllerService> toControllerServices(@Nullable List<ControllerServiceEntity> entities) {
        return (entities != null) ? entities.stream().map(NifiMappers::toControllerService).toList() : List.of();
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> type, @Nullable String value, E fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return Enum.valueOf(type, value.toUpperCase(Locale.ROOT));
        }
        catch (IllegalArgumentException ex) {
            return fallback;
        }
    }

    private static String firstNonNull(@Nullable String first, @Nullable String second, String what) {
        if (first != null) {
            return first;
        }
        return required(second, what);
    }

    private static <T> T required(@Nullable T value, String what) {
        if (value == null) {
            throw new NifiClientException("Unexpected response from Apache NiFi: missing " + what);
        }
        return value;
    }

    private static String orDefault(@Nullable String value, String fallback) {
        return (value != null) ? value : fallback;
    }
}
