package uk.gov.companieshouse.overseasentitiesapi.interceptor;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.HandlerMapping;
import uk.gov.companieshouse.overseasentitiesapi.utils.ApiLogger;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static uk.gov.companieshouse.overseasentitiesapi.utils.Constants.ERIC_REQUEST_ID_KEY;

class LoggingInterceptorTest {

    private final LoggingInterceptor interceptor = new LoggingInterceptor();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final Object handler = new Object();
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        request = spy(new MockHttpServletRequest("GET", "/healthcheck"));
        request.addHeader(ERIC_REQUEST_ID_KEY, "request-id");
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/healthcheck");
    }

    @Test
    void logsDurationAndStatusWithoutAccessingSession() {
        response.setStatus(204);

        try (MockedStatic<ApiLogger> logger = mockStatic(ApiLogger.class)) {
            assertTrue(interceptor.preHandle(request, response, handler));
            interceptor.afterCompletion(request, response, handler, null);

            logger.verify(() -> ApiLogger.infoContext(
                    "request-id", "Start of request. Method: GET Path: /healthcheck", null));
            logger.verify(() -> ApiLogger.infoContext(eq("request-id"), argThat(message -> message.matches(
                    "End of request\\. Method: GET Path: /healthcheck Duration: \\d+ms Status: 204")), isNull()));
            logger.verifyNoMoreInteractions();
        }
        verify(request, never()).getSession();
        verify(request, never()).getSession(true);
        assertNull(request.getSession(false));
    }

    @Test
    void logsUnavailableDurationWhenStartTimeIsMissing() {
        try (MockedStatic<ApiLogger> logger = mockStatic(ApiLogger.class)) {
            interceptor.afterCompletion(request, response, handler, null);

            logger.verify(() -> ApiLogger.infoContext("request-id",
                    "End of request. Method: GET Path: /healthcheck Duration: unavailable Status: 200", null));
            logger.verifyNoMoreInteractions();
        }
        assertNull(request.getSession(false));
    }

    @Test
    void logsFailureTypeWithoutExceptionDetailsWhenStartTimeIsMissing() {
        Exception exception = new IllegalStateException("Sensitive exception details");
        response.setStatus(500);

        try (MockedStatic<ApiLogger> logger = mockStatic(ApiLogger.class)) {
            interceptor.afterCompletion(request, response, handler, exception);

            logger.verify(() -> ApiLogger.infoContext("request-id",
                    "End of request. Method: GET Path: /healthcheck Duration: unavailable Status: 500", null));
            logger.verify(() -> ApiLogger.errorContext("request-id",
                    "End of request. Method: GET Path: /healthcheck Duration: unavailable Status: 500",
                    null, Map.of("error", IllegalStateException.class.getName())));
            logger.verifyNoMoreInteractions();
        }
    }

}
