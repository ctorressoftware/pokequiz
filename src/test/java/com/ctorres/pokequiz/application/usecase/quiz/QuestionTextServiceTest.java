package com.ctorres.pokequiz.application.usecase.quiz;

import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;
import java.util.Locale;
import java.util.Random;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class QuestionTextServiceTest {
    private final StaticMessageSource messages = new StaticMessageSource();
    private final Random random = mock(Random.class);
    private final QuestionTextService texts = new QuestionTextService(messages, random);
    private final Locale locale = Locale.ENGLISH;

    @Test
    void fallsBackToBaseKeyWhenVariantsMissing() {
        messages.addMessage("question", locale, "Hello {0}");
        assertEquals("Hello Pikachu", texts.getRandomText("question", locale, "Pikachu"));
        verifyNoInteractions(random);
    }

    @Test
    void selectsOnlyVariantWithoutRandomness() {
        messages.addMessage("question.v1", locale, "First");
        assertEquals("First", texts.getRandomText("question", locale));
        verifyNoInteractions(random);
    }

    @Test
    void selectsRandomVariantAndFormatsArguments() {
        messages.addMessage("question.v1", locale, "First {0}");
        messages.addMessage("question.v2", locale, "Second {0}");
        when(random.nextInt(2)).thenReturn(1);
        assertEquals("Second Pikachu", texts.getRandomText("question", locale, "Pikachu"));
    }

    @Test
    void limitsVariantSearchToTwenty() {
        for (int i = 1; i <= 21; i++) messages.addMessage("question.v" + i, locale, "Variant " + i);
        when(random.nextInt(20)).thenReturn(19);
        assertEquals("Variant 20", texts.getRandomText("question", locale));
        verify(random).nextInt(20);
    }
}
