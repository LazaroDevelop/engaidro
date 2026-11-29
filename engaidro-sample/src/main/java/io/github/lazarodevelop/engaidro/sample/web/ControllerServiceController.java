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

package io.github.lazarodevelop.engaidro.sample.web;

import io.github.lazarodevelop.engaidro.client.NifiClient;
import io.github.lazarodevelop.engaidro.client.model.ControllerService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Enables and disables NiFi controller services. Both operations are asynchronous in NiFi, so the returned state
 * is usually ENABLING or DISABLING.
 */
@RestController
@RequestMapping("/api/controller-services")
class ControllerServiceController {

    private final NifiClient nifi;

    ControllerServiceController(NifiClient nifi) {
        this.nifi = nifi;
    }

    @GetMapping("/{id}")
    ControllerService get(@PathVariable String id) {
        return this.nifi.controllerServices().get(id);
    }

    @PostMapping("/{id}/enable")
    ControllerService enable(@PathVariable String id) {
        return this.nifi.controllerServices().enable(id);
    }

    @PostMapping("/{id}/disable")
    ControllerService disable(@PathVariable String id) {
        return this.nifi.controllerServices().disable(id);
    }
}
