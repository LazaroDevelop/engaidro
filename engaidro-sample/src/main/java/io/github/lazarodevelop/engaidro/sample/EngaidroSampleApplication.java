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

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Example application that orchestrates Apache NiFi with EngAidro.
 * <p>
 * It declares no NiFi configuration of its own: the {@link io.github.lazarodevelop.engaidro.client.NifiClient}
 * injected into the controllers is created by the EngAidro auto-configuration from {@code engaidro.*}
 * properties.
 */
@SpringBootApplication
public class EngaidroSampleApplication {

    public static void main(String[] args) {
        SpringApplication.run(EngaidroSampleApplication.class, args);
    }
}
