package uk.gov.companieshouse.overseasentitiesapi.configuration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.instrumentation.logback.appender.v1_0.OpenTelemetryAppender;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class OpenTelemetryAppenderInitializerTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withBean(OpenTelemetry.class, OpenTelemetry::noop)
            .withUserConfiguration(OpenTelemetryAppenderInitializer.class);

    @Test
    void installsAppenderWithProvidedOpenTelemetry() {
        OpenTelemetry openTelemetry = OpenTelemetry.noop();

        try (MockedStatic<OpenTelemetryAppender> appender = Mockito.mockStatic(OpenTelemetryAppender.class)) {
            new OpenTelemetryAppenderInitializer(openTelemetry).afterPropertiesSet();

            appender.verify(() -> OpenTelemetryAppender.install(openTelemetry));
        }
    }

    @Test
    void beanAbsentWhenOpenTelemetryDisabledByDefault() {
        contextRunner.run(context -> assertEquals(0,
                context.getBeanNamesForType(OpenTelemetryAppenderInitializer.class).length));
    }

    @Test
    void beanPresentWhenOpenTelemetryEnabled() {
        try (MockedStatic<OpenTelemetryAppender> ignored = Mockito.mockStatic(OpenTelemetryAppender.class)) {
            contextRunner.withPropertyValues("management.opentelemetry.enabled=true")
                    .run(context -> assertSame(OpenTelemetryAppenderInitializer.class,
                            context.getBean(OpenTelemetryAppenderInitializer.class).getClass()));
        }
    }
}
