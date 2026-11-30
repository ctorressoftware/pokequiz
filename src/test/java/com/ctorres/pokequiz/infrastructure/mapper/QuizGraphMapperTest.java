package com.ctorres.pokequiz.infrastructure.mapper;

import com.ctorres.pokequiz.application.usecase.quiz.model.QuizState;
import com.ctorres.pokequiz.domain.model.UserAnswer;
import com.ctorres.pokequiz.support.QuizFixtures;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class QuizGraphMapperTest {
    private final QuizGraphMapper mapper = new QuizGraphMapper();

    @Test
    void mapsQuizToEntityWithSharedParentReferences() {
        var quiz = QuizFixtures.quiz(QuizState.READY);
        var question = QuizFixtures.question(quiz);
        var submission = new UserAnswer(UUID.randomUUID(), "Pikachu", "option-a", true, question);
        question.userAnswers().add(submission);
        var entity = mapper.toEntity(quiz);
        assertEquals(quiz.getId(), entity.getId());
        assertEquals(quiz.getStartDate(), entity.getInitialDate());
        assertEquals(quiz.getState().id(), entity.getState().getId());
        assertEquals(quiz.getDifficultLevel().id(), entity.getDifficultLevel().getId());
        assertEquals(quiz.getUser().id(), entity.getUser().getId());
        assertEquals(1, entity.getQuestions().size());
        var mapped = entity.getQuestions().iterator().next();
        assertSame(entity, mapped.getQuiz());
        assertEquals(question.id(), mapped.getId());
        assertEquals(question.description(), mapped.getDescription());
        assertEquals(2, mapped.getAnswers().size());
        mapped.getAnswers().forEach(answer -> assertSame(mapped, answer.getQuestion()));
        assertEquals(1L, mapped.getAnswers().stream().filter(a -> a.isCorrect()).count());
        assertEquals(1, mapped.getUserAnswers().size());
        var userAnswer = mapped.getUserAnswers().iterator().next();
        assertSame(mapped, userAnswer.getQuestion());
        assertEquals(submission.getId(), userAnswer.getId());
    }

    @Test
    void roundTripPreservesDataAndDomainGraphIdentity() {
        var original = QuizFixtures.quiz(QuizState.COMPLETED);
        var first = QuizFixtures.question(original);
        QuizFixtures.question(original);
        var submitted = new UserAnswer(UUID.randomUUID(), "Eevee", "option-b", true, first);
        first.userAnswers().add(submitted);
        var restored = mapper.toDomain(mapper.toEntity(original));
        assertEquals(original.getId(), restored.getId());
        assertEquals(original.getStartDate(), restored.getStartDate());
        assertEquals(original.getEndDate(), restored.getEndDate());
        assertEquals(original.getState(), restored.getState());
        assertEquals(original.getDifficultLevel(), restored.getDifficultLevel());
        assertEquals(original.getUser(), restored.getUser());
        assertEquals(2, restored.getQuestions().size());
        for (var question : restored.getQuestions()) {
            assertSame(restored, question.quiz());
            var source = original.getQuestions().stream().filter(q -> q.id().equals(question.id())).findFirst().orElseThrow();
            assertEquals(source.description(), question.description());
            assertEquals(source.active(), question.active());
            assertEquals(source.frontImageUrl(), question.frontImageUrl());
            assertEquals(source.backImageUrl(), question.backImageUrl());
            assertEquals(source.answers().stream().collect(Collectors.toMap(a -> a.getId(), a -> a.getCanonicalKey())),
                    question.answers().stream().collect(Collectors.toMap(a -> a.getId(), a -> a.getCanonicalKey())));
            assertEquals(source.answers().stream().filter(a -> a.isCorrect()).map(a -> a.getId()).collect(Collectors.toSet()),
                    question.answers().stream().filter(a -> a.isCorrect()).map(a -> a.getId()).collect(Collectors.toSet()));
            question.answers().forEach(answer -> assertSame(question, answer.getQuestion()));
            assertEquals(source.userAnswers().size(), question.userAnswers().size());
            question.userAnswers().forEach(answer -> {
                assertSame(question, answer.getQuestion());
                assertEquals(submitted.getId(), answer.getId());
                assertEquals(submitted.getCanonicalKey(), answer.getCanonicalKey());
                assertEquals(submitted.getDescription(), answer.getDescription());
            });
        }
    }

    @Test
    void mapsStandaloneQuestionWithoutRecursivelyLoadingSiblingQuestions() {
        var quiz = QuizFixtures.quiz(QuizState.READY);
        var question = QuizFixtures.question(quiz);
        QuizFixtures.question(quiz);
        var restored = new QuestionMapper().map(new QuestionMapper().map(question));
        assertEquals(question.id(), restored.id());
        assertEquals(quiz.getId(), restored.quiz().getId());
        assertEquals(1, restored.quiz().getQuestions().size());
        assertSame(restored, restored.quiz().getQuestions().iterator().next());
        assertEquals(2, restored.answers().size());
        restored.answers().forEach(a -> assertSame(restored, a.getQuestion()));
    }

    @Test
    void mapsStandaloneAnswerWithMinimalParentGraph() {
        var question = QuizFixtures.question(QuizFixtures.quiz(QuizState.READY));
        var answer = question.answers().stream().filter(a -> a.isCorrect()).findFirst().orElseThrow();
        var restored = mapper.toDomain(mapper.toEntity(answer));
        assertEquals(answer.getId(), restored.getId());
        assertEquals(answer.getDescription(), restored.getDescription());
        assertEquals(answer.getCanonicalKey(), restored.getCanonicalKey());
        assertTrue(restored.isCorrect());
        assertEquals(question.id(), restored.getQuestion().id());
        assertEquals(1, restored.getQuestion().answers().size());
        assertSame(restored, restored.getQuestion().answers().iterator().next());
    }

    @Test
    void mapsStandaloneUserAnswerWithMinimalParentGraph() {
        var question = QuizFixtures.question(QuizFixtures.quiz(QuizState.READY));
        var answer = new UserAnswer(UUID.randomUUID(), "Eevee", "option-b", false, question);
        var mapper = new UserAnswerMapper();
        var restored = mapper.map(mapper.map(answer));
        assertEquals(answer.getId(), restored.getId());
        assertEquals(answer.getCanonicalKey(), restored.getCanonicalKey());
        assertEquals(answer.getDescription(), restored.getDescription());
        assertFalse(restored.isActive());
        assertEquals(question.id(), restored.getQuestion().id());
        assertEquals(1, restored.getQuestion().userAnswers().size());
        assertSame(restored, restored.getQuestion().userAnswers().iterator().next());
    }

    @Test
    void mapsEmptyQuizWithoutInventingQuestions() {
        var quiz = QuizFixtures.quiz(QuizState.CREATED);
        assertTrue(mapper.toDomain(mapper.toEntity(quiz)).getQuestions().isEmpty());
    }
}
