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

import java.util.concurrent.atomic.AtomicInteger;

import io.github.lazarodevelop.engaidro.client.auth.NifiAuthentication;
import io.github.lazarodevelop.engaidro.client.exception.NifiAuthenticationException;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import static io.github.lazarodevelop.engaidro.client.MockNifi.fixture;
import static io.github.lazarodevelop.engaidro.client.MockNifi.url;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.ExpectedCount.twice;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withUnauthorizedRequest;

class AuthenticationTests {

    private static final String TOKEN_URL = url("/access/token");

    private static final String ABOUT_URL = url("/flow/about");

    @Test
    void noAuthenticationSendsNoAuthorizationHeader() {
        MockNifi nifi = MockNifi.create(NifiAuthentication.none());
        nifi.server.expect(requestTo(ABOUT_URL))
            .andExpect(headerDoesNotExist(HttpHeaders.AUTHORIZATION))
            .andRespond(withSuccess(fixture("flow-about.json"), MediaType.APPLICATION_JSON));

        nifi.client.system().about();

        nifi.server.verify();
    }

    @Test
    void bearerTokenIsSentOnEveryRequest() {
        MockNifi nifi = MockNifi.create(NifiAuthentication.bearer("static-token"));
        nifi.server.expect(twice(), requestTo(ABOUT_URL))
            .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer static-token"))
            .andRespond(withSuccess(fixture("flow-about.json"), MediaType.APPLICATION_JSON));

        nifi.client.system().about();
        nifi.client.system().about();

        nifi.server.verify();
    }

    @Test
    void bearerTokenSupplierIsAskedForEachRequest() {
        AtomicInteger calls = new AtomicInteger();
        MockNifi nifi = MockNifi.create(NifiAuthentication.bearer(() -> "token-" + calls.incrementAndGet()));
        nifi.server.expect(requestTo(ABOUT_URL))
            .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer token-1"))
            .andRespond(withSuccess(fixture("flow-about.json"), MediaType.APPLICATION_JSON));
        nifi.server.expect(requestTo(ABOUT_URL))
            .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer token-2"))
            .andRespond(withSuccess(fixture("flow-about.json"), MediaType.APPLICATION_JSON));

        nifi.client.system().about();
        nifi.client.system().about();

        nifi.server.verify();
    }

    @Test
    void singleUserFetchesTokenOnceAndReusesIt() {
        MockNifi nifi = MockNifi.create(NifiAuthentication.singleUser("admin", "s3cret-password"));
        nifi.server.expect(once(), requestTo(TOKEN_URL))
            .andExpect(method(HttpMethod.POST))
            .andExpect(headerDoesNotExist(HttpHeaders.AUTHORIZATION))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
            .andExpect(content().formDataContains(java.util.Map.of("username", "admin", "password", "s3cret-password")))
            .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.TEXT_PLAIN).body("jwt-1"));
        nifi.server.expect(twice(), requestTo(ABOUT_URL))
            .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer jwt-1"))
            .andRespond(withSuccess(fixture("flow-about.json"), MediaType.APPLICATION_JSON));

        nifi.client.system().about();
        nifi.client.system().about();

        nifi.server.verify();
    }

    @Test
    void singleUserRefreshesExpiredTokenAndRetriesOnce() {
        MockNifi nifi = MockNifi.create(NifiAuthentication.singleUser("admin", "s3cret-password"));
        nifi.server.expect(requestTo(TOKEN_URL))
            .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.TEXT_PLAIN).body("expired-jwt"));
        nifi.server.expect(requestTo(ABOUT_URL))
            .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer expired-jwt"))
            .andRespond(withUnauthorizedRequest());
        nifi.server.expect(requestTo(TOKEN_URL))
            .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.TEXT_PLAIN).body("fresh-jwt"));
        nifi.server.expect(requestTo(ABOUT_URL))
            .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer fresh-jwt"))
            .andRespond(withSuccess(fixture("flow-about.json"), MediaType.APPLICATION_JSON));

        assertThat(nifi.client.system().about().version()).isEqualTo("2.13.0");

        nifi.server.verify();
    }

    @Test
    void singleUserWithWrongPasswordFailsWithAuthenticationException() {
        MockNifi nifi = MockNifi.create(NifiAuthentication.singleUser("admin", "wrong-password"));
        // NiFi reports invalid credentials as 400, not 401
        nifi.server.expect(requestTo(TOKEN_URL))
            .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.TEXT_PLAIN)
                .body("The supplied username and password are not valid."));

        assertThatExceptionOfType(NifiAuthenticationException.class)
            .isThrownBy(() -> nifi.client.system().about())
            .withMessageContaining("Invalid username or password for user 'admin'")
            .satisfies((ex) -> assertThat(ex.getStatusCode()).isEqualTo(400));
    }

    @Test
    void credentialsAreNeverPrinted() {
        assertThat(NifiAuthentication.singleUser("admin", "s3cret-password").toString())
            .doesNotContain("s3cret-password");
        assertThat(NifiAuthentication.bearer("static-token").toString()).doesNotContain("static-token");
    }
}
