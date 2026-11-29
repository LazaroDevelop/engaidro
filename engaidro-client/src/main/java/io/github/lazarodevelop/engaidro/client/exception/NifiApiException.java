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

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Thrown when NiFi answered, but with an HTTP error status.
 * <p>
 * NiFi returns error details as plain text, or as an HTML page when its web server rejects the request before
 * it reaches the API. The raw body is kept in {@link #getResponseBody()}; {@link #getReason()} gives a short
 * version.
 */
public class NifiApiException extends NifiClientException {

    private static final int MAX_BODY_IN_MESSAGE = 500;

    private static final Pattern HTML_TITLE = Pattern.compile("<title>(.*?)</title>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    private final int statusCode;

    private final String method;

    private final String uri;

    private final String responseBody;

    public NifiApiException(int statusCode, String method, String uri, String responseBody) {
        super(buildMessage(statusCode, method, uri, responseBody));
        this.statusCode = statusCode;
        this.method = method;
        this.uri = uri;
        this.responseBody = responseBody;
    }

    /**
     * Returns the HTTP status code NiFi responded with.
     */
    public int getStatusCode() {
        return this.statusCode;
    }

    /**
     * Returns the HTTP method of the failed request.
     */
    public String getMethod() {
        return this.method;
    }

    /**
     * Returns the URI of the failed request.
     */
    public String getUri() {
        return this.uri;
    }

    /**
     * Returns the response body as sent by NiFi, or an empty string.
     */
    public String getResponseBody() {
        return this.responseBody;
    }

    /**
     * Returns a one-line explanation of the error: the plain-text body, or the title of an HTML error page (which
     * NiFi's web server produces for rejected host names and ports).
     */
    public String getReason() {
        return reasonOf(this.responseBody);
    }

    private static String buildMessage(int statusCode, String method, String uri, String body) {
        return "Apache NiFi returned HTTP " + statusCode + " for " + method + " " + uri + ": " + reasonOf(body);
    }

    private static String reasonOf(String body) {
        String stripped = body.strip();
        if (stripped.isEmpty()) {
            return "(no details)";
        }
        Matcher title = HTML_TITLE.matcher(stripped);
        return title.find() ? title.group(1).strip() : abbreviate(stripped);
    }

    private static String abbreviate(String text) {
        return (text.length() <= MAX_BODY_IN_MESSAGE) ? text : text.substring(0, MAX_BODY_IN_MESSAGE) + "...";
    }
}
