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

import java.net.ConnectException;

import io.github.lazarodevelop.engaidro.client.NifiClient;
import io.github.lazarodevelop.engaidro.client.exception.NifiConnectionException;
import io.github.lazarodevelop.engaidro.client.model.FlowStatus;
import io.github.lazarodevelop.engaidro.client.model.NifiAbout;
import org.junit.jupiter.api.Test;

import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;

class NifiHealthIndicatorTests {

    private final NifiClient client = mock(NifiClient.class, RETURNS_DEEP_STUBS);

    private final NifiHealthIndicator indicator = new NifiHealthIndicator(this.client);

    @Test
    void upWithFlowSummaryWhenNifiAnswers() {
        given(this.client.system().about()).willReturn(new NifiAbout("NiFi", "2.13.0", null, "UTC"));
        given(this.client.system().status()).willReturn(new FlowStatus(3, 12, 4096, 10, 2, 1, 0));

        Health health = this.indicator.health();

        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).containsEntry("version", "2.13.0")
            .containsEntry("activeThreads", 3)
            .containsEntry("flowFilesQueued", 12L)
            .containsEntry("bytesQueued", 4096L)
            .containsEntry("running", 10)
            .containsEntry("stopped", 2)
            .containsEntry("invalid", 1)
            .containsEntry("disabled", 0);
    }

    @Test
    void downWithReasonWhenNifiIsUnreachable() {
        given(this.client.system().about()).willThrow(
                new NifiConnectionException("https://nifi:8443/nifi-api", new ConnectException("Connection refused")));

        Health health = this.indicator.health();

        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        assertThat(health.getDetails().get("error")).asString()
            .contains("NifiConnectionException")
            .contains("the connection was refused");
    }
}
