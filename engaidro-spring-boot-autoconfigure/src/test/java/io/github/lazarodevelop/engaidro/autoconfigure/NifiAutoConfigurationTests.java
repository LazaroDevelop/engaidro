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

package io.github.lazarodevelop.engaidro.autoconfigure;

import io.github.lazarodevelop.engaidro.client.NifiClient;
import io.github.lazarodevelop.engaidro.client.auth.BearerTokenAuthentication;
import io.github.lazarodevelop.engaidro.client.auth.NifiAuthentication;
import io.github.lazarodevelop.engaidro.client.auth.SingleUserAuthentication;
import org.junit.jupiter.api.Test;

import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.source.InvalidConfigurationPropertyValueException;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration;
import org.springframework.boot.ssl.DefaultSslBundleRegistry;
import org.springframework.boot.ssl.NoSuchSslBundleException;
import org.springframework.boot.ssl.SslBundle;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * Conditions and back-off behavior of {@link NifiAutoConfiguration}.
 * <p>
 * {@link AutoConfigurations#of} registers the class the same way Spring Boot does after reading
 * {@code AutoConfiguration.imports}: after user configuration, honoring its ordering annotations.
 */
class NifiAutoConfigurationTests {

    private static final String BASE_URL = "engaidro.base-url=https://nifi.example.test:8443";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(NifiAutoConfiguration.class));

    @Test
    void createsClientFromProperties() {
        this.runner.withPropertyValues(BASE_URL).run((context) -> {
            assertThat(context).hasSingleBean(NifiClient.class);
            assertThat(context).hasSingleBean(PropertiesNifiConnectionDetails.class);
            assertThat(context.getBean(NifiClient.class))
                .hasToString("NifiClient[https://nifi.example.test:8443/nifi-api]");
        });
    }

    @Test
    void missingBaseUrlFailsWithActionableMessage() {
        this.runner.run((context) -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).rootCause()
                .isInstanceOf(InvalidConfigurationPropertyValueException.class)
                .hasMessageContaining("engaidro.base-url");
        });
    }

    @Test
    void canBeDisabled() {
        this.runner.withPropertyValues("engaidro.enabled=false")
            .run((context) -> assertThat(context).hasNotFailed()
                .doesNotHaveBean(NifiClient.class)
                .doesNotHaveBean(NifiConnectionDetails.class)
                .doesNotHaveBean(EngaidroProperties.class));
    }

    @Test
    void backsOffWhenClientClassIsMissing() {
        // Simulates an application that has the autoconfigure jar but not engaidro-client
        this.runner.withPropertyValues(BASE_URL)
            .withClassLoader(new FilteredClassLoader(NifiClient.class))
            .run((context) -> assertThat(context).doesNotHaveBean(NifiClient.class));
    }

    @Test
    void backsOffWhenApplicationDefinesItsOwnClient() {
        this.runner.withUserConfiguration(CustomClientConfiguration.class).withPropertyValues(BASE_URL).run((context) -> {
            assertThat(context).hasSingleBean(NifiClient.class);
            assertThat(context.getBean(NifiClient.class)).isSameAs(CustomClientConfiguration.CLIENT);
        });
    }

    @Test
    void customConnectionDetailsReplaceProperties() {
        // No engaidro.base-url needed: the bean supplies it, as a Testcontainers service connection would
        this.runner.withUserConfiguration(CustomConnectionDetailsConfiguration.class).run((context) -> {
            assertThat(context).hasNotFailed().doesNotHaveBean(PropertiesNifiConnectionDetails.class);
            assertThat(context.getBean(NifiClient.class)).hasToString("NifiClient[https://from-bean:9443/nifi-api]");
        });
    }

    @Test
    void mapsSingleUserCredentials() {
        this.runner
            .withPropertyValues(BASE_URL, "engaidro.auth.type=single-user", "engaidro.auth.username=admin",
                    "engaidro.auth.password=secret-password")
            .run((context) -> assertThat(context.getBean(NifiConnectionDetails.class).getAuthentication())
                .isEqualTo(new SingleUserAuthentication("admin", "secret-password")));
    }

    @Test
    void mapsBearerToken() {
        this.runner.withPropertyValues(BASE_URL, "engaidro.auth.type=bearer", "engaidro.auth.token=abc")
            .run((context) -> assertThat(context.getBean(NifiConnectionDetails.class).getAuthentication())
                .isInstanceOfSatisfying(BearerTokenAuthentication.class,
                        (bearer) -> assertThat(bearer.tokenSupplier().get()).isEqualTo("abc")));
    }

    @Test
    void usesNamedSslBundle() {
        this.runner.withUserConfiguration(SslBundlesConfiguration.class)
            .withPropertyValues(BASE_URL, "engaidro.ssl.bundle=nifi")
            .run((context) -> {
                assertThat(context).hasNotFailed();
                assertThat(context.getBean(NifiConnectionDetails.class).getSslBundle()).isNotNull();
            });
    }

    @Test
    void unknownSslBundleFailsStartup() {
        this.runner.withUserConfiguration(SslBundlesConfiguration.class)
            .withPropertyValues(BASE_URL, "engaidro.ssl.bundle=missing")
            .run((context) -> assertThat(context.getStartupFailure()).rootCause()
                .isInstanceOf(NoSuchSslBundleException.class));
    }

    @Test
    void appliesCustomizersAndReusesBootRestClientBuilder() {
        this.runner.withConfiguration(AutoConfigurations.of(RestClientAutoConfiguration.class))
            .withUserConfiguration(MockServerCustomizerConfiguration.class)
            .withPropertyValues(BASE_URL, "spring.application.name=orders")
            .run((context) -> {
                MockRestServiceServer server = MockServerCustomizerConfiguration.server;
                server.expect(requestTo("https://nifi.example.test:8443/nifi-api/flow/about"))
                    .andExpect(header("X-Customized", "yes"))
                    .andExpect(header("X-From-Boot", "yes"))
                    .andRespond(withSuccess("{\"about\":{\"title\":\"NiFi\",\"version\":\"2.13.0\"}}",
                            MediaType.APPLICATION_JSON));

                assertThat(context.getBean(NifiClient.class).system().about().version()).isEqualTo("2.13.0");
                server.verify();
            });
    }

    @Configuration(proxyBeanMethods = false)
    static class CustomClientConfiguration {

        static final NifiClient CLIENT = NifiClient.builder("https://custom:8443").build();

        @Bean
        NifiClient myNifiClient() {
            return CLIENT;
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class CustomConnectionDetailsConfiguration {

        @Bean
        NifiConnectionDetails nifiConnectionDetails() {
            return new NifiConnectionDetails() {

                @Override
                public String getBaseUrl() {
                    return "https://from-bean:9443";
                }

                @Override
                public NifiAuthentication getAuthentication() {
                    return NifiAuthentication.bearer("from-bean");
                }
            };
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class SslBundlesConfiguration {

        @Bean
        SslBundles sslBundles() {
            return new DefaultSslBundleRegistry("nifi", SslBundle.systemDefault());
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class MockServerCustomizerConfiguration {

        static MockRestServiceServer server;

        @Bean
        NifiClientBuilderCustomizer mockServerCustomizer() {
            return (builder) -> builder.customize((rest) -> {
                rest.defaultHeader("X-Customized", "yes");
                server = MockRestServiceServer.bindTo(rest).build();
            });
        }

        @Bean
        RestClientCustomizer bootCustomizer() {
            // Applied by Spring Boot to its own RestClient.Builder; the header proves EngAidro started from it
            return (rest) -> rest.defaultHeader("X-From-Boot", "yes");
        }
    }
}
