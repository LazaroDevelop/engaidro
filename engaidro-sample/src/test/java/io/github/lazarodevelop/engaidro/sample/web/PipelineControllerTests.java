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

import java.net.ConnectException;
import java.util.List;

import io.github.lazarodevelop.engaidro.client.NifiClient;
import io.github.lazarodevelop.engaidro.client.api.ProcessGroupApi;
import io.github.lazarodevelop.engaidro.client.exception.NifiAuthenticationException;
import io.github.lazarodevelop.engaidro.client.exception.NifiConnectionException;
import io.github.lazarodevelop.engaidro.client.exception.NifiNotFoundException;
import io.github.lazarodevelop.engaidro.client.model.ControllerService;
import io.github.lazarodevelop.engaidro.client.model.ControllerServiceState;
import io.github.lazarodevelop.engaidro.client.model.ProcessGroup;
import io.github.lazarodevelop.engaidro.client.model.ValidationStatus;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Web layer only: {@code @WebMvcTest} starts MVC without the rest of the application, and the auto-configured
 * {@link NifiClient} is replaced by a mock.
 */
@WebMvcTest({ PipelineController.class, ControllerServiceController.class, NifiExceptionHandler.class })
class PipelineControllerTests {

    private static final ProcessGroup INGEST = new ProcessGroup("pg-1", "ingest", "root-id", 3, 0, 0, 0, 12, 2048);

    @Autowired
    private MockMvc mvc;

    @MockitoBean(answers = Answers.RETURNS_DEEP_STUBS)
    private NifiClient nifi;

    @Test
    void listsPipelinesUnderTheRootGroup() throws Exception {
        given(this.nifi.processGroups().children("root")).willReturn(List.of(INGEST));

        this.mvc.perform(get("/api/pipelines"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value("pg-1"))
            .andExpect(jsonPath("$[0].name").value("ingest"))
            .andExpect(jsonPath("$[0].runningCount").value(3))
            .andExpect(jsonPath("$[0].root").value(false));
    }

    @Test
    void startsPipeline() throws Exception {
        this.mvc.perform(post("/api/pipelines/pg-1/start")).andExpect(status().isNoContent());

        verify(this.nifi.processGroups()).start("pg-1");
    }

    @Test
    void stopsPipeline() throws Exception {
        this.mvc.perform(post("/api/pipelines/pg-1/stop")).andExpect(status().isNoContent());

        verify(this.nifi.processGroups()).stop("pg-1");
    }

    @Test
    void enablesControllerService() throws Exception {
        given(this.nifi.controllerServices().enable("cs-1")).willReturn(new ControllerService("cs-1", "reader",
                "org.apache.nifi.json.JsonTreeReader", "pg-1", ControllerServiceState.ENABLING, ValidationStatus.VALID));

        this.mvc.perform(post("/api/controller-services/cs-1/enable"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.state").value("ENABLING"));
    }

    @Test
    void missingPipelineIsNotFound() throws Exception {
        given(this.nifi.processGroups().get("nope")).willThrow(new NifiNotFoundException(404, "GET",
                "https://nifi/nifi-api/process-groups/nope", "Unable to locate group with id 'nope'."));

        this.mvc.perform(get("/api/pipelines/nope"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.title").value("NiFi component not found"))
            .andExpect(jsonPath("$.detail").value("Unable to locate group with id 'nope'."));
    }

    @Test
    void unreachableNifiIsServiceUnavailable() throws Exception {
        // Resolve the deep stub first: calling it inside willThrow(...).given(...) would break the stubbing
        ProcessGroupApi processGroups = this.nifi.processGroups();
        willThrow(new NifiConnectionException("https://nifi/nifi-api", new ConnectException("Connection refused")))
            .given(processGroups)
            .start("pg-1");

        this.mvc.perform(post("/api/pipelines/pg-1/start"))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.title").value("NiFi is unavailable"));
    }

    @Test
    void rejectedCredentialsAreABadGateway() throws Exception {
        given(this.nifi.processGroups().children("root"))
            .willThrow(new NifiAuthenticationException(401, "GET", "https://nifi/nifi-api/x", "Unauthorized"));

        this.mvc.perform(get("/api/pipelines")).andExpect(status().isBadGateway());
    }
}
