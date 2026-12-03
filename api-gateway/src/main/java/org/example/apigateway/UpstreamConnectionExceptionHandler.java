package org.example.apigateway;

import io.netty.handler.timeout.ReadTimeoutException;
import org.jspecify.annotations.NullMarked;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebExceptionHandler;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.PrematureCloseException;

import java.net.SocketException;
import java.net.SocketTimeoutException;

@Component
@Order(-2)
public class UpstreamConnectionExceptionHandler implements WebExceptionHandler {

    @Override
    @NullMarked
    public Mono<Void> handle(ServerWebExchange exchange, Throwable exception) {
        if (exchange.getResponse().isCommitted() || !isUpstreamConnectionFailure(exception)) {
            return Mono.error(exception);
        }

        exchange.getResponse().setStatusCode(HttpStatus.BAD_GATEWAY);
        return exchange.getResponse().setComplete();
    }

    static boolean isUpstreamConnectionFailure(Throwable exception) {
        Throwable cause = exception;
        while (cause != null) {
            if (cause instanceof SocketException
                    || cause instanceof SocketTimeoutException
                    || cause instanceof ReadTimeoutException
                    || cause instanceof PrematureCloseException) {
                return true;
            }

            Throwable nextCause = cause.getCause();
            if (nextCause == cause) {
                break;
            }
            cause = nextCause;
        }
        return false;
    }
}