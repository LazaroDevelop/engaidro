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
import org.junit.jupiter.api.Test;

import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class NifiHealthContributorAutoConfigurationTests {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withConfiguration(
                AutoConfigurations.of(NifiAutoConfiguration.class, NifiHealthContributorAutoConfiguration.class))
        .withPropertyValues("engaidro.base-url=https://nifi.example.test:8443");

    @Test
    void registersNifiHealthIndicator() {
        this.runner.run((context) -> assertThat(context).hasSingleBean(NifiHealthIndicator.class)
            .hasBean("nifiHealthIndicator"));
    }

    @Test
    void canBeDisabledWithManagementProperty() {
        this.runner.withPropertyValues("management.health.nifi.enabled=false")
            .run((context) -> assertThat(context).doesNotHaveBean(NifiHealthIndicator.class));
    }

    @Test
    void backsOffWithoutActuator() {
        this.runner.withClassLoader(new FilteredClassLoader(HealthIndicator.class))
            .run((context) -> assertThat(context).doesNotHaveBean(NifiHealthIndicator.class));
    }

    @Test
    void backsOffWhenEngaidroIsDisabled() {
        // No NifiClient bean, so @ConditionalOnBean does not match
        this.runner.withPropertyValues("engaidro.enabled=false")
            .run((context) -> assertThat(context).doesNotHaveBean(NifiHealthIndicator.class));
    }
}
