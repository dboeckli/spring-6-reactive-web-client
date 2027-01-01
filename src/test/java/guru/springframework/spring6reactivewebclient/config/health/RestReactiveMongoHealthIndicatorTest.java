package guru.springframework.spring6reactivewebclient.config.health;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class RestReactiveMongoHealthIndicatorTest {

    private HttpServer server;

    private String baseUrl;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void reportsUpWhenReactiveMongoIsUp() throws IOException {
        startServer(new AtomicReference<>("{\"status\":\"UP\"}"));

        var health = new RestReactiveMongoHealthIndicator(baseUrl).health();

        assertThat(health.getStatus().getCode()).isEqualTo("UP");
    }

    @Test
    void reportsDownWhenReactiveMongoDoesNotReportUp() throws IOException {
        startServer(new AtomicReference<>("{\"status\":\"DOWN\"}"));

        var health = new RestReactiveMongoHealthIndicator(baseUrl).health();

        assertThat(health.getStatus().getCode()).isEqualTo("DOWN");
    }

    @Test
    void reportsUpAgainAfterBeingDown() throws IOException {
        AtomicReference<String> responseBody = new AtomicReference<>("{\"status\":\"DOWN\"}");
        startServer(responseBody);
        RestReactiveMongoHealthIndicator indicator = new RestReactiveMongoHealthIndicator(baseUrl);

        assertThat(indicator.health().getStatus().getCode()).isEqualTo("DOWN");

        responseBody.set("{\"status\":\"UP\"}");

        assertThat(indicator.health().getStatus().getCode()).isEqualTo("UP");
        assertThat(indicator.health().getStatus().getCode()).isEqualTo("UP");
    }

    @Test
    void reportsDownWhenResponseBodyIsEmpty() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/actuator/health", exchange -> exchange.sendResponseHeaders(204, -1));
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();

        var health = new RestReactiveMongoHealthIndicator(baseUrl).health();

        assertThat(health.getStatus().getCode()).isEqualTo("DOWN");
    }

    @Test
    void reportsDownWhenReactiveMongoIsNotReachable() throws IOException {
        int unusedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            unusedPort = socket.getLocalPort();
        }

        var health = new RestReactiveMongoHealthIndicator("http://127.0.0.1:" + unusedPort).health();

        assertThat(health.getStatus().getCode()).isEqualTo("DOWN");
    }

    private void startServer(AtomicReference<String> responseBody) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/actuator/health", exchange -> {
            byte[] bytes = responseBody.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream outputStream = exchange.getResponseBody()) {
                outputStream.write(bytes);
            }
        });
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
    }

}
