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

package io.github.lazarodevelop.engaidro.autoconfigure;

import java.io.IOException;
import java.net.ServerSocket;

import io.github.lazarodevelop.engaidro.client.exception.NifiConnectionException;
import org.junit.jupiter.api.Test;

import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class NifiStartupVerifierTests {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(NifiAutoConfiguration.class));

    @Test
    void notRegisteredByDefault() {
        this.runner.withPropertyValues("engaidro.base-url=https://nifi.example.test:8443")
            .run((context) -> assertThat(context).hasNotFailed().doesNotHaveBean(NifiStartupVerifier.class));
    }

    @Test
    void failsStartupWhenNifiIsUnreachable() throws IOException {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }
        this.runner
            .withPropertyValues("engaidro.base-url=http://localhost:" + closedPort,
                    "engaidro.startup.verify-connection=true", "engaidro.connect-timeout=2s")
            .run((context) -> {
                assertThat(context).hasFailed();
                assertThat(context.getStartupFailure()).isInstanceOf(NifiConnectionException.class)
                    .hasMessageContaining("http://localhost:" + closedPort + "/nifi-api");
            });
    }
}
