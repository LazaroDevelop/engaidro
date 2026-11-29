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

import io.github.lazarodevelop.engaidro.client.NifiClient;
import io.github.lazarodevelop.engaidro.client.model.FlowStatus;
import io.github.lazarodevelop.engaidro.client.model.NifiAbout;

import org.springframework.boot.health.contributor.AbstractHealthIndicator;
import org.springframework.boot.health.contributor.Health;

/**
 * Reports whether Apache NiFi can be reached and accepts the configured credentials, with a summary of the
 * flow.
 * <p>
 * The indicator is {@code UP} whenever NiFi answers: invalid or stopped components are reported as details, not
 * as a failure, because they describe the flow rather than the connection. Any client failure (unreachable,
 * rejected credentials, untrusted certificate) makes it {@code DOWN}, with the reason in the {@code error}
 * detail.
 */
public class NifiHealthIndicator extends AbstractHealthIndicator {

    private final NifiClient client;

    public NifiHealthIndicator(NifiClient client) {
        super("Apache NiFi health check failed");
        this.client = client;
    }

    @Override
    protected void doHealthCheck(Health.Builder builder) {
        NifiAbout about = this.client.system().about();
        FlowStatus status = this.client.system().status();
        builder.up()
            .withDetail("version", about.version())
            .withDetail("activeThreads", status.activeThreadCount())
            .withDetail("flowFilesQueued", status.flowFilesQueued())
            .withDetail("bytesQueued", status.bytesQueued())
            .withDetail("running", status.runningCount())
            .withDetail("stopped", status.stoppedCount())
            .withDetail("invalid", status.invalidCount())
            .withDetail("disabled", status.disabledCount());
    }
}
