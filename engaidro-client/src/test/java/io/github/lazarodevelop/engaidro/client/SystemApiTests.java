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

import io.github.lazarodevelop.engaidro.client.model.FlowStatus;
import io.github.lazarodevelop.engaidro.client.model.NifiAbout;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

import static io.github.lazarodevelop.engaidro.client.MockNifi.fixture;
import static io.github.lazarodevelop.engaidro.client.MockNifi.url;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class SystemApiTests {

    private final MockNifi nifi = MockNifi.create();

    @Test
    void aboutReturnsVersion() {
        this.nifi.server.expect(requestTo(url("/flow/about")))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess(fixture("flow-about.json"), MediaType.APPLICATION_JSON));

        NifiAbout about = this.nifi.client.system().about();

        assertThat(about).isEqualTo(new NifiAbout("NiFi", "2.13.0", "rel/nifi-2.13.0", "UTC"));
        this.nifi.server.verify();
    }

    @Test
    void statusReturnsControllerCounts() {
        this.nifi.server.expect(requestTo(url("/flow/status")))
            .andRespond(withSuccess(fixture("flow-status.json"), MediaType.APPLICATION_JSON));

        FlowStatus status = this.nifi.client.system().status();

        assertThat(status).isEqualTo(new FlowStatus(0, 0, 0, 0, 0, 0, 0));
        this.nifi.server.verify();
    }
}
