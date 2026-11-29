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

/**
 * NiFi single-user credentials, exchanged for an access token at {@code POST /access/token}.
 *
 * @param username the NiFi username
 * @param password the NiFi password; never printed by {@link #toString()}
 */
public record SingleUserAuthentication(String username, String password) implements NifiAuthentication {

    public SingleUserAuthentication {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("username must not be blank");
        }
        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("password must not be empty");
        }
    }

    @Override
    public String toString() {
        return "SingleUserAuthentication[username=" + this.username + ", password=******]";
    }
}
