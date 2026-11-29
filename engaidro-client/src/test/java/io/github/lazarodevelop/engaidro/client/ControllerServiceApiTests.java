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

import io.github.lazarodevelop.engaidro.client.model.ControllerService;
import io.github.lazarodevelop.engaidro.client.model.ControllerServiceState;
import io.github.lazarodevelop.engaidro.client.model.ValidationStatus;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import static io.github.lazarodevelop.engaidro.client.MockNifi.CLIENT_ID;
import static io.github.lazarodevelop.engaidro.client.MockNifi.fixture;
import static io.github.lazarodevelop.engaidro.client.MockNifi.url;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ControllerServiceApiTests {

    private static final String SERVICE_ID = "28f29eb1-01a2-1000-5a5b-7373864e0f0f";

    private static final String GROUP_ID = "28f29b6b-01a2-1000-2b22-783891e87edb";

    private final MockNifi nifi = MockNifi.create();

    @Test
    void getMapsServiceDetails() {
        this.nifi.server.expect(requestTo(url("/controller-services/" + SERVICE_ID)))
            .andRespond(withSuccess(fixture("controller-service-disabled.json"), MediaType.APPLICATION_JSON));

        ControllerService service = this.nifi.client.controllerServices().get(SERVICE_ID);

        assertThat(service).isEqualTo(new ControllerService(SERVICE_ID, "json-reader",
                "org.apache.nifi.json.JsonTreeReader", GROUP_ID, ControllerServiceState.DISABLED,
                ValidationStatus.VALID));
        assertThat(service.isEnabled()).isFalse();
    }

    @Test
    void listByProcessGroupExcludesInheritedAndNestedServices() {
        this.nifi.server
            .expect(requestTo(url("/flow/process-groups/" + GROUP_ID
                    + "/controller-services?includeAncestorGroups=false&includeDescendantGroups=false")))
            .andRespond(withSuccess(fixture("process-group-controller-services.json"), MediaType.APPLICATION_JSON));

        List<ControllerService> services = this.nifi.client.controllerServices().listByProcessGroup(GROUP_ID);

        assertThat(services).extracting(ControllerService::id).containsExactly(SERVICE_ID);
    }

    @Test
    void enableSendsCurrentRevisionWithClientId() {
        this.nifi.server.expect(requestTo(url("/controller-services/" + SERVICE_ID)))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess(fixture("controller-service-disabled.json"), MediaType.APPLICATION_JSON));
        this.nifi.server.expect(requestTo(url("/controller-services/" + SERVICE_ID + "/run-status")))
            .andExpect(method(HttpMethod.PUT))
            .andExpect(content().json("""
                    {"revision": {"clientId": "%s", "version": 1}, "state": "ENABLED", "disconnectedNodeAcknowledged": false}
                    """.formatted(CLIENT_ID)))
            .andRespond(withSuccess(fixture("controller-service-run-status-enabled.json"),
                    MediaType.APPLICATION_JSON));

        ControllerService service = this.nifi.client.controllerServices().enable(SERVICE_ID);

        assertThat(service.state()).isEqualTo(ControllerServiceState.ENABLED);
        this.nifi.server.verify();
    }

    @Test
    void disableSendsDisabledState() {
        this.nifi.server.expect(requestTo(url("/controller-services/" + SERVICE_ID)))
            .andRespond(withSuccess(fixture("controller-service-enabled.json"), MediaType.APPLICATION_JSON));
        this.nifi.server.expect(requestTo(url("/controller-services/" + SERVICE_ID + "/run-status")))
            .andExpect(content().json("""
                    {"revision": {"clientId": "%s", "version": 3}, "state": "DISABLED"}
                    """.formatted(CLIENT_ID)))
            .andRespond(withSuccess(fixture("controller-service-disabled.json"), MediaType.APPLICATION_JSON));

        ControllerService service = this.nifi.client.controllerServices().disable(SERVICE_ID);

        assertThat(service.state()).isEqualTo(ControllerServiceState.DISABLED);
        this.nifi.server.verify();
    }

    @Test
    void staleRevisionIsRetriedOnceWithFreshRevision() {
        this.nifi.server.expect(requestTo(url("/controller-services/" + SERVICE_ID)))
            .andRespond(withSuccess(fixture("controller-service-disabled.json"), MediaType.APPLICATION_JSON));
        this.nifi.server.expect(requestTo(url("/controller-services/" + SERVICE_ID + "/run-status")))
            .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.TEXT_PLAIN)
                .body("[1, other-client, " + SERVICE_ID + "] is not the most up-to-date revision. "
                        + "This component appears to have been modified."));
        this.nifi.server.expect(requestTo(url("/controller-services/" + SERVICE_ID)))
            .andRespond(withSuccess(fixture("controller-service-enabled.json"), MediaType.APPLICATION_JSON));
        this.nifi.server.expect(requestTo(url("/controller-services/" + SERVICE_ID + "/run-status")))
            .andExpect(content().json("{\"revision\": {\"version\": 3}}"))
            .andRespond(withSuccess(fixture("controller-service-run-status-enabled.json"),
                    MediaType.APPLICATION_JSON));

        ControllerService service = this.nifi.client.controllerServices().enable(SERVICE_ID);

        assertThat(service.isEnabled()).isTrue();
        this.nifi.server.verify();
    }
}
