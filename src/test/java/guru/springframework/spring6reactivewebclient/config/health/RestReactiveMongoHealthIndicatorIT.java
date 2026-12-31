package guru.springframework.spring6reactivewebclient.config.health;

import guru.springframework.spring6reactivewebclient.test.config.ComposeTestSupport;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.testcontainers.containers.ComposeContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Duration;

@SpringBootTest
@AutoConfigureWebTestClient
@Slf4j
@ActiveProfiles(value = "it")
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class RestReactiveMongoHealthIndicatorIT {

    @Container
    static final ComposeContainer COMPOSE_CONTAINER = ComposeTestSupport
        .composeContainer(RestReactiveMongoHealthIndicatorIT.class, ComposeTestSupport.AUTH_SERVER_SERVICE,
                ComposeTestSupport.MONGODB_SERVICE, ComposeTestSupport.REACTIVE_MONGO_SERVICE)
        .withExposedService(ComposeTestSupport.AUTH_SERVER_SERVICE, ComposeTestSupport.AUTH_SERVER_PORT,
                Wait.forHttp("/actuator/health/readiness")
                    .forPort(ComposeTestSupport.AUTH_SERVER_PORT)
                    .forStatusCode(200)
                    .withStartupTimeout(Duration.ofMinutes(5)))
        .withExposedService(ComposeTestSupport.REACTIVE_MONGO_SERVICE, ComposeTestSupport.REACTIVE_MONGO_PORT,
                Wait.forHttp("/actuator/health/readiness")
                    .forPort(ComposeTestSupport.REACTIVE_MONGO_PORT)
                    .forStatusCode(200)
                    .withStartupTimeout(Duration.ofMinutes(5)));

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        ComposeTestSupport.registerAuthServerProperties(registry, COMPOSE_CONTAINER);
        ComposeTestSupport.registerReactiveMongoUrl(registry, COMPOSE_CONTAINER);
    }

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void testAuthServerHealthCheck() {
        webTestClient.get()
            .uri("/actuator/health/restReactiveMongo")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.status")
            .isEqualTo("UP");
    }

}
