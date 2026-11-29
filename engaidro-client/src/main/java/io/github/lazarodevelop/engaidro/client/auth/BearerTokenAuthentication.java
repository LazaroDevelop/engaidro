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

package io.github.lazarodevelop.engaidro.client.auth;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Sends {@code Authorization: Bearer <token>} on every request.
 *
 * @param tokenSupplier supplies the token for each request
 */
public record BearerTokenAuthentication(Supplier<String> tokenSupplier) implements NifiAuthentication {

    public BearerTokenAuthentication {
        Objects.requireNonNull(tokenSupplier, "tokenSupplier must not be null");
    }

    static BearerTokenAuthentication of(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("token must not be blank");
        }
        return new BearerTokenAuthentication(() -> token);
    }

    @Override
    public String toString() {
        return "BearerTokenAuthentication[token=******]";
    }
}
