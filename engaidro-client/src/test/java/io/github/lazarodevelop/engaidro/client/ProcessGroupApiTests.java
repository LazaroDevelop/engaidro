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

package io.github.lazarodevelop.engaidro.client;

import java.util.List;

import io.github.lazarodevelop.engaidro.client.model.ProcessGroup;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

import static io.github.lazarodevelop.engaidro.client.MockNifi.fixture;
import static io.github.lazarodevelop.engaidro.client.MockNifi.url;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ProcessGroupApiTests {

    private static final String ROOT_ID = "28e96d3e-01a2-1000-9a1a-f796d22c986e";

    private static final String DEMO_ID = "28f29b6b-01a2-1000-2b22-783891e87edb";

    private final MockNifi nifi = MockNifi.create();

    @Test
    void getMapsGroupDetailsAndCounts() {
        this.nifi.server.expect(requestTo(url("/process-groups/" + DEMO_ID)))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess(fixture("process-group.json"), MediaType.APPLICATION_JSON));

        ProcessGroup group = this.nifi.client.processGroups().get(DEMO_ID);

        assertThat(group).isEqualTo(new ProcessGroup(DEMO_ID, "engaidro-demo", ROOT_ID, 0, 1, 0, 0, 0, 0));
        assertThat(group.isRoot()).isFalse();
    }

    @Test
    void rootUsesAliasAndHasNoParent() {
        this.nifi.server.expect(requestTo(url("/process-groups/root")))
            .andRespond(withSuccess(fixture("process-group-root.json"), MediaType.APPLICATION_JSON));

        ProcessGroup root = this.nifi.client.processGroups().root();

        assertThat(root.id()).isEqualTo(ROOT_ID);
        assertThat(root.name()).isEqualTo("NiFi Flow");
        assertThat(root.isRoot()).isTrue();
    }

    @Test
    void childrenListsNestedGroups() {
        this.nifi.server.expect(requestTo(url("/process-groups/root/process-groups")))
            .andRespond(withSuccess(fixture("process-groups-children.json"), MediaType.APPLICATION_JSON));

        List<ProcessGroup> children = this.nifi.client.processGroups().children("root");

        assertThat(children).extracting(ProcessGroup::id, ProcessGroup::name)
            .containsExactly(org.assertj.core.groups.Tuple.tuple(DEMO_ID, "engaidro-demo"));
    }

    @Test
    void startSchedulesGroupAsRunning() {
        this.nifi.server.expect(requestTo(url("/flow/process-groups/" + DEMO_ID)))
            .andExpect(method(HttpMethod.PUT))
            .andExpect(content().json("""
                    {"id": "%s", "state": "RUNNING", "disconnectedNodeAcknowledged": false}
                    """.formatted(DEMO_ID), org.springframework.test.json.JsonCompareMode.STRICT))
            .andRespond(withSuccess(fixture("schedule-running.json"), MediaType.APPLICATION_JSON));

        this.nifi.client.processGroups().start(DEMO_ID);

        this.nifi.server.verify();
    }

    @Test
    void stopSchedulesGroupAsStopped() {
        this.nifi.server.expect(requestTo(url("/flow/process-groups/" + DEMO_ID)))
            .andExpect(method(HttpMethod.PUT))
            .andExpect(content().json("""
                    {"id": "%s", "state": "STOPPED"}
                    """.formatted(DEMO_ID)))
            .andRespond(withSuccess("{\"id\":\"%s\",\"state\":\"STOPPED\"}".formatted(DEMO_ID),
                    MediaType.APPLICATION_JSON));

        this.nifi.client.processGroups().stop(DEMO_ID);

        this.nifi.server.verify();
    }

    @Test
    void startRootResolvesRealIdentifierFirst() {
        this.nifi.server.expect(requestTo(url("/process-groups/root")))
            .andRespond(withSuccess(fixture("process-group-root.json"), MediaType.APPLICATION_JSON));
        this.nifi.server.expect(requestTo(url("/flow/process-groups/" + ROOT_ID)))
            .andExpect(content().json("{\"id\": \"%s\", \"state\": \"RUNNING\"}".formatted(ROOT_ID)))
            .andRespond(withSuccess("{\"id\":\"%s\",\"state\":\"RUNNING\"}".formatted(ROOT_ID),
                    MediaType.APPLICATION_JSON));

        this.nifi.client.processGroups().start("root");

        this.nifi.server.verify();
    }
}
