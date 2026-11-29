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

package io.github.lazarodevelop.engaidro.client.exception;

/**
 * Thrown when NiFi rejects a change because the component was modified concurrently.
 * <p>
 * NiFi uses optimistic locking: every change must carry the component's current revision. A stale
 * revision is reported as HTTP 400 with a "not the most up-to-date revision" message; other
 * conflicts as HTTP 409. Both map to this exception.
 */
public class NifiConflictException extends NifiApiException {

    public NifiConflictException(int statusCode, String method, String uri, String responseBody) {
        super(statusCode, method, uri, responseBody);
    }
}
