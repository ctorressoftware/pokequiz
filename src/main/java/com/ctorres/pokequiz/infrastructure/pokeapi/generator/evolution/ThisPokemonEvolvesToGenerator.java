package com.ctorres.pokequiz.infrastructure.pokeapi.generator.evolution;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import com.ctorres.pokequiz.application.usecase.quiz.generator.EvolutionQuestionGenerator;
import org.springframework.stereotype.Component;
import com.ctorres.pokequiz.infrastructure.pokeapi.PokeApiClient;
import com.ctorres.pokequiz.application.usecase.quiz.model.GeneratedAnswer;
import com.ctorres.pokequiz.application.usecase.quiz.model.GeneratedItem;
import com.ctorres.pokequiz.application.usecase.quiz.model.GeneratedQuestion;
import com.ctorres.pokequiz.infrastructure.pokeapi.dto.Evolution;
import com.ctorres.pokequiz.infrastructure.pokeapi.dto.Pokemon;
import com.ctorres.pokequiz.infrastructure.pokeapi.dto.PokemonSpecie;
import com.ctorres.pokequiz.infrastructure.pokeapi.dto.Result;
import com.ctorres.pokequiz.application.usecase.quiz.QuestionTextService;
import com.ctorres.pokequiz.infrastructure.pokeapi.generator.QuestionKeys;

@Component
public class ThisPokemonEvolvesToGenerator implements EvolutionQuestionGenerator {
    final private PokeApiClient client;
    final private QuestionTextService texts;
    final private Random random;

    public ThisPokemonEvolvesToGenerator(PokeApiClient client, QuestionTextService texts, Random random) {
        this.client = client;
        this.texts = texts;
        this.random = random;
    }

    public GeneratedItem generate(Locale locale) {

        final List<Result> pokemonList = client.getAllPokemon().getResults();

        if (pokemonList == null || pokemonList.isEmpty()) {
            throw new IllegalStateException("Required at least one valid pokemon.");
        }

        final String randomPokemonName = pokemonList
                .get(random.nextInt(pokemonList.size()))
                .getName();

        final Pokemon randomPokemon = client.getPokemon(randomPokemonName);
        final PokemonSpecie randomSpecie = client.getPokemonSpecieData(randomPokemon.getSpecies().getName());
        final String[] evolutionChainUrlParts = randomSpecie.getEvolutionChain().getUrl().split("/");
        final int evolutionId = Integer.parseInt(evolutionChainUrlParts[evolutionChainUrlParts.length - 1]);
        final Evolution evolution = client.getEvolutionChain(evolutionId);

        final Evolution.ChainLink root = evolution.getChain();
        final boolean isSpecieInvolution = root.getSpecies().getName().equals(randomSpecie.getName());
        List<Evolution.ChainLink> evolutions = root.getEvolvesTo();
        String correctOption = "";

        if (!isSpecieInvolution) {

            for (Evolution.ChainLink chainLink : evolutions) {
                final List<Evolution.ChainLink> secondStageEvolutions = chainLink.getEvolvesTo();
                final String specieName = chainLink.getSpecies().getName();

                if (specieName.equals(randomSpecie.getName())) {

                    List<Evolution.ChainLink> species = chainLink.getEvolvesTo();

                    correctOption = species.isEmpty()
                            ? "Not evolve."
                            : species.get(random.nextInt(species.size()))
                            .getSpecies()
                            .getName();
                }

                if (!correctOption.isEmpty()) {
                    break;
                }

                for (Evolution.ChainLink secondStageEvolution : secondStageEvolutions) {
                    final List<Evolution.ChainLink> thirdStageEvolutions = secondStageEvolution.getEvolvesTo();
                    final String specieName2 = thirdStageEvolutions.isEmpty()
                            ? "Not evolve."
                            : thirdStageEvolutions.get(random.nextInt(thirdStageEvolutions.size()))
                            .getSpecies()
                            .getName();

                    if (!specieName2.isEmpty()) {
                        correctOption = specieName2;
                        break;
                    }
                }

                if (!correctOption.isEmpty()) {
                    break;
                }
            }
        } else {
            correctOption = evolutions.isEmpty()
                    ? "Not evolve."
                    : evolutions.get(random.nextInt(evolutions.size()))
                            .getSpecies()
                            .getName();
        }

        final List<String> evolutionsNames = evolutions.stream()
                .map(t -> t.getSpecies().getName())
                .toList();

        final List<String> distractorsList = pokemonList.stream()
                .map(Result::getName)
                .filter(name -> !evolutionsNames.contains(name))
                .toList();

        List<String> distractors = new ArrayList<>(3);

        while (distractors.size() < 3) {
            final int index = random.nextInt(distractorsList.size());
            final String wrongOption = distractorsList.get(index);

            if (!distractors.contains(wrongOption)) {
                distractors.add(wrongOption);
            }
        }

        final String questionTextUnformatted = texts.getRandomText(QuestionKeys.POKEMON_EVOLVES_TO, locale);
        final String questionText = MessageFormat.format(questionTextUnformatted, randomPokemonName);
        final GeneratedQuestion question = new GeneratedQuestion(questionText);

        final List<GeneratedAnswer> answers = new ArrayList<>(2);
        answers.add(new GeneratedAnswer("pokemon-evolves-to:pokemon1", correctOption, true));
        answers.add(new GeneratedAnswer("pokemon-evolves-to:pokemon2", distractors.get(0), false));
        answers.add(new GeneratedAnswer("pokemon-evolves-to:pokemon3", distractors.get(1), false));
        answers.add(new GeneratedAnswer("pokemon-evolves-to:pokemon4", distractors.get(2), false));
        Collections.shuffle(answers, random);

        return new GeneratedItem(question, answers);
    }
}