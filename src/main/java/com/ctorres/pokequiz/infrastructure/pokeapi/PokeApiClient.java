package com.ctorres.pokequiz.infrastructure.pokeapi;

import java.net.URI;
import java.util.Objects;

import com.ctorres.pokequiz.infrastructure.pokeapi.dto.*;
import org.jspecify.annotations.NonNull;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import com.ctorres.pokequiz.infrastructure.config.ApiConfig;
import com.ctorres.pokequiz.infrastructure.pokeapi.exception.PokemonClientException;
import com.ctorres.pokequiz.domain.exception.PokemonNotFoundException;
import com.ctorres.pokequiz.domain.exception.PokemonSpecieNotFoundException;
import com.ctorres.pokequiz.domain.exception.TypesNotFoundException;

@Component
public class PokeApiClient {

    private final RestClient client;
    private final ApiConfig apiConfig;

    public PokeApiClient(RestClient client, ApiConfig apiConfig) {
        this.client = client;
        this.apiConfig = apiConfig;
    }

    @Cacheable("pokemon-detail")
    public Pokemon getPokemon(String name) {

        try {

            if (name == null) {
                throw new IllegalArgumentException("Must send a valid Pokemon name.");
            }

            final String formattedName = name.toLowerCase().trim();

            String url = apiConfig.getBaseUrl() 
                    + apiConfig.getEndpointGetPokemon() 
                    + "/" 
                    + formattedName;

            ResponseEntity<Pokemon> response = getResponse(url, Pokemon.class);

            if (!response.hasBody()) {
                throw new PokemonNotFoundException();
            }

            return response.getBody();

        } catch (RestClientException e) {
            throw new PokemonClientException(e);
        }

    }

    @Cacheable("pokemon-list")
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

    @Cacheable("types-list")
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

    public Type getType(String typeName) {

        try {
            String url = apiConfig.getBaseUrl() 
                    + apiConfig.getEndpointGetType() 
                    + "/" 
                    + typeName;

            ResponseEntity<Type> response = getResponse(url, Type.class);

            if (!response.hasBody()) {
                throw new TypesNotFoundException(typeName);
            }

            return response.getBody();

        } catch (RestClientException e) {
            throw new PokemonClientException(e);
        }
    }

    public PokemonSpecie getPokemonSpecieData(String pokemonName) {

        try {
            String url = apiConfig.getBaseUrl() 
                    + apiConfig.getEndpointGetSpecie() 
                    + "/"
                    + pokemonName;

            ResponseEntity<PokemonSpecie> response = getResponse(url, PokemonSpecie.class);

            if (!response.hasBody()) {
                throw new PokemonSpecieNotFoundException(pokemonName);
            }

            return response.getBody();

        } catch (RestClientException e) {
            throw new PokemonClientException(e);
        }
    }

    @Cacheable("pokemon-colors-list")
    public GenericList getAllPokemonColors() {

        try {
            String url = apiConfig.getBaseUrl() + apiConfig.getEndpointGetColors();

            return getGenericList(url);

        } catch (RestClientException e) {
            throw new PokemonClientException(e);
        }
    }

    public Evolution getEvolutionChain(String evolutionId) {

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
        return client.get()
                .uri(URI.create(url))
                .retrieve()
                .toEntity(bodyType);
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
}