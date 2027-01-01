package guru.springframework.spring6reactivewebclient.client;

import guru.springframework.spring6reactivewebclient.dto.BeerDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;

import java.util.Map;

@Service
public class BeerClientImpl implements BeerClient {

    private final WebClient webClient;

    private final String beerPath;

    private final String beerPathId;

    public BeerClientImpl(WebClient.Builder webClientBuilder, @Value("${webclient.beer-path}") String beerPath) {
        this.webClient = webClientBuilder.build();
        this.beerPath = beerPath;
        this.beerPathId = beerPath + "/{beerId}";
    }

    @Override
    public Mono<BeerDto> getBeerById(String beerId) {
        return webClient.get()
            .uri(uriBuilder -> uriBuilder.path(beerPathId).build(beerId))
            .retrieve()
            .bodyToMono(BeerDto.class);
    }

    @Override
    public Flux<BeerDto> getBeerByBeerStyle(String beerStyle) {
        return webClient.get()
            .uri(uriBuilder -> uriBuilder.path(beerPath).queryParam("beerStyle", beerStyle).build())
            .retrieve()
            .bodyToFlux(BeerDto.class);
    }

    @Override
    public Flux<String> listBeer() {
        return webClient.get().uri(beerPath).retrieve().bodyToFlux(String.class);
    }

    @Override
    public Flux<Map> listBeerMap() {
        return webClient.get().uri(beerPath).retrieve().bodyToFlux(Map.class);
    }

    @Override
    public Flux<JsonNode> listBeerJsonNode() {
        return webClient.get().uri(beerPath).retrieve().bodyToFlux(JsonNode.class);
    }

    @Override
    public Flux<BeerDto> listBeerAsDtos() {
        return webClient.get().uri(beerPath).retrieve().bodyToFlux(BeerDto.class);
    }

    @Override
    public Mono<BeerDto> createBeer(BeerDto beerDto) {
        return webClient.post()
            .uri(beerPath)
            .body(Mono.just(beerDto), BeerDto.class)
            .retrieve()
            .toBodilessEntity()
            .flatMap(voidResponseEntity -> Mono.just(voidResponseEntity.getHeaders().get("Location").getFirst()))
            .map(path -> path.split("/")[path.split("/").length - 1])
            .flatMap(this::getBeerById);
    }

    @Override
    public Mono<BeerDto> updateBeer(BeerDto beerDto) {
        return webClient.put()
            .uri(uriBuilder -> uriBuilder.path(beerPathId).build(beerDto.getId()))
            .body(Mono.just(beerDto), BeerDto.class)
            .retrieve()
            .toBodilessEntity()
            .flatMap(voidResponseEntity -> getBeerById(beerDto.getId()));
    }

    @Override
    public Mono<BeerDto> patchBeer(BeerDto beerDto) {
        return webClient.patch()
            .uri(uriBuilder -> uriBuilder.path(beerPathId).build(beerDto.getId()))
            .body(Mono.just(beerDto), BeerDto.class)
            .retrieve()
            .toBodilessEntity()
            .flatMap(voidResponseEntity -> getBeerById(beerDto.getId()));
    }

    @Override
    public Mono<Void> deleteBeer(String beerId) {
        return webClient.delete()
            .uri(uriBuilder -> uriBuilder.path(beerPathId).build(beerId))
            .retrieve()
            .toBodilessEntity()
            .then();
    }

}
