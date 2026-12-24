package com.ctorres.pokequiz.infrastructure.pokeapi;

import com.ctorres.pokequiz.application.port.out.LogManager;
import com.ctorres.pokequiz.domain.exception.PokemonNotFoundException;
import com.ctorres.pokequiz.infrastructure.config.ApiConfig;
import com.ctorres.pokequiz.infrastructure.config.CacheConfig;
import com.ctorres.pokequiz.infrastructure.pokeapi.exception.PokemonClientException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.cache.autoconfigure.CacheAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.cache.support.NoOpCacheManager;
import org.springframework.core.io.support.ResourcePropertySource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Set;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class PokeApiClientCacheTest {
    private static final String BASE = "https://pokeapi.invalid/api/v2";

    private static final String PIKACHU = """
            {
                "id": 25,
                "name": "pikachu",
                "height": 4,
                "weight": 60,
                "base_experience": 112,
                "is_default": true,
                "order": 35
            }
            """;
    private static final String PICHU = """
            {
                "id": 172,
                "name": "pichu",
                "height": 3,
                "weight": 20,
                "base_experience": 41,
                "is_default": true,
                "order": 34
            }
            """;
    private static final String PIKACHU_SPECIES = """
            {"id":25,"name":"pikachu","is_baby":false,"is_legendary":false}
            """;

    private MockRestServiceServer server;
    private ApplicationContextRunner runner;

    @BeforeEach
    void setUp() throws IOException {
        var builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        var api = new ApiConfig();
        api.setBaseUrl(BASE);
        api.setEndpointGetPokemon("/pokemon");
        api.setEndpointGetType("/type");
        api.setEndpointGetSpecie("/pokemon-species");
        api.setEndpointGetColors("/pokemon-color");
        api.setEndpointGetEvolutionChain("/evolution-chain");

        // Load the real cache policy without starting MVC, JPA, Liquibase or a database.
        var defaults = new ResourcePropertySource("classpath:application.properties");
        runner = new ApplicationContextRunner()
                .withInitializer(ctx -> ctx.getEnvironment().getPropertySources().addLast(defaults))
                .withConfiguration(AutoConfigurations.of(CacheAutoConfiguration.class))
                .withUserConfiguration(CacheConfig.class, PokeApiClient.class)
                .withBean(ApiConfig.class, () -> api)
                .withBean(RestClient.class, builder::build)
                .withBean(LogManager.class, () -> mock(LogManager.class))
                .withBean(CircuitBreaker.class, () -> CircuitBreaker.ofDefaults("test"));
    }

    @AfterEach
    void verifyRequests() {
        server.verify();
    }

    @Test
    void createsAllSevenCachesWithTheConfiguredPolicy() {
        runner.run(ctx -> {
            var manager = assertInstanceOf(CaffeineCacheManager.class, ctx.getBean(CacheManager.class));
            assertEquals(Set.of("pokemon-detail", "pokemon-list", "types-list", "type-details",
                    "pokemon-specie-details", "pokemon-colors-list", "evolution-chain-details"),
                    Set.copyOf(manager.getCacheNames()));
            for (String name : manager.getCacheNames()) {
                var cache = assertInstanceOf(CaffeineCache.class, manager.getCache(name));
                assert cache != null;
                var policy = cache.getNativeCache().policy();
                assertTrue(policy.isRecordingStats(), name);
                assertEquals(512L, policy.eviction().orElseThrow().getMaximum(), name);
                assertEquals(Duration.ofHours(24), policy.expireAfterWrite().orElseThrow().getExpiresAfter(), name);
            }
        });
    }

    @Test
    void normalizesNamesOnColdAndWarmLookupsAndKeepsDifferentKeysSeparate() {
        expectJson("/pokemon/pikachu", PIKACHU);
        expectJson("/pokemon/pichu", PICHU);
        expectJson("/pokemon-species/pikachu", PIKACHU_SPECIES);
        expectJson("/type/electric", "{\"id\":13,\"name\":\"electric\"}");

        runner.run(ctx -> {
            var client = ctx.getBean(PokeApiClient.class);
            assertEquals(25, client.getPokemon("  PIKACHU ").getId());
            assertEquals(25, client.getPokemon("pikachu").getId());
            assertEquals(172, client.getPokemon("pichu").getId());
            assertEquals(25, client.getPokemonSpecieData(" Pikachu ").getId());
            assertEquals(25, client.getPokemonSpecieData("pikachu").getId());
            assertEquals("electric", client.getType(" ELECTRIC ").getName());
            assertEquals("electric", client.getType("electric").getName());

            var cache = ctx.getBean(CacheManager.class).getCache("pokemon-detail");
            var stats = assertInstanceOf(CaffeineCache.class, cache).getNativeCache().stats();
            assertEquals(1L, stats.hitCount());
            assertEquals(2L, stats.missCount());
        });
    }

    @Test
    void separatesNoArgumentCatalogsAndCachesChainsByNumericId() {
        expectJson("/pokemon?limit=1500", listOf("pikachu"));
        expectJson("/type?limit=30", listOf("electric"));
        expectJson("/pokemon-color", listOf("yellow"));
        expectJson("/evolution-chain/10", "{\"id\":10}");
        expectJson("/evolution-chain/11", "{\"id\":11}");

        runner.run(ctx -> {
            var client = ctx.getBean(PokeApiClient.class);
            for (int i = 0; i < 2; i++) {
                assertEquals("pikachu", client.getAllPokemon().getResults().getFirst().getName());
                assertEquals("electric", client.getAllTypes().getResults().getFirst().getName());
                assertEquals("yellow", client.getAllPokemonColors().getResults().getFirst().getName());
                assertEquals(10, client.getEvolutionChain(10).getId());
                assertEquals(11, client.getEvolutionChain(11).getId());
            }
        });
    }

    @Test
    void retriesAfterHttpAndEmptyBodyFailuresThenCachesTheSuccess() {
        server.expect(requestTo(BASE + "/pokemon/pikachu")).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        server.expect(requestTo(BASE + "/pokemon/pikachu")).andRespond(withStatus(HttpStatus.NO_CONTENT));
        expectJson("/pokemon/pikachu", PIKACHU);

        runner.run(ctx -> {
            var client = ctx.getBean(PokeApiClient.class);
            assertThrows(PokemonClientException.class, () -> client.getPokemon("pikachu"));
            assertThrows(PokemonNotFoundException.class, () -> client.getPokemon("pikachu"));
            assertEquals(25, client.getPokemon("pikachu").getId());
            assertEquals(25, client.getPokemon("pikachu").getId());
        });
    }

    @Test
    void rejectsInvalidNamesWithoutHttpRequests() {
        runner.run(ctx -> {
            var client = ctx.getBean(PokeApiClient.class);
            for (String name : new String[]{null, "", "  "}) {
                assertThrows(IllegalArgumentException.class, () -> client.getPokemon(name));
                assertThrows(IllegalArgumentException.class, () -> client.getPokemonSpecieData(name));
                assertThrows(IllegalArgumentException.class, () -> client.getType(name));
            }
        });
    }

    @Test
    void concurrentLookupsShareOneColdLoad() {
        expectJson("/pokemon/pikachu", PIKACHU);

        runner.run(ctx -> {
            var client = ctx.getBean(PokeApiClient.class);
            int workers = 8;
            var start = new CyclicBarrier(workers);
            try (var executor = Executors.newFixedThreadPool(workers)) {
                var calls = new ArrayList<Future<Integer>>();
                for (int i = 0; i < workers; i++) {
                    String name = i % 2 == 0 ? "pikachu" : " PIKACHU ";
                    calls.add(executor.submit(() -> {
                        start.await(5, TimeUnit.SECONDS);
                        return client.getPokemon(name).getId();
                    }));
                }
                for (var call : calls) {
                    assertEquals(25, call.get(10, TimeUnit.SECONDS).intValue());
                }
            }
        });
    }

    @Test
    void disablingCacheMakesEveryCallReachTheServer() {
        expectJson("/pokemon/pikachu", PIKACHU);
        expectJson("/pokemon/pikachu", PIKACHU);

        runner.withPropertyValues("spring.cache.type=none").run(ctx -> {
            assertInstanceOf(NoOpCacheManager.class, ctx.getBean(CacheManager.class));
            var client = ctx.getBean(PokeApiClient.class);
            assertEquals(25, client.getPokemon("pikachu").getId());
            assertEquals(25, client.getPokemon("pikachu").getId());
        });
    }

    private void expectJson(String path, String json) {
        server.expect(requestTo(BASE + path)).andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
    }

    private static String listOf(String name) {
        return "{\"count\":1,\"results\":[{\"name\":\"" + name + "\"}]}";
    }
}
