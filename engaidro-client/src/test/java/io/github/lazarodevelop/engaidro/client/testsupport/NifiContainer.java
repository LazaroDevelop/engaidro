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

package io.github.lazarodevelop.engaidro.client.testsupport;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

import com.github.dockerjava.api.model.ExposedPort;
import com.github.dockerjava.api.model.PortBinding;
import com.github.dockerjava.api.model.Ports;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

/**
 * A real Apache NiFi in Docker for integration tests. Shared with other modules through the
 * {@code engaidro-client} test-jar.
 * <p>
 * NiFi rejects requests whose {@code Host} header (including the port) is not listed in
 * {@code nifi.web.proxy.host}. A random Testcontainers port is only known after start, so free host ports are
 * picked up front and bound explicitly: one listed in {@code nifi.web.proxy.host}, and one deliberately not
 * listed, to reproduce NiFi's "421 Invalid Port Requested".
 */
public final class NifiContainer extends GenericContainer<NifiContainer> {

    public static final String IMAGE = "apache/nifi:2.13.0";

    private static final int HTTPS_PORT = 8443;

    private final int hostPort;

    private final int unlistedHostPort;

    private final String username = "admin";

    private final String password = "it-" + UUID.randomUUID();

    public NifiContainer() {
        super(IMAGE);
        this.hostPort = freePort();
        this.unlistedHostPort = freePort();
        withEnv("SINGLE_USER_CREDENTIALS_USERNAME", this.username);
        withEnv("SINGLE_USER_CREDENTIALS_PASSWORD", this.password);
        withEnv("NIFI_WEB_HTTPS_HOST", "0.0.0.0");
        withEnv("NIFI_WEB_HTTPS_PORT", String.valueOf(HTTPS_PORT));
        withEnv("NIFI_WEB_PROXY_HOST", "localhost:" + this.hostPort);
        withEnv("NIFI_JVM_HEAP_INIT", "512m");
        withEnv("NIFI_JVM_HEAP_MAX", "1g");
        withCreateContainerCmdModifier((cmd) -> cmd.getHostConfig()
            .withPortBindings(new PortBinding(Ports.Binding.bindPort(this.hostPort), ExposedPort.tcp(HTTPS_PORT)),
                    new PortBinding(Ports.Binding.bindPort(this.unlistedHostPort), ExposedPort.tcp(HTTPS_PORT))));
        waitingFor(Wait.forLogMessage(".*Started Server on https.*", 1).withStartupTimeout(Duration.ofMinutes(4)));
    }

    /**
     * Base URL of the REST API through the port NiFi accepts.
     */
    public String baseUrl() {
        return "https://localhost:" + this.hostPort + "/nifi-api";
    }

    /**
     * Base URL through a port that reaches NiFi but is not listed in {@code nifi.web.proxy.host}.
     */
    public String unlistedPortBaseUrl() {
        return "https://localhost:" + this.unlistedHostPort + "/nifi-api";
    }

    public String username() {
        return this.username;
    }

    public String password() {
        return this.password;
    }

    /**
     * Returns NiFi's self-signed server certificate in PEM format, ready for a Spring Boot SSL bundle
     * ({@code spring.ssl.bundle.pem.<name>.truststore.certificate}).
     */
    public String certificatePem() {
        try (SSLSocket socket = (SSLSocket) trustAllSslContext().getSocketFactory().createSocket("localhost",
                this.hostPort)) {
            socket.startHandshake();
            Certificate certificate = socket.getSession().getPeerCertificates()[0];
            String base64 = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(certificate.getEncoded());
            return "-----BEGIN CERTIFICATE-----\n" + base64 + "\n-----END CERTIFICATE-----\n";
        }
        catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /**
     * TEST ONLY: trusts any certificate, because NiFi generates a self-signed one at startup. Never use this
     * outside tests.
     */
    public static SSLContext trustAllSslContext() {
        try {
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(null, new TrustManager[] { new TrustAllManager() }, null);
            return context;
        }
        catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /**
     * Calls the NiFi REST API directly, to create test fixtures the client itself cannot create.
     */
    public String rawPost(String path, String json) {
        try (HttpClient http = HttpClient.newBuilder().sslContext(trustAllSslContext()).build()) {
            HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .header("Authorization", "Bearer " + accessToken(http))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                throw new IllegalStateException("POST " + path + " failed: " + response.statusCode() + " "
                        + response.body());
            }
            return response.body();
        }
        catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ex);
        }
    }

    private String accessToken(HttpClient http) throws IOException, InterruptedException {
        String form = "username=" + URLEncoder.encode(this.username, StandardCharsets.UTF_8) + "&password="
                + URLEncoder.encode(this.password, StandardCharsets.UTF_8);
        return http.send(HttpRequest.newBuilder(URI.create(baseUrl() + "/access/token"))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(form))
            .build(), HttpResponse.BodyHandlers.ofString()).body();
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
        catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private static final class TrustAllManager implements X509TrustManager {

        @Override
        public void checkClientTrusted(X509Certificate[] chain, String authType) {
        }

        @Override
        public void checkServerTrusted(X509Certificate[] chain, String authType) {
        }

        @Override
        public X509Certificate[] getAcceptedIssuers() {
            return new X509Certificate[0];
        }
    }
}
