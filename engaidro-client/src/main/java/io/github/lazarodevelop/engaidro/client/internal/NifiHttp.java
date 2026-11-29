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

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.function.Supplier;

import io.github.lazarodevelop.engaidro.client.exception.NifiApiException;
import io.github.lazarodevelop.engaidro.client.exception.NifiAuthenticationException;
import io.github.lazarodevelop.engaidro.client.exception.NifiClientException;
import io.github.lazarodevelop.engaidro.client.exception.NifiConflictException;
import io.github.lazarodevelop.engaidro.client.exception.NifiConnectionException;
import io.github.lazarodevelop.engaidro.client.exception.NifiNotFoundException;
import org.jspecify.annotations.Nullable;

import org.springframework.http.HttpRequest;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Thin layer over {@link RestClient} that turns every failure into a {@link NifiClientException}.
 */
final class NifiHttp {

    /**
     * NiFi reports a stale revision as HTTP 400 with this text instead of HTTP 409.
     */
    private static final String STALE_REVISION_MARKER = "is not the most up-to-date revision";

    private final RestClient restClient;

    private final String baseUrl;

    NifiHttp(RestClient restClient, String baseUrl) {
        this.restClient = restClient;
        this.baseUrl = baseUrl;
    }

    <T> T get(Class<T> responseType, String uriTemplate, Object... uriVariables) {
        return call("GET", uriTemplate,
                () -> this.restClient.get().uri(uriTemplate, uriVariables).retrieve().body(responseType));
    }

    <T> T put(Object body, Class<T> responseType, String uriTemplate, Object... uriVariables) {
        return call("PUT", uriTemplate, () -> this.restClient.put()
            .uri(uriTemplate, uriVariables)
            .contentType(MediaType.APPLICATION_JSON)
            .body(body)
            .retrieve()
            .body(responseType));
    }

    String postForm(MultiValueMap<String, String> form, String uriTemplate) {
        return call("POST", uriTemplate, () -> this.restClient.post()
            .uri(uriTemplate)
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(form)
            .retrieve()
            .body(String.class));
    }

    private <T> T call(String method, String uriTemplate, Supplier<@Nullable T> request) {
        T result;
        try {
            result = request.get();
        }
        catch (NifiClientException ex) {
            throw ex;
        }
        catch (ResourceAccessException ex) {
            throw new NifiConnectionException(this.baseUrl, ex);
        }
        catch (RestClientException ex) {
            throw new NifiClientException("Unexpected response from Apache NiFi for " + method + " " + uriTemplate
                    + ": " + ex.getMessage(), ex);
        }
        if (result == null) {
            throw new NifiClientException("Apache NiFi returned an empty response for " + method + " " + uriTemplate);
        }
        return result;
    }

    /**
     * Status handler registered on the {@link RestClient}: maps every HTTP error to a typed exception.
     */
    static void throwApiException(HttpRequest request, ClientHttpResponse response) throws IOException {
        int status = response.getStatusCode().value();
        String method = request.getMethod().name();
        String uri = request.getURI().toString();
        String body = readBody(response);
        if (status == 401 || status == 403) {
            throw new NifiAuthenticationException(status, method, uri, body);
        }
        if (status == 404) {
            throw new NifiNotFoundException(status, method, uri, body);
        }
        if (status == 409 || (status == 400 && body.contains(STALE_REVISION_MARKER))) {
            throw new NifiConflictException(status, method, uri, body);
        }
        throw new NifiApiException(status, method, uri, body);
    }

    private static String readBody(ClientHttpResponse response) {
        try {
            MediaType contentType = response.getHeaders().getContentType();
            Charset charset = (contentType != null && contentType.getCharset() != null) ? contentType.getCharset()
                    : StandardCharsets.UTF_8;
            return StreamUtils.copyToString(response.getBody(), charset);
        }
        catch (IOException ex) {
            return "";
        }
    }
}
