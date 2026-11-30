package com.ctorres.pokequiz.application.usecase.quiz;

import com.ctorres.pokequiz.application.usecase.quiz.exception.QuestionQuantityException;
import com.ctorres.pokequiz.application.usecase.quiz.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import static org.junit.jupiter.api.Assertions.*;

class QuestionServiceTest {
    private final List<Locale> locales = new ArrayList<>();
    private final QuestionService service = new QuestionService(List.of(locale -> {
        locales.add(locale);
        return new GeneratedItem(new GeneratedQuestion("Question"), List.of(
                new GeneratedAnswer("a", "Correct", true),
                new GeneratedAnswer("b", "Wrong", false)));
    }), new Random(42));

    @ParameterizedTest
    @ValueSource(ints = {1, 15})
    void generatesRequestedQuantity(int quantity) {
        assertEquals(quantity, service.generateQuestions(quantity, Locale.ENGLISH).size());
        assertEquals(quantity, locales.size());
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 16})
    void rejectsInvalidQuantity(int quantity) {
        assertThrows(QuestionQuantityException.class, () -> service.generateQuestions(quantity, Locale.ENGLISH));
        assertTrue(locales.isEmpty());
    }

    @Test void defaultsToEnglish() {
        service.generateQuestions(1, null);
        assertEquals(List.of(Locale.ENGLISH), locales);
    }

    @Test void forwardsRequestedLocale() {
        var locale = Locale.forLanguageTag("es-DO");
        service.generateQuestions(1, locale);
        assertEquals(List.of(locale), locales);
    }
}
