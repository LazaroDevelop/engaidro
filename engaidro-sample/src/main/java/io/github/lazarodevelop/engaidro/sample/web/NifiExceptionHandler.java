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

package io.github.lazarodevelop.engaidro.sample.web;

import io.github.lazarodevelop.engaidro.client.exception.NifiApiException;
import io.github.lazarodevelop.engaidro.client.exception.NifiAuthenticationException;
import io.github.lazarodevelop.engaidro.client.exception.NifiConflictException;
import io.github.lazarodevelop.engaidro.client.exception.NifiConnectionException;
import io.github.lazarodevelop.engaidro.client.exception.NifiNotFoundException;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Translates EngAidro client exceptions into RFC 9457 problem responses.
 * <p>
 * Failures that are NiFi's or this application's fault (NiFi down, our credentials rejected) are reported as
 * 502/503, not as errors of the caller.
 */
@RestControllerAdvice
class NifiExceptionHandler {

    @ExceptionHandler
    ProblemDetail notFound(NifiNotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, "NiFi component not found", ex.getReason());
    }

    @ExceptionHandler
    ProblemDetail conflict(NifiConflictException ex) {
        return problem(HttpStatus.CONFLICT, "NiFi component was modified concurrently", ex.getReason());
    }

    @ExceptionHandler
    ProblemDetail unavailable(NifiConnectionException ex) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "NiFi is unavailable", ex.getMessage());
    }

    @ExceptionHandler
    ProblemDetail rejected(NifiAuthenticationException ex) {
        return problem(HttpStatus.BAD_GATEWAY, "NiFi rejected this application's credentials", ex.getReason());
    }

    @ExceptionHandler
    ProblemDetail failed(NifiApiException ex) {
        return problem(HttpStatus.BAD_GATEWAY, "NiFi request failed", ex.getReason());
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }
}
