package com.ctorres.pokequiz.infrastructure.pokeapi;

import java.net.URI;
import java.util.Locale;
import java.util.Objects;

import com.ctorres.pokequiz.application.port.out.LogManager;
import com.ctorres.pokequiz.infrastructure.pokeapi.dto.*;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.jspecify.annotations.NonNull;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.ResourceAccessException;
import com.ctorres.pokequiz.infrastructure.config.ApiConfig;
import com.ctorres.pokequiz.infrastructure.pokeapi.exception.PokemonClientException;
import com.ctorres.pokequiz.domain.exception.PokemonNotFoundException;
import com.ctorres.pokequiz.domain.exception.PokemonSpecieNotFoundException;
import com.ctorres.pokequiz.domain.exception.TypesNotFoundException;

@Component
public class PokeApiClient {
    private final RestClient client;
    private final ApiConfig apiConfig;
    private final LogManager log;
    private final CircuitBreaker circuitBreaker;

    public PokeApiClient(
            RestClient client,
            ApiConfig apiConfig,
            LogManager log,
            CircuitBreaker circuitBreaker) {
        this.client = client;
        this.apiConfig = apiConfig;
        this.log = log;
        this.circuitBreaker = circuitBreaker;
    }

    @Cacheable(
            cacheNames = "pokemon-detail",
            key = "#pokemonName.trim().toLowerCase(T(java.util.Locale).ROOT)",
            condition = "#pokemonName != null",
            sync = true
    )
    public Pokemon getPokemon(String pokemonName) {

        try {
            String url = apiConfig.getBaseUrl()
                    + apiConfig.getEndpointGetPokemon()
                    + "/"
                    + normalize(pokemonName);

            ResponseEntity<Pokemon> response = getResponse(url, Pokemon.class);

            if (!response.hasBody()) {
                throw new PokemonNotFoundException();
            }

            return response.getBody();

        } catch (RestClientException e) {
            throw new PokemonClientException(e);
        }

    }

    @Cacheable(cacheNames = "pokemon-list", sync = true)
    public GenericList getAllPokemon() {

        try {
            String url = apiConfig.getBaseUrl()
                    + apiConfig.getEndpointGetPokemon()
                    + "?limit=1500";

            return getGenericList(url);

        } catch (RestClientException e) {
            throw new PokemonClientException(e);
        }
    }

    @Cacheable(cacheNames = "types-list", sync = true)
    public GenericList getAllTypes() {

        try {
            String url = apiConfig.getBaseUrl()
                    + apiConfig.getEndpointGetType()
                    + "?limit=30";

            ResponseEntity<GenericList> response = getResponse(url, GenericList.class);

            if (!response.hasBody()) {
                throw new PokemonClientException(url);
            }

            if (Objects.requireNonNull(response.getBody()).getResults() == null
                    || response.getBody().getResults().isEmpty()) {
                throw new TypesNotFoundException();
            }

            return response.getBody();

        } catch (RestClientException e) {
            throw new PokemonClientException(e);
        }
    }

    @Cacheable(
            cacheNames = "type-details",
            key = "#typeName.trim().toLowerCase(T(java.util.Locale).ROOT)",
            condition = "#typeName != null",
            sync = true
    )
    public Type getType(String typeName) {

        try {
            String url = apiConfig.getBaseUrl()
                    + apiConfig.getEndpointGetType()
                    + "/"
                    + normalize(typeName);

            ResponseEntity<Type> response = getResponse(url, Type.class);

            if (!response.hasBody()) {
                throw new TypesNotFoundException(typeName);
            }

            return response.getBody();

        } catch (RestClientException e) {
            throw new PokemonClientException(e);
        }
    }

    @Cacheable(
            cacheNames = "pokemon-specie-details",
            key = "#pokemonName.trim().toLowerCase(T(java.util.Locale).ROOT)",
            condition = "#pokemonName != null",
            sync = true
    )
    public PokemonSpecie getPokemonSpecieData(String pokemonName) {

        try {
            String url = apiConfig.getBaseUrl()
                    + apiConfig.getEndpointGetSpecie()
                    + "/"
                    + normalize(pokemonName);

            ResponseEntity<PokemonSpecie> response = getResponse(url, PokemonSpecie.class);

            if (!response.hasBody()) {
                throw new PokemonSpecieNotFoundException(pokemonName);
            }

            return response.getBody();

        } catch (RestClientException e) {
            throw new PokemonClientException(e);
        }
    }


    @Cacheable(cacheNames = "pokemon-colors-list", sync = true)
    public GenericList getAllPokemonColors() {

        try {
            String url = apiConfig.getBaseUrl() + apiConfig.getEndpointGetColors();
            return getGenericList(url);
        } catch (RestClientException e) {
            throw new PokemonClientException(e);
        }
    }

    @Cacheable(
            cacheNames = "evolution-chain-details",
            sync = true
    )
    public Evolution getEvolutionChain(int evolutionId) {
        try {
            String url = apiConfig.getBaseUrl()
                    + apiConfig.getEndpointGetEvolutionChain()
                    + "/"
                    + evolutionId;

            ResponseEntity<Evolution> response = getResponse(url, Evolution.class);

            if (!response.hasBody()) {
                throw new PokemonClientException(url);
            }

            return response.getBody();

        } catch (RestClientException e) {
            throw new PokemonClientException(e);
        }
    }

    private @NonNull <T> ResponseEntity<T> getResponse(String url, Class<T> bodyType) {
        URI uri = URI.create(url);
        try {
            var response = circuitBreaker.executeSupplier(() ->
                    client.get()
                            .uri(uri)
                            .retrieve()
                            .toEntity(bodyType)
            );

            if (!response.hasBody()) {
                log.warn("PokeAPI returned an empty response body: path={}, responseType={}, status={}",
                        uri.getRawPath(), bodyType.getSimpleName(), response.getStatusCode().value());
            }
            return response;
        } catch (RestClientResponseException e) {
            log.warn("PokeAPI HTTP failure: path={}, responseType={}, status={}",
                    uri.getRawPath(), bodyType.getSimpleName(), e.getStatusCode().value());
            throw e;
        } catch (ResourceAccessException e) {
            log.warn("PokeAPI transport failure: path={}, responseType={}, causeType={}",
                    uri.getRawPath(), bodyType.getSimpleName(), e.getMostSpecificCause().getClass().getSimpleName());
            throw e;
        } catch (RestClientException e) {
            log.warn("PokeAPI client failure: path={}, responseType={}, causeType={}",
                    uri.getRawPath(), bodyType.getSimpleName(), e.getMostSpecificCause().getClass().getSimpleName());
            throw e;
        }
    }

    private GenericList getGenericList(String url) {
        ResponseEntity<GenericList> response = getResponse(url, GenericList.class);

        if (!response.hasBody()) {
            throw new PokemonClientException(url);
        }

        if (Objects.requireNonNull(response.getBody()).getResults() == null
                || response.getBody().getResults().isEmpty()) {
            throw new PokemonNotFoundException();
        }

        return response.getBody();
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Invalid resource name.");
        }

        return value.trim().toLowerCase(Locale.ROOT);
    }
}