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
import io.github.lazarodevelop.engaidro.client.NifiClientBuilder;
import org.jspecify.annotations.Nullable;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.ssl.SslAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.ssl.SslBundle;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

/**
 * Auto-configuration for an injectable {@link NifiClient}.
 * <p>
 * Active when the EngAidro client and Spring's {@link RestClient} are on the classpath and
 * {@code engaidro.enabled} is not {@code false}. Every bean backs off when the application defines its own.
 * <p>
 * Runs after Spring Boot's SSL and RestClient auto-configurations, so it can reuse the SSL bundles and the
 * pre-configured {@link RestClient.Builder} (with observability) when they exist.
 */
@AutoConfiguration(after = SslAutoConfiguration.class,
        afterName = "org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration")
@ConditionalOnClass({ NifiClient.class, RestClient.class })
@ConditionalOnBooleanProperty(name = "engaidro.enabled", matchIfMissing = true)
@EnableConfigurationProperties(EngaidroProperties.class)
public final class NifiAutoConfiguration {

    private static final String CLIENT_ID_PREFIX = "engaidro-";

    @Bean
    @ConditionalOnMissingBean(NifiConnectionDetails.class)
    PropertiesNifiConnectionDetails nifiConnectionDetails(EngaidroProperties properties,
            ObjectProvider<SslBundles> sslBundles) {
        return new PropertiesNifiConnectionDetails(properties, sslBundles.getIfAvailable());
    }

    @Bean
    @ConditionalOnMissingBean
    NifiClient nifiClient(NifiConnectionDetails connectionDetails, EngaidroProperties properties,
            Environment environment, ObjectProvider<RestClient.Builder> restClientBuilder,
            ObjectProvider<NifiClientBuilderCustomizer> customizers) {
        NifiClientBuilder builder = NifiClient.builder(connectionDetails.getBaseUrl())
            .authentication(connectionDetails.getAuthentication())
            .connectTimeout(properties.getConnectTimeout())
            .readTimeout(properties.getReadTimeout());
        SslBundle sslBundle = connectionDetails.getSslBundle();
        if (sslBundle != null) {
            builder.sslContext(sslBundle.createSslContext());
        }
        String clientId = clientId(properties, environment);
        if (clientId != null) {
            builder.clientId(clientId);
        }
        restClientBuilder.ifAvailable(builder::restClientBuilder);
        customizers.orderedStream().forEach((customizer) -> customizer.customize(builder));
        return builder.build();
    }

    @Bean
    @ConditionalOnBooleanProperty("engaidro.startup.verify-connection")
    NifiStartupVerifier nifiStartupVerifier(NifiClient nifiClient) {
        return new NifiStartupVerifier(nifiClient);
    }

    private static @Nullable String clientId(EngaidroProperties properties, Environment environment) {
        if (StringUtils.hasText(properties.getClientId())) {
            return properties.getClientId();
        }
        String applicationName = environment.getProperty("spring.application.name");
        return StringUtils.hasText(applicationName) ? CLIENT_ID_PREFIX + applicationName : null;
    }
}
