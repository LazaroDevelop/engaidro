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

import io.github.lazarodevelop.engaidro.client.model.ProcessGroup;

/**
 * Reading and scheduling NiFi process groups.
 * <p>
 * Wherever a group identifier is expected, the alias {@code "root"} refers to the root group of the flow.
 */
public interface ProcessGroupApi {

    /**
     * Alias NiFi accepts for the identifier of the root process group.
     */
    String ROOT = "root";

    /**
     * Returns the group with the given identifier.
     *
     * @throws io.github.lazarodevelop.engaidro.client.exception.NifiNotFoundException if no such group exists
     */
    ProcessGroup get(String id);

    /**
     * Returns the root group of the flow.
     */
    ProcessGroup root();

    /**
     * Returns the groups nested directly inside the given group.
     */
    List<ProcessGroup> children(String parentId);

    /**
     * Starts every component in the group and its nested groups.
     * <p>
     * Components that are invalid, disabled, or depend on a disabled controller service stay stopped.
     */
    void start(String id);

    /**
     * Stops every component in the group and its nested groups.
     */
    void stop(String id);
}
