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
 * General information about a NiFi instance ({@code GET /flow/about}).
 *
 * @param title the product title, usually {@code NiFi}
 * @param version the NiFi version, for example {@code 2.13.0}
 * @param buildTag the source tag the instance was built from, if reported
 * @param timezone the time zone of the NiFi server, if reported
 */
public record NifiAbout(String title, String version, @Nullable String buildTag, @Nullable String timezone) {
}
