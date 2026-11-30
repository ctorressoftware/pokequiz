package com.ctorres.pokequiz.application.usecase.quiz;

import com.ctorres.pokequiz.application.usecase.quiz.model.SubmittedUserAnswer;
import com.ctorres.pokequiz.application.usecase.quiz.model.QuizState;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.UUID;
import static com.ctorres.pokequiz.support.QuizFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class UserAnswerAssemblerTest {
    private final UserAnswerAssembler assembler = new UserAnswerAssembler();

    @Test void appliesOneAnswerPerQuestion() {
        var quiz = quiz(QuizState.READY);
        var q = question(quiz);
        var answers = assembler.createUserAnswersByQuestionId(
                List.of(new SubmittedUserAnswer(q.id(), "Pikachu", "option-a")),
                assembler.questionsById(quiz.getQuestions()));
        assembler.applyToQuiz(quiz, answers);
        assertEquals(1, q.userAnswers().size());
        var answer = q.userAnswers().iterator().next();
        assertSame(q, answer.getQuestion());
        assertEquals("option-a", answer.getCanonicalKey());
    }

    @Test void rejectsDuplicateSubmissions() {
        var quiz = quiz(QuizState.READY);
        var q = question(quiz);
        var submission = new SubmittedUserAnswer(q.id(), "Pikachu", "option-a");
        assertThrows(IllegalArgumentException.class, () -> assembler.createUserAnswersByQuestionId(
                List.of(submission, submission), assembler.questionsById(quiz.getQuestions())));
    }

    @Test void rejectsUnknownQuestion() {
        var quiz = quiz(QuizState.READY);
        question(quiz);
        assertThrows(IllegalArgumentException.class, () -> assembler.createUserAnswersByQuestionId(
                List.of(new SubmittedUserAnswer(UUID.randomUUID(), "Pikachu", "option-a")),
                assembler.questionsById(quiz.getQuestions())));
    }

    @Test void rejectsMissingAnswersBeforeMutatingQuiz() {
        var quiz = quiz(QuizState.READY);
        var first = question(quiz);
        var second = question(quiz);
        var answers = assembler.createUserAnswersByQuestionId(
                List.of(new SubmittedUserAnswer(first.id(), "Pikachu", "option-a")),
                assembler.questionsById(quiz.getQuestions()));
        assertThrows(IllegalArgumentException.class, () -> assembler.applyToQuiz(quiz, answers));
        assertTrue(first.userAnswers().isEmpty());
        assertTrue(second.userAnswers().isEmpty());
    }
}
