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

import java.util.List;

import io.github.lazarodevelop.engaidro.client.NifiClient;
import io.github.lazarodevelop.engaidro.client.api.ProcessGroupApi;
import io.github.lazarodevelop.engaidro.client.model.ControllerService;
import io.github.lazarodevelop.engaidro.client.model.ProcessGroup;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes the process groups directly under the NiFi root as "pipelines" that can be started and stopped.
 */
@RestController
@RequestMapping("/api/pipelines")
class PipelineController {

    private final NifiClient nifi;

    PipelineController(NifiClient nifi) {
        this.nifi = nifi;
    }

    @GetMapping
    List<ProcessGroup> list() {
        return this.nifi.processGroups().children(ProcessGroupApi.ROOT);
    }

    @GetMapping("/{id}")
    ProcessGroup get(@PathVariable String id) {
        return this.nifi.processGroups().get(id);
    }

    @PostMapping("/{id}/start")
    ResponseEntity<Void> start(@PathVariable String id) {
        this.nifi.processGroups().start(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/stop")
    ResponseEntity<Void> stop(@PathVariable String id) {
        this.nifi.processGroups().stop(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/controller-services")
    List<ControllerService> controllerServices(@PathVariable String id) {
        return this.nifi.controllerServices().listByProcessGroup(id);
    }
}
