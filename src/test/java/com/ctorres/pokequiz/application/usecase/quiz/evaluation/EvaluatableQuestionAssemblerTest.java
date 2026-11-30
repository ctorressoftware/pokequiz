package com.ctorres.pokequiz.application.usecase.quiz.evaluation;

import com.ctorres.pokequiz.application.usecase.quiz.model.QuizState;
import com.ctorres.pokequiz.domain.model.UserAnswer;
import org.junit.jupiter.api.Test;
import java.util.Set;
import java.util.UUID;
import static com.ctorres.pokequiz.support.QuizFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class EvaluatableQuestionAssemblerTest {
    private final EvaluatableQuestionAssembler assembler = new EvaluatableQuestionAssembler();

    @Test void evaluatesCanonicalKeysNotDescriptions() {
        var quiz = quiz(QuizState.READY);
        var q = question(quiz);
        q.setSingleUserAnswer(new UserAnswer(UUID.randomUUID(), "Translated description", "option-a", true, q));
        var result = assembler.assemble(quiz.getQuestions()).getFirst();
        assertEquals(q.id(), result.questionId());
        assertEquals("option-a", result.correctAnswer());
        assertEquals("option-a", result.userAnswer());
    }

    @Test void rejectsMissingUserAnswer() {
        var quiz = quiz(QuizState.READY);
        question(quiz);
        assertThrows(IllegalStateException.class, () -> assembler.assemble(quiz.getQuestions()));
    }

    @Test void rejectsMultipleCorrectAnswers() {
        var quiz = quiz(QuizState.READY);
        var q = question(quiz);
        q.answers().forEach(a -> a.setCorrect(true));
        q.setSingleUserAnswer(new UserAnswer(UUID.randomUUID(), "Pikachu", "option-a", true, q));
        assertThrows(IllegalStateException.class, () -> assembler.assemble(quiz.getQuestions()));
    }

    @Test void rejectsNoCorrectAnswers() {
        var quiz = quiz(QuizState.READY);
        var q = question(quiz);
        q.answers().forEach(a -> a.setCorrect(false));
        q.setSingleUserAnswer(new UserAnswer(UUID.randomUUID(), "Pikachu", "option-a", true, q));
        assertThrows(IllegalStateException.class, () -> assembler.assemble(quiz.getQuestions()));
    }

    @Test void rejectsEmptyQuestions() {
        assertThrows(IllegalArgumentException.class, () -> assembler.assemble(Set.of()));
    }
}
