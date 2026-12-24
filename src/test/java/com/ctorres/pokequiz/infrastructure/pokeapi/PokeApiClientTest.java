package com.ctorres.pokequiz.infrastructure.pokeapi;

import com.ctorres.pokequiz.application.port.out.LogManager;
import com.ctorres.pokequiz.domain.exception.PokemonNotFoundException;
import com.ctorres.pokequiz.domain.exception.PokemonSpecieNotFoundException;
import com.ctorres.pokequiz.domain.exception.TypesNotFoundException;
import com.ctorres.pokequiz.infrastructure.config.ApiConfig;
import com.ctorres.pokequiz.infrastructure.pokeapi.exception.PokemonClientException;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

@ExtendWith(MockitoExtension.class)
class PokeApiClientTest {
    private static final String BASE = "https://pokeapi.invalid/api/v2";
    private final LogManager log = mock(LogManager.class);
    private MockRestServiceServer server;
    private PokeApiClient client;

    @BeforeEach
    void setUp() {
        var builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        var config = new ApiConfig();
        config.setBaseUrl(BASE);
        config.setEndpointGetPokemon("/pokemon");
        config.setEndpointGetType("/type");
        config.setEndpointGetSpecie("/pokemon-species");
        config.setEndpointGetColors("/pokemon-color");
        config.setEndpointGetEvolutionChain("/evolution-chain");
        client = new PokeApiClient(builder.build(), config, log, CircuitBreaker.ofDefaults("test"));
    }

    @AfterEach
    void verifyRequests() {
        server.verify();
    }

    @Test
    void normalizesPokemonNameAndDeserializesResponse() {
        expectJson("/pokemon/pikachu", """
            {
                "id": 25,
                "name": "pikachu",
                "height": 4,
                "weight": 60,
                "base_experience": 112,
                "is_default": true,
                "order": 35
            }
            """);

        var pokemon = client.getPokemon("  PIKACHU  ");

        assertEquals(25, pokemon.getId());
        assertEquals("pikachu", pokemon.getName());
        assertEquals(112, pokemon.getBaseExperience());
        assertTrue(pokemon.isDefault());
        assertEquals(35, pokemon.getOrder());
    }

    @Test
    void rejectsNullPokemonNameBeforeMakingRequest() {
        assertThrows(IllegalArgumentException.class, () -> client.getPokemon(null));
    }

    @Test
    void reportsMissingPokemonBody() {
        server.expect(requestTo(BASE + "/pokemon/pikachu"))
                .andExpect(method(HttpMethod.GET)).andRespond(withStatus(HttpStatus.NO_CONTENT));
        assertThrows(PokemonNotFoundException.class, () -> client.getPokemon("pikachu"));
    }

    @Test
    void mapsUpstreamHttpFailureToClientException() {
        server.expect(requestTo(BASE + "/pokemon/pikachu"))
                .andExpect(method(HttpMethod.GET)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        assertThrows(PokemonClientException.class, () -> client.getPokemon("pikachu"));
        verify(log).warn("PokeAPI HTTP failure: path={}, responseType={}, status={}",
                "/api/v2/pokemon/pikachu", "Pokemon", 503);
    }

    @Test
    void mapsMalformedJsonToClientException() {
        expectJson("/pokemon/pikachu", "{ invalid json");
        assertThrows(PokemonClientException.class, () -> client.getPokemon("pikachu"));
    }

    @Test
    void readsPokemonListWithConfiguredLimit() {
        expectJson("/pokemon?limit=1500", """
                {"count":1,"next":null,"previous":null,"results":[{"name":"pikachu","url":"https://example.invalid/pokemon/25"}]}
                """);
        var list = client.getAllPokemon();
        assertEquals(1, list.getCount());
        assertEquals(1, list.getResults().size());
        assertEquals("pikachu", list.getResults().getFirst().getName());
    }

    @Test
    void rejectsEmptyPokemonList() {
        expectJson("/pokemon?limit=1500", "{\"count\":0,\"results\":[]}");
        assertThrows(PokemonNotFoundException.class, client::getAllPokemon);
    }

    @Test
    void readsTypeListWithConfiguredLimit() {
        expectJson("/type?limit=30", "{\"count\":1,\"results\":[{\"name\":\"electric\"}]}");
        assertEquals("electric", client.getAllTypes().getResults().getFirst().getName());
    }

    @Test
    void rejectsTypeListWithoutResults() {
        expectJson("/type?limit=30", "{\"count\":0}");
        assertThrows(TypesNotFoundException.class, client::getAllTypes);
    }

    @Test
    void readsTypeDetails() {
        expectJson("/type/electric", "{\"id\":13,\"name\":\"electric\"}");
        assertEquals("electric", client.getType("electric").getName());
    }

    @Test
    void readsSpeciesFlagsFromSnakeCaseJson() {
        expectJson("/pokemon-species/pichu", """
                {"id":172,"name":"pichu","is_baby":true,"is_legendary":false}
                """);
        var species = client.getPokemonSpecieData("pichu");
        assertEquals(172, species.getId());
        assertTrue(species.isBaby());
        assertFalse(species.isLegendary());
    }

    @Test
    void reportsMissingSpeciesBody() {
        server.expect(requestTo(BASE + "/pokemon-species/pichu"))
                .andExpect(method(HttpMethod.GET)).andRespond(withStatus(HttpStatus.NO_CONTENT));
        assertThrows(PokemonSpecieNotFoundException.class, () -> client.getPokemonSpecieData("pichu"));
    }

    @Test
    void readsPokemonColors() {
        expectJson("/pokemon-color", "{\"count\":1,\"results\":[{\"name\":\"yellow\"}]}");
        assertEquals("yellow", client.getAllPokemonColors().getResults().getFirst().getName());
    }

    @Test
    void readsEvolutionChain() {
        expectJson("/evolution-chain/10", "{\"id\":10}");
        assertEquals(10, client.getEvolutionChain(10).getId());
    }

    private void expectJson(String path, String json) {
        server.expect(requestTo(BASE + path)).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
    }
}
