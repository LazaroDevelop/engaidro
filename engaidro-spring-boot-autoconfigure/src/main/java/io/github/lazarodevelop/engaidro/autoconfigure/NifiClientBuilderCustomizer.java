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

package io.github.lazarodevelop.engaidro.autoconfigure;

import io.github.lazarodevelop.engaidro.client.NifiClientBuilder;

/**
 * Callback to adjust the auto-configured {@link io.github.lazarodevelop.engaidro.client.NifiClient} before it is
 * built, without replacing it.
 * <p>
 * Declare one or more beans of this type; they run in {@link org.springframework.core.Ordered order} after the
 * {@code engaidro.*} properties have been applied:
 *
 * <pre>{@code
 * @Bean
 * NifiClientBuilderCustomizer tracingHeader() {
 *     return (builder) -> builder.customize((rest) -> rest.defaultHeader("X-Origin", "orders-service"));
 * }
 * }</pre>
 */
@FunctionalInterface
public interface NifiClientBuilderCustomizer {

    /**
     * Customizes the builder.
     */
    void customize(NifiClientBuilder builder);
}
