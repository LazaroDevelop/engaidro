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

/**
 * Immutable view of NiFi resources returned by the client.
 * <p>
 * These records contain only the fields the client exposes. They are not the NiFi wire format,
 * so additive changes to the NiFi API do not affect them.
 */
@NullMarked
package io.github.lazarodevelop.engaidro.client.model;

import org.jspecify.annotations.NullMarked;
