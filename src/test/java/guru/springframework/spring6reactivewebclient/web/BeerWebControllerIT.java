package guru.springframework.spring6reactivewebclient.web;

import guru.springframework.spring6reactivewebclient.client.BeerClient;
import guru.springframework.spring6reactivewebclient.dto.BeerDto;
import guru.springframework.spring6reactivewebclient.test.config.ComposeTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.reactive.result.view.Rendering;
import org.testcontainers.containers.ComposeContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("it")
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class BeerWebControllerIT {

    @Container
    static final ComposeContainer COMPOSE_CONTAINER = ComposeTestSupport
        .composeContainer(BeerWebControllerIT.class, ComposeTestSupport.AUTH_SERVER_SERVICE,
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
    BeerWebController controller;

    @Autowired
    BeerClient beerClient;

    @Test
    void testGetBeers() {
        Mono<Rendering> result = controller.getBeers();

        StepVerifier.create(result).assertNext(rendering -> {
            Map<String, Object> model = rendering.modelAttributes();
            assertTrue(model.containsKey("beers"));
            List<BeerDto> beers = (List<BeerDto>) model.get("beers");
            assertFalse(beers.isEmpty());
            beers.forEach(beer -> {
                assertNotNull(beer.getId());
                assertNotNull(beer.getBeerName());
            });
        }).verifyComplete();
    }

    @Test
    void testGetBeerById() {
        // First, get a list of beers
        List<BeerDto> beers = beerClient.listBeerAsDtos().collectList().block();
        assertFalse(beers.isEmpty());

        // Take the first beer's ID
        String beerId = beers.getFirst().getId();

        Mono<Rendering> result = controller.getBeerById(beerId);

        StepVerifier.create(result).assertNext(rendering -> {
            Map<String, Object> model = rendering.modelAttributes();
            assertTrue(model.containsKey("beer"));
            BeerDto returnedBeer = (BeerDto) model.get("beer");
            assertEquals(beerId, returnedBeer.getId());
            assertNotNull(returnedBeer.getBeerName());
        }).verifyComplete();
    }

}
