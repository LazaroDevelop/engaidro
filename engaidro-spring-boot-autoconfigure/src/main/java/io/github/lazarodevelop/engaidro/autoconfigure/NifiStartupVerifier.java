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

import io.github.lazarodevelop.engaidro.client.NifiClient;
import io.github.lazarodevelop.engaidro.client.model.NifiAbout;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.springframework.beans.factory.SmartInitializingSingleton;

/**
 * Calls NiFi once all singletons exist and fails application startup if it cannot be reached or rejects the
 * credentials. Enabled with {@code engaidro.startup.verify-connection=true}.
 * <p>
 * The client exception propagates unchanged, so EngAidro's failure analyzers can explain it.
 */
final class NifiStartupVerifier implements SmartInitializingSingleton {

    private static final Log logger = LogFactory.getLog(NifiStartupVerifier.class);

    private final NifiClient client;

    NifiStartupVerifier(NifiClient client) {
        this.client = client;
    }

    @Override
    public void afterSingletonsInstantiated() {
        NifiAbout about = this.client.system().about();
        logger.info("Connected to Apache " + about.title() + " " + about.version() + " (" + this.client + ")");
    }
}
