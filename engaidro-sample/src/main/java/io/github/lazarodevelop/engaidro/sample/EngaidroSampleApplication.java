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

package io.github.lazarodevelop.engaidro.sample;

import io.github.lazarodevelop.engaidro.client.NifiClient;
import io.github.lazarodevelop.engaidro.client.model.NifiAbout;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Bean;

/**
 * Example application that orchestrates Apache NiFi with EngAidro.
 * <p>
 * The application declares no NiFi configuration of its own: the {@link NifiClient} is created by the EngAidro
 * auto-configuration from {@code engaidro.*} properties.
 */
@SpringBootApplication
public class EngaidroSampleApplication {

    private static final Logger logger = LoggerFactory.getLogger(EngaidroSampleApplication.class);

    public static void main(String[] args) {
        SpringApplication.run(EngaidroSampleApplication.class, args);
    }

    /**
     * Logs the NiFi version at startup when {@code sample.log-nifi-version=true}. Off by default, so the
     * application starts without a running NiFi.
     */
    @Bean
    @ConditionalOnBooleanProperty("sample.log-nifi-version")
    ApplicationRunner logNifiVersion(NifiClient nifi) {
        return (args) -> {
            NifiAbout about = nifi.system().about();
            logger.info("***");
            logger.info("Connected to {} {} with {}", about.title(), about.version(), nifi);
            logger.info("Root process group: {}", nifi.processGroups().root().name());
            logger.info("***");
        };
    }
}
