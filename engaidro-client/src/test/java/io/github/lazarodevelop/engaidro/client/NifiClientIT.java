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

import java.time.Duration;
import java.time.Instant;
import java.util.function.BooleanSupplier;

import io.github.lazarodevelop.engaidro.client.auth.NifiAuthentication;
import io.github.lazarodevelop.engaidro.client.exception.NifiAuthenticationException;
import io.github.lazarodevelop.engaidro.client.exception.NifiNotFoundException;
import io.github.lazarodevelop.engaidro.client.model.ControllerService;
import io.github.lazarodevelop.engaidro.client.model.ControllerServiceState;
import io.github.lazarodevelop.engaidro.client.model.ProcessGroup;
import io.github.lazarodevelop.engaidro.client.testsupport.NifiContainer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Runs the client against a real Apache NiFi in Docker. Skipped when Docker is not available.
 */
@Testcontainers(disabledWithoutDocker = true)
class NifiClientIT {

    @Container
    static final NifiContainer nifi = new NifiContainer();

    static NifiClient client;

    static String groupId;

    static String serviceId;

    @BeforeAll
    static void setUp() {
        client = NifiClient.builder(nifi.baseUrl())
            .authentication(NifiAuthentication.singleUser(nifi.username(), nifi.password()))
            .sslContext(NifiContainer.trustAllSslContext())
            .build();
        groupId = idOf(nifi.rawPost("/process-groups/root/process-groups", """
                {"revision": {"version": 0}, "component": {"name": "engaidro-it", "position": {"x": 0, "y": 0}}}
                """));
        nifi.rawPost("/process-groups/" + groupId + "/processors", """
                {"revision": {"version": 0}, "component": {
                  "type": "org.apache.nifi.processors.standard.GenerateFlowFile", "name": "generate",
                  "config": {"autoTerminatedRelationships": ["success"], "schedulingPeriod": "10 sec"}}}
                """);
        serviceId = idOf(nifi.rawPost("/process-groups/" + groupId + "/controller-services", """
                {"revision": {"version": 0}, "component": {"type": "org.apache.nifi.json.JsonTreeReader", "name": "reader"}}
                """));
    }

    @Test
    void readsSystemInformation() {
        assertThat(client.system().about().version()).isEqualTo("2.13.0");
        assertThat(client.system().status().activeThreadCount()).isGreaterThanOrEqualTo(0);
    }

    @Test
    void navigatesProcessGroups() {
        ProcessGroup root = client.processGroups().root();

        assertThat(root.isRoot()).isTrue();
        assertThat(client.processGroups().children(root.id())).extracting(ProcessGroup::id).contains(groupId);
        assertThat(client.processGroups().get(groupId).name()).isEqualTo("engaidro-it");
    }

    @Test
    void startsAndStopsProcessGroup() {
        client.processGroups().start(groupId);
        awaitUntil(() -> client.processGroups().get(groupId).runningCount() == 1);

        client.processGroups().stop(groupId);
        awaitUntil(() -> client.processGroups().get(groupId).runningCount() == 0);
    }

    @Test
    void enablesAndDisablesControllerService() {
        assertThat(client.controllerServices().listByProcessGroup(groupId)).extracting(ControllerService::id)
            .containsExactly(serviceId);

        ControllerService enabling = client.controllerServices().enable(serviceId);
        assertThat(enabling.state()).isIn(ControllerServiceState.ENABLING, ControllerServiceState.ENABLED);
        awaitUntil(() -> client.controllerServices().get(serviceId).isEnabled());

        client.controllerServices().disable(serviceId);
        awaitUntil(() -> client.controllerServices().get(serviceId).state() == ControllerServiceState.DISABLED);
    }

    @Test
    void reportsMissingComponents() {
        assertThatExceptionOfType(NifiNotFoundException.class)
            .isThrownBy(() -> client.processGroups().get("00000000-0000-0000-0000-000000000000"));
    }

    @Test
    void rejectsWrongPassword() {
        NifiClient wrong = NifiClient.builder(nifi.baseUrl())
            .authentication(NifiAuthentication.singleUser(nifi.username(), "definitely-not-the-password"))
            .sslContext(NifiContainer.trustAllSslContext())
            .build();

        assertThatExceptionOfType(NifiAuthenticationException.class).isThrownBy(() -> wrong.system().about());
    }

    private static String idOf(String json) {
        int start = json.indexOf("\"id\":\"") + 6;
        return json.substring(start, json.indexOf('"', start));
    }

    private static void awaitUntil(BooleanSupplier condition) {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(30));
        while (!condition.getAsBoolean()) {
            if (Instant.now().isAfter(deadline)) {
                throw new AssertionError("Condition not met within 30 seconds");
            }
            try {
                Thread.sleep(500);
            }
            catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new AssertionError(ex);
            }
        }
    }
}
