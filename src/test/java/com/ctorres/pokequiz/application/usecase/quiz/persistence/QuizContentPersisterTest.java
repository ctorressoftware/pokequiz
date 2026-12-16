package com.ctorres.pokequiz.application.usecase.quiz.persistence;

import com.ctorres.pokequiz.application.port.out.LogManager;
import com.ctorres.pokequiz.application.usecase.quiz.QuestionService;
import com.ctorres.pokequiz.application.usecase.quiz.exception.*;
import com.ctorres.pokequiz.application.usecase.quiz.model.*;
import com.ctorres.pokequiz.domain.model.Answer;
import com.ctorres.pokequiz.domain.model.Question;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Locale;
import static com.ctorres.pokequiz.support.QuizFixtures.quiz;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class QuizContentPersisterTest {
    private final QuestionService questions = mock(QuestionService.class);
    private final QuizStateService states = mock(QuizStateService.class);
    private final QuestionPersister persister = mock(QuestionPersister.class);
    private final LogManager log = mock(LogManager.class);
    private final QuizContentPersister service = new QuizContentPersister(questions, states, persister, log);

    private void validGeneration() {
        when(questions.generateQuestions(1, Locale.ENGLISH)).thenReturn(List.of(
                new GeneratedItem(new GeneratedQuestion("Which Pokémon?"), List.of(
                        new GeneratedAnswer("a", "Pikachu", true),
                        new GeneratedAnswer("b", "Eevee", false)))));
    }

    @Test void claimsBeforeGenerationAndPersistsMappedContent() {
        var quiz = quiz(QuizState.CREATED);
        validGeneration();
        when(persister.save(eq(quiz), anyCollection())).thenAnswer(inv -> inv.getArgument(1));
        var result = service.createAndSaveQuizContent(quiz, 1, Locale.ENGLISH);
        assertEquals(1, result.size());
        Question q = result.iterator().next();
        assertSame(quiz, q.quiz());
        assertEquals(2, q.answers().size());
        assertEquals(1, q.answers().stream().filter(Answer::isCorrect).count());
        assertTrue(q.answers().stream().allMatch(a -> a.getQuestion() == q));
        var order = inOrder(states, questions, persister);
        order.verify(states).claimGenerating(quiz);
        order.verify(questions).generateQuestions(1, Locale.ENGLISH);
        order.verify(persister).save(eq(quiz), anyCollection());
        verify(log).info("Quiz content persisted: quizId={}, questions={}, state=READY", quiz.getId(), 1);
        verify(states, never()).markGeneratingError(any());
    }

    @Test void failedClaimDoesNotGenerateOrMarkError() {
        var quiz = quiz(QuizState.CREATED);
        var error = new QuizInvalidStateGenerationException(quiz.getId());
        doThrow(error).when(states).claimGenerating(quiz);
        assertSame(error, assertThrows(QuizInvalidStateGenerationException.class,
                () -> service.createAndSaveQuizContent(quiz, 1, Locale.ENGLISH)));
        verifyNoInteractions(questions, persister);
        verify(states, never()).markGeneratingError(any());
    }

    @Test void generationFailureMarksErrorAndDoesNotPersist() {
        var quiz = quiz(QuizState.CREATED);
        var error = new IllegalStateException("Upstream failure");
        when(questions.generateQuestions(1, Locale.ENGLISH)).thenThrow(error);
        assertSame(error, assertThrows(IllegalStateException.class,
                () -> service.createAndSaveQuizContent(quiz, 1, Locale.ENGLISH)));
        verify(states).markGeneratingError(quiz);
        verifyNoInteractions(persister);
        verify(log).error("Quiz content operation failed: quizId={}, phase={}", quiz.getId(), "generation", error);
    }

    @Test void emptyGenerationMarksError() {
        var quiz = quiz(QuizState.CREATED);
        when(questions.generateQuestions(1, Locale.ENGLISH)).thenReturn(List.of());
        assertThrows(GenerationModuleException.class,
                () -> service.createAndSaveQuizContent(quiz, 1, Locale.ENGLISH));
        verify(states).markGeneratingError(quiz);
        verifyNoInteractions(persister);
    }

    @Test void persistenceFailureMarksError() {
        var quiz = quiz(QuizState.CREATED);
        validGeneration();
        var error = new IllegalStateException("Persistence failure");
        when(persister.save(eq(quiz), anyCollection())).thenThrow(error);
        assertSame(error, assertThrows(IllegalStateException.class,
                () -> service.createAndSaveQuizContent(quiz, 1, Locale.ENGLISH)));
        verify(states).markGeneratingError(quiz);
    }
}
