package guru.springframework.spring6reactivewebclient;

import guru.springframework.spring6reactivewebclient.client.BeerClient;
import guru.springframework.spring6reactivewebclient.dto.BeerDto;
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
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.testcontainers.containers.ComposeContainer;
import org.testcontainers.containers.ContainerState;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

@SpringBootTest
@AutoConfigureWebTestClient
@ActiveProfiles("it")
@TestPropertySource(properties = "spring.docker.compose.enabled=false")
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Slf4j
class Spring6ReactiveWebClientApplicationIT {

    private static final Duration STARTUP_TIMEOUT = Duration.ofMinutes(5);

    @Container
    static final ComposeContainer COMPOSE_CONTAINER = ComposeTestSupport
        .composeContainer(Spring6ReactiveWebClientApplicationIT.class)
        .withExposedService(ComposeTestSupport.AUTH_SERVER_SERVICE, ComposeTestSupport.AUTH_SERVER_PORT,
                Wait.forHttp("/actuator/health/readiness")
                    .forPort(ComposeTestSupport.AUTH_SERVER_PORT)
                    .forStatusCode(200)
                    .withStartupTimeout(STARTUP_TIMEOUT))
        .withExposedService(ComposeTestSupport.REACTIVE_MONGO_SERVICE, ComposeTestSupport.REACTIVE_MONGO_PORT,
                Wait.forHttp("/actuator/health/readiness")
                    .forPort(ComposeTestSupport.REACTIVE_MONGO_PORT)
                    .forStatusCode(200)
                    .withStartupTimeout(STARTUP_TIMEOUT))
        .withExposedService(ComposeTestSupport.GATEWAY_SERVICE, ComposeTestSupport.GATEWAY_PORT,
                Wait.forHttp("/actuator/health/readiness")
                    .forPort(ComposeTestSupport.GATEWAY_PORT)
                    .forStatusCode(200)
                    .withStartupTimeout(STARTUP_TIMEOUT))
        .waitingFor(ComposeTestSupport.BUSYBOX_SERVICE, Wait.forHealthcheck().withStartupTimeout(STARTUP_TIMEOUT))
        .withStartupTimeout(STARTUP_TIMEOUT);

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        ComposeTestSupport.registerApplicationProperties(registry, COMPOSE_CONTAINER);
    }

    @Autowired
    private WebTestClient webTestClient;

    @Autowired
    private BeerClient beerClient;

    @Test
    void testAllComposeServicesAreRunning() {
        List.of(ComposeTestSupport.MONGODB_SERVICE, ComposeTestSupport.AUTH_SERVER_SERVICE,
                ComposeTestSupport.REACTIVE_MONGO_SERVICE, ComposeTestSupport.GATEWAY_SERVICE,
                ComposeTestSupport.BUSYBOX_SERVICE)
            .forEach(Spring6ReactiveWebClientApplicationIT::assertServiceRunning);
    }

    @Test
    void testAuthServerHealthCheck() {
        webTestClient.get()
            .uri("/actuator/health/authServer")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.status")
            .isEqualTo("UP");
    }

    @Test
    void testRestReactiveMongoHealthCheck() {
        webTestClient.get()
            .uri("/actuator/health/restReactiveMongo")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.status")
            .isEqualTo("UP");
    }

    @Test
    void testListBeersViaGateway() {
        List<BeerDto> beers = beerClient.listBeerAsDtos().collectList().block();

        assertNotNull(beers, "Beer list should not be null");
        assertEquals(3, beers.size(), "Expected 3 beers in the database");
        beers.forEach(beer -> {
            assertNotNull(beer.getId());
            assertNotNull(beer.getBeerName());
        });
    }

    private static void assertServiceRunning(String serviceName) {
        ContainerState container = COMPOSE_CONTAINER.getContainerByServiceName(serviceName)
            .orElseGet(() -> fail("Compose service not started: " + serviceName));
        assertTrue(container.isRunning(), "Compose service is not running: " + serviceName);
    }

}
