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

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

import io.github.lazarodevelop.engaidro.client.auth.NifiAuthentication;

import org.springframework.core.io.ClassPathResource;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.util.StreamUtils;

/**
 * Test helper: a {@link NifiClient} wired to a {@link MockRestServiceServer}, which fakes NiFi at the HTTP level.
 */
final class MockNifi {

    static final String BASE_URL = "https://nifi.example.test:8443/nifi-api";

    static final String CLIENT_ID = "engaidro-test-client";

    final NifiClient client;

    final MockRestServiceServer server;

    private MockNifi(NifiClient client, MockRestServiceServer server) {
        this.client = client;
        this.server = server;
    }

    static MockNifi create() {
        return create(NifiAuthentication.none());
    }

    static MockNifi create(NifiAuthentication authentication) {
        return create(authentication, (builder) -> {
        });
    }

    static MockNifi create(NifiAuthentication authentication, Consumer<NifiClientBuilder> configurer) {
        MockRestServiceServer[] server = new MockRestServiceServer[1];
        NifiClientBuilder builder = NifiClient.builder(BASE_URL).authentication(authentication).clientId(CLIENT_ID);
        configurer.accept(builder);
        // The customizer runs after the transport is set, so the mock replaces the real HTTP client
        NifiClient client = builder.customize((restClient) -> server[0] = MockRestServiceServer.bindTo(restClient).build())
            .build();
        return new MockNifi(client, server[0]);
    }

    static String url(String path) {
        return BASE_URL + path;
    }

    static String fixture(String name) {
        try {
            return StreamUtils.copyToString(new ClassPathResource("fixtures/" + name).getInputStream(),
                    StandardCharsets.UTF_8);
        }
        catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
