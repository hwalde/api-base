package de.entwicklertraining.api.base;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Every HTTP method reaches the server, with and without a body. */
class HttpMethodsTest {

    private HttpServer server;
    private ApiClient client;
    private volatile String seen;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            seen = exchange.getRequestMethod() + " "
                    + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, 2);
            exchange.getResponseBody().write("ok".getBytes(StandardCharsets.UTF_8));
            exchange.close();
        });
        server.start();
        client = new ApiClient(ApiClientSettings.builder().build(), new ApiHttpConfiguration()) {
        };
        client.setBaseUrl("http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private String send(String method, String body) {
        client.execute(new Builder(method, body).build());
        return seen;
    }

    @Test
    void methodsWithABody() {
        for (String method : new String[]{"POST", "PUT", "PATCH"}) {
            assertEquals(method + " {\"a\":1}", send(method, "{\"a\":1}"));
        }
    }

    @Test
    void methodsWithoutABody() {
        for (String method : new String[]{"GET", "DELETE", "POST", "PUT", "PATCH"}) {
            assertEquals(method + " ", send(method, null));
        }
    }

    @Test
    void unknownMethodIsRejected() {
        assertThrows(ApiClient.ApiClientException.class, () -> send("BREW", null));
    }

    private static final class Request extends ApiRequest<Response> {
        private final Builder builder;

        private Request(Builder builder) {
            super(builder);
            this.builder = builder;
        }

        @Override
        public String getRelativeUrl() {
            return "/x";
        }

        @Override
        public String getHttpMethod() {
            return builder.method;
        }

        @Override
        public String getBody() {
            return builder.body;
        }

        @Override
        public Response createResponse(String body) {
            return new Response(this);
        }
    }

    private static final class Response extends ApiResponse<Request> {
        private Response(Request request) {
            super(request);
        }
    }

    private static final class Builder extends ApiRequestBuilderBase<Builder, Request> {
        private final String method;
        private final String body;

        private Builder(String method, String body) {
            this.method = method;
            this.body = body;
        }

        @Override
        public Request build() {
            return new Request(this);
        }
    }
}
