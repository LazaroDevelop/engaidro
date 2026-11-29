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

package io.github.lazarodevelop.engaidro.autoconfigure.diagnostics;

import java.util.List;
import java.util.Objects;

import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.boot.diagnostics.FailureAnalysis;
import org.springframework.boot.diagnostics.FailureAnalyzer;
import org.springframework.core.env.Environment;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.support.SpringFactoriesLoader;
import org.springframework.core.io.support.SpringFactoriesLoader.ArgumentResolver;
import org.springframework.core.io.support.SpringFactoriesLoader.FailureHandler;

/**
 * Test helper: loads every {@link FailureAnalyzer} registered in {@code META-INF/spring.factories} and applies
 * them the way Spring Boot does when an application fails to start.
 */
public final class RegisteredFailureAnalyzers {

    private RegisteredFailureAnalyzers() {
    }

    /**
     * Returns the registered analyzers. Like Spring Boot, analyzers that cannot be created (for example because an
     * optional library is missing) are skipped, and the bean factory and environment are offered as constructor
     * arguments.
     */
    public static List<FailureAnalyzer> all() {
        ArgumentResolver arguments = ArgumentResolver.of(BeanFactory.class, new DefaultListableBeanFactory())
            .and(Environment.class, new StandardEnvironment());
        FailureHandler skipUnavailable = (factoryType, factoryImplementationName, failure) -> {
        };
        return SpringFactoriesLoader.forDefaultResourceLocation()
            .load(FailureAnalyzer.class, arguments, skipUnavailable);
    }

    /**
     * Returns the analysis of the first analyzer that explains the failure.
     *
     * @throws AssertionError if no analyzer explains it
     */
    public static FailureAnalysis analyze(Throwable failure) {
        Objects.requireNonNull(failure, "failure must not be null");
        return all().stream()
            .map((analyzer) -> analyzer.analyze(failure))
            .filter(Objects::nonNull)
            .findFirst()
            .orElseThrow(() -> new AssertionError("No failure analyzer explained: " + failure));
    }
}
