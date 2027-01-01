package guru.springframework.spring6reactivewebclient.config.health;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class AuthServerHealthIndicatorTest {

    private HttpServer server;

    private String baseUrl;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void reportsUpWhenAuthServerIsUp() throws IOException {
        startServer(new AtomicReference<>("{\"status\":\"UP\"}"));
        AuthServerHealthIndicator indicator = createIndicator(baseUrl);

        var health = indicator.health().block();

        assertThat(health).isNotNull();
        assertThat(health.getStatus().getCode()).isEqualTo("UP");
    }

    @Test
    void reportsDownWhenAuthServerDoesNotReportUp() throws IOException {
        startServer(new AtomicReference<>("{\"status\":\"DOWN\"}"));
        AuthServerHealthIndicator indicator = createIndicator(baseUrl);

        var health = indicator.health().block();

        assertThat(health).isNotNull();
        assertThat(health.getStatus().getCode()).isEqualTo("DOWN");
    }

    @Test
    void reportsUpAgainAfterBeingDown() throws IOException {
        AtomicReference<String> responseBody = new AtomicReference<>("{\"status\":\"DOWN\"}");
        startServer(responseBody);
        AuthServerHealthIndicator indicator = createIndicator(baseUrl);

        var down = indicator.health().block();
        assertThat(down).isNotNull();
        assertThat(down.getStatus().getCode()).isEqualTo("DOWN");

        responseBody.set("{\"status\":\"UP\"}");

        var up = indicator.health().block();
        assertThat(up).isNotNull();
        assertThat(up.getStatus().getCode()).isEqualTo("UP");

        var upAgain = indicator.health().block();
        assertThat(upAgain).isNotNull();
        assertThat(upAgain.getStatus().getCode()).isEqualTo("UP");
    }

    @Test
    void reportsDownWhenAuthServerIsNotReachable() throws IOException {
        int unusedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            unusedPort = socket.getLocalPort();
        }
        AuthServerHealthIndicator indicator = createIndicator("http://127.0.0.1:" + unusedPort);

        var health = indicator.health().block();

        assertThat(health).isNotNull();
        assertThat(health.getStatus().getCode()).isEqualTo("DOWN");
    }

    private AuthServerHealthIndicator createIndicator(String url) {
        return new AuthServerHealthIndicator(WebClient.builder(), url);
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
