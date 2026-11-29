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

package io.github.lazarodevelop.engaidro.client.model;

/**
 * Overall status of the NiFi flow controller ({@code GET /flow/status}).
 *
 * @param activeThreadCount threads currently running component tasks
 * @param flowFilesQueued FlowFiles waiting in all connections
 * @param bytesQueued bytes waiting in all connections
 * @param runningCount components in the running state
 * @param stoppedCount components in the stopped state
 * @param invalidCount components that cannot run because their configuration is invalid
 * @param disabledCount components that are disabled
 */
public record FlowStatus(int activeThreadCount, long flowFilesQueued, long bytesQueued, int runningCount,
        int stoppedCount, int invalidCount, int disabledCount) {
}
