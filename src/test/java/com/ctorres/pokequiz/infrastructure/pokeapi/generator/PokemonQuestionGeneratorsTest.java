package com.ctorres.pokequiz.infrastructure.pokeapi.generator;

import com.ctorres.pokequiz.application.usecase.quiz.QuestionTextService;
import com.ctorres.pokequiz.application.usecase.quiz.model.GeneratedAnswer;
import com.ctorres.pokequiz.application.usecase.quiz.model.GeneratedItem;
import com.ctorres.pokequiz.infrastructure.pokeapi.PokeApiClient;
import com.ctorres.pokequiz.infrastructure.pokeapi.dto.*;
import com.ctorres.pokequiz.infrastructure.pokeapi.generator.name.StartsWithGenerator;
import com.ctorres.pokequiz.infrastructure.pokeapi.generator.specie.IsPokemonBabyGenerator;
import com.ctorres.pokequiz.infrastructure.pokeapi.generator.specie.IsPokemonLegendaryGenerator;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PokemonQuestionGeneratorsTest {
    private final PokeApiClient client = mock(PokeApiClient.class);
    private final QuestionTextService texts = mock(QuestionTextService.class);
    private final Random random = new Random(42);
    private final Locale locale = Locale.ENGLISH;

    @Test
    void startsWithGeneratesFourDistinctOptionsAndCorrectLetter() {
        stubPokemon("pikachu");
        when(texts.getRandomText(QuestionKeys.NAME_STARTS_WITH, locale)).thenReturn("First letter?");
        var result = new StartsWithGenerator(client, texts, random).generate(locale);
        assertEquals("First letter?", result.question().description());
        assertEquals("front", result.question().pokemonFrontImage());
        assertEquals("back", result.question().pokemonBackImage());
        assertOptions(result, 4, "p");
    }

    @Test
    void startsWithRejectsEmptyPokemonList() {
        var list = new GenericList();
        list.setResults(List.of());
        when(client.getAllPokemon()).thenReturn(list);
        assertThrows(IllegalStateException.class, () -> new StartsWithGenerator(client, texts, random).generate(locale));
        verify(client, never()).getPokemon(anyString());
    }

    @Test
    void babyGeneratorUsesSpeciesFlag() {
        stubPokemon("pichu");
        var species = new PokemonSpecie();
        species.setBaby(true);
        when(client.getPokemonSpecieData("pichu")).thenReturn(species);
        when(texts.getRandomText(QuestionKeys.IS_POKEMON_BABY, locale)).thenReturn("Is {0} a baby?");
        var result = new IsPokemonBabyGenerator(client, texts, random).generate(locale);
        assertEquals("Is pichu a baby?", result.question().description());
        assertOptions(result, 2, "true");
    }

    @Test
    void legendaryGeneratorUsesFalseSpeciesFlag() {
        stubPokemon("pikachu");
        var species = new PokemonSpecie();
        species.setLegendary(false);
        when(client.getPokemonSpecieData("pikachu")).thenReturn(species);
        when(texts.getRandomText(QuestionKeys.IS_POKEMON_LEGENDARY, locale)).thenReturn("Is {0} legendary?");
        var result = new IsPokemonLegendaryGenerator(client, texts, random).generate(locale);
        assertEquals("Is pikachu legendary?", result.question().description());
        assertOptions(result, 2, "false");
    }

    private void stubPokemon(String name) {
        var entry = new Result();
        entry.setName(name);
        var list = new GenericList();
        list.setResults(List.of(entry));
        when(client.getAllPokemon()).thenReturn(list);
        var pokemon = new Pokemon();
        pokemon.setName(name);
        pokemon.setSpecies(new Pokemon.SpeciesRef(name, "url"));
        var sprites = new Pokemon.Sprites();
        sprites.setFrontDefault("front");
        sprites.setBackDefault("back");
        pokemon.setSprites(sprites);
        when(client.getPokemon(name)).thenReturn(pokemon);
    }

    private static void assertOptions(GeneratedItem item, int size, String expected) {
        assertEquals(size, item.answers().size());
        assertEquals(size, item.answers().stream().map(GeneratedAnswer::description).distinct().count());
        assertEquals(size, item.answers().stream().map(GeneratedAnswer::canonicalKey).distinct().count());
        assertEquals(List.of(expected), item.answers().stream().filter(GeneratedAnswer::correct).map(GeneratedAnswer::description).toList());
    }
}
