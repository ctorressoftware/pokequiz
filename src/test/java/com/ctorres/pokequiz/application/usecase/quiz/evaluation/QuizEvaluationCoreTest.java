package com.ctorres.pokequiz.application.usecase.quiz.evaluation;

import com.ctorres.pokequiz.application.usecase.quiz.model.EvaluatableQuestion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class QuizEvaluationCoreTest {
    private static final UUID FIRST = new UUID(0, 1);
    private static final UUID SECOND = new UUID(0, 2);
    private static final UUID THIRD = new UUID(0, 3);
    private final QuizEvaluationCore core = new QuizEvaluationCore();

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3})
    void calculatesScoreAndResults(int correctCount) {
        var questions = List.of(
                new EvaluatableQuestion(FIRST, "correct", correctCount >= 1 ? "correct" : "wrong"),
                new EvaluatableQuestion(SECOND, "correct", correctCount >= 2 ? "correct" : "wrong"),
                new EvaluatableQuestion(THIRD, "correct", correctCount >= 3 ? "correct" : "wrong"));
        var evaluation = core.processQuizResult(questions);
        assertEquals(correctCount * 100.0 / 3, evaluation.score(), 1e-9);
        assertEquals(Map.of(FIRST, correctCount >= 1, SECOND, correctCount >= 2,
                THIRD, correctCount >= 3), evaluation.result());
    }

    @Test void rejectsDuplicateIds() {
        assertThrows(IllegalStateException.class, () -> core.processQuizResult(List.of(
                new EvaluatableQuestion(FIRST, "correct", "correct"),
                new EvaluatableQuestion(FIRST, "correct", "wrong"))));
    }

    @Test void rejectsNullId() {
        assertThrows(IllegalStateException.class, () -> core.processQuizResult(List.of(
                new EvaluatableQuestion(null, "correct", "correct"))));
    }

    @Test void rejectsNullUserAnswer() {
        assertThrows(IllegalStateException.class, () -> core.processQuizResult(List.of(
                new EvaluatableQuestion(FIRST, "correct", null))));
    }

    @Test void rejectsNullCorrectAnswer() {
        assertThrows(IllegalStateException.class, () -> core.processQuizResult(List.of(
                new EvaluatableQuestion(FIRST, null, "correct"))));
    }

    @Test void rejectsEmptyInput() {
        assertThrows(IllegalArgumentException.class, () -> core.processQuizResult(List.of()));
    }

    @Test void rejectsNullInput() {
        assertThrows(IllegalArgumentException.class, () -> core.processQuizResult(null));
    }
}
