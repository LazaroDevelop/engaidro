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

/**
 * Run state of a NiFi controller service.
 * <p>
 * Enabling and disabling are asynchronous in NiFi: right after a request the service is usually in
 * {@link #ENABLING} or {@link #DISABLING}.
 */
public enum ControllerServiceState {

    ENABLED,

    ENABLING,

    DISABLED,

    DISABLING,

    /**
     * A state this client version does not know, reported by a newer NiFi release.
     */
    UNKNOWN
}
