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

package io.github.lazarodevelop.engaidro.client.internal;

import java.util.function.Supplier;

import io.github.lazarodevelop.engaidro.client.exception.NifiClientException;

/**
 * Token source for {@link io.github.lazarodevelop.engaidro.client.auth.BearerTokenAuthentication}: asks the
 * user-supplied {@link Supplier} for every request and never retries.
 */
final class StaticTokenSource implements TokenSource {

    private final Supplier<String> supplier;

    StaticTokenSource(Supplier<String> supplier) {
        this.supplier = supplier;
    }

    @Override
    public String token() {
        String token = this.supplier.get();
        if (token == null || token.isBlank()) {
            throw new NifiClientException("The bearer token supplier returned no token");
        }
        return token;
    }

    @Override
    public boolean invalidate(String rejectedToken) {
        return false;
    }
}
