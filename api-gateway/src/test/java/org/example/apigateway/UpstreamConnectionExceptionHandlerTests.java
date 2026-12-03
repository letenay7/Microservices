package org.example.apigateway;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.test.StepVerifier;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketException;
import java.net.SocketTimeoutException;

import static org.assertj.core.api.Assertions.assertThat;

class UpstreamConnectionExceptionHandlerTests {

    private final UpstreamConnectionExceptionHandler exceptionHandler = new UpstreamConnectionExceptionHandler();

    @Test
    void connectionRefusedShouldReturnBadGateway() {
        assertMapsToBadGateway(new RuntimeException(new ConnectException("Connection refused")));
    }

    @Test
    void connectionResetShouldReturnBadGateway() {
        assertMapsToBadGateway(new RuntimeException(new SocketException("Connection reset")));
    }

    @Test
    void genericIoExceptionShouldReturnBadGateway() {
        assertMapsToBadGateway(new RuntimeException(new IOException("Connection reset")));
    }

    @Test
    void socketTimeoutShouldReturnBadGateway() {
        assertMapsToBadGateway(new RuntimeException(new SocketTimeoutException("Read timed out")));
    }

    @Test
    void unrelatedExceptionShouldRemainUnhandled() {
        MockServerWebExchange exchange = createExchange();
        IllegalStateException exception = new IllegalStateException("Unexpected failure");

        StepVerifier.create(exceptionHandler.handle(exchange, exception))
                .expectErrorSatisfies(error -> assertThat(error).isSameAs(exception))
                .verify();
    }

    private void assertMapsToBadGateway(Throwable exception) {
        MockServerWebExchange exchange = createExchange();

        StepVerifier.create(exceptionHandler.handle(exchange, exception)).verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
    }

    private MockServerWebExchange createExchange() {
        return MockServerWebExchange.from(MockServerHttpRequest.get("/").build());
    }
}