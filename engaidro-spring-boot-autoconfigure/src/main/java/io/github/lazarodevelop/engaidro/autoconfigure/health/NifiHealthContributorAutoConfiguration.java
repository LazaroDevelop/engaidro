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

package io.github.lazarodevelop.engaidro.autoconfigure.health;

import io.github.lazarodevelop.engaidro.autoconfigure.NifiAutoConfiguration;
import io.github.lazarodevelop.engaidro.client.NifiClient;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.health.autoconfigure.contributor.ConditionalOnEnabledHealthIndicator;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.context.annotation.Bean;

/**
 * Auto-configuration for the Apache NiFi {@link HealthIndicator}, shown as {@code nifi} in
 * {@code /actuator/health}.
 * <p>
 * Ordered after {@link NifiAutoConfiguration}: {@code @ConditionalOnBean(NifiClient.class)} only sees beans from
 * configurations that have already been processed.
 */
@AutoConfiguration(after = NifiAutoConfiguration.class)
@ConditionalOnClass({ HealthIndicator.class, NifiClient.class })
@ConditionalOnBean(NifiClient.class)
@ConditionalOnEnabledHealthIndicator("nifi")
public final class NifiHealthContributorAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(name = "nifiHealthIndicator")
    NifiHealthIndicator nifiHealthIndicator(NifiClient nifiClient) {
        return new NifiHealthIndicator(nifiClient);
    }
}
