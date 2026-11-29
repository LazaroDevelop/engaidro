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

import io.github.lazarodevelop.engaidro.client.model.FlowStatus;
import io.github.lazarodevelop.engaidro.client.model.NifiAbout;

/**
 * Information about the NiFi instance as a whole.
 */
public interface SystemApi {

    /**
     * Returns the product title and version of the instance ({@code GET /flow/about}).
     */
    NifiAbout about();

    /**
     * Returns thread, queue and component counts for the whole flow ({@code GET /flow/status}).
     */
    FlowStatus status();
}
