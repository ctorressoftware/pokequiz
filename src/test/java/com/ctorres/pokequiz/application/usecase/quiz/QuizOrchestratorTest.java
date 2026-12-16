package com.ctorres.pokequiz.application.usecase.quiz;

import com.ctorres.pokequiz.application.port.in.quiz.complete.CompleteQuizCommand;
import com.ctorres.pokequiz.application.port.in.quiz.create.CreateQuizCommand;
import com.ctorres.pokequiz.application.port.in.quiz.generate.GenerateQuizCommand;
import com.ctorres.pokequiz.application.port.in.quiz.getById.GetQuizByIdCommand;
import com.ctorres.pokequiz.application.port.out.*;
import com.ctorres.pokequiz.application.usecase.quiz.evaluation.*;
import com.ctorres.pokequiz.application.usecase.quiz.model.*;
import com.ctorres.pokequiz.application.usecase.quiz.persistence.*;
import com.ctorres.pokequiz.domain.exception.*;
import com.ctorres.pokequiz.domain.model.Question;
import com.ctorres.pokequiz.domain.model.Quiz;
import com.ctorres.pokequiz.domain.model.UserAnswer;
import org.junit.jupiter.api.Test;
import java.util.*;
import static com.ctorres.pokequiz.support.QuizFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

class QuizOrchestratorTest {
    private final QuizRepository quizzes = mock(QuizRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final StateRepository states = mock(StateRepository.class);
    private final DifficultLevelRepository difficulties = mock(DifficultLevelRepository.class);
    private final UserAnswerRepository answers = mock(UserAnswerRepository.class);
    private final QuizContentPersister content = mock(QuizContentPersister.class);
    private final QuizStateService transitions = mock(QuizStateService.class);
    private final MetricManager metricManager = mock(MetricManager.class);
    private final LogManager log = mock(LogManager.class);
    private final QuizOrchestrator orchestrator = new QuizOrchestrator(
            new EvaluatableQuestionAssembler(),
            new QuizEvaluationCore(),
            content,
            transitions,
            new UserAnswerAssembler(),
            answers,
            quizzes,
            difficulties,
            users,
            states,
            metricManager,
            log
    );

    @Test
    void createsQuizWithRequestedDifficultyAndOwner() {
        var fixture = quiz(QuizState.CREATED);
        when(users.getReferenceById(fixture.getUser().id())).thenReturn(fixture.getUser());
        when(states.getReferenceById(QuizState.CREATED.getId())).thenReturn(fixture.getState());
        when(difficulties.findById(fixture.getDifficultLevel().id())).thenReturn(Optional.of(fixture.getDifficultLevel()));
        when(quizzes.save(any(Quiz.class))).thenAnswer(invocation -> invocation.getArgument(0));
        var result = orchestrator.createQuiz(new CreateQuizCommand(fixture.getDifficultLevel().id(), fixture.getUser()));
        verify(quizzes).save(argThat(q -> q.getId().equals(result.quizId())
                && q.getUser().equals(fixture.getUser()) && q.getState().equals(fixture.getState())
                && q.getDifficultLevel().equals(fixture.getDifficultLevel())));
    }

    @Test
    void rejectsUnknownDifficultyWithoutSaving() {
        var q = quiz(QuizState.CREATED);
        when(difficulties.findById(q.getDifficultLevel().id())).thenReturn(Optional.empty());
        assertThrows(DifficultLevelNotFoundException.class,
                () -> orchestrator.createQuiz(new CreateQuizCommand(q.getDifficultLevel().id(), q.getUser())));
        verify(quizzes, never()).save(any());
    }

    @Test
    void returnsUncompletedQuizWithoutEvaluation() {
        var q = quiz(QuizState.READY);
        stubLoaded(q);
        var result = orchestrator.getQuizById(new GetQuizByIdCommand(q.getId(), q.getUser()));
        assertSame(q, result.quiz());
        assertNull(result.result());
    }

    @Test
    void rejectsQuizNotOwnedByCaller() {
        var q = quiz(QuizState.READY);
        var other = quiz(QuizState.READY).getUser();
        when(quizzes.findQuizWithQuestionsAndAnswersByIdAndUserId(q.getId(), other.id())).thenReturn(Optional.empty());
        assertThrows(QuizNotFoundException.class, () -> orchestrator.getQuizById(new GetQuizByIdCommand(q.getId(), other)));
        verify(quizzes).findQuizWithQuestionsAndAnswersByIdAndUserId(q.getId(), other.id());
    }

    @Test
    void rejectsInvalidQuantityBeforeAccessingRepository() {
        var q = quiz(QuizState.CREATED);
        assertThrows(IllegalArgumentException.class, () -> orchestrator.generateAndSaveContent(
                new GenerateQuizCommand(q.getId(), 0, Locale.ENGLISH, q.getUser())));
        verifyNoInteractions(quizzes, content);
    }

    @Test
    void attachesGeneratedQuestionsToQuiz() {
        var q = quiz(QuizState.CREATED);
        Question generated = question(q);
        q.getQuestions().clear();
        when(quizzes.findQuizByIdAndUserId(q.getId(), q.getUser().id())).thenReturn(Optional.of(q));
        when(content.createAndSaveQuizContent(q, 1, Locale.ENGLISH)).thenReturn(List.of(generated));
        var result = orchestrator.generateAndSaveContent(new GenerateQuizCommand(q.getId(), 1, Locale.ENGLISH, q.getUser()));
        assertEquals(Set.of(generated), result.quiz().getQuestions());
        assertNull(result.result());
    }

    @Test
    void rejectsGenerationForMissingQuiz() {
        var q = quiz(QuizState.CREATED);
        when(quizzes.findQuizByIdAndUserId(q.getId(), q.getUser().id())).thenReturn(Optional.empty());
        assertThrows(QuizNotFoundException.class, () -> orchestrator.generateAndSaveContent(
                new GenerateQuizCommand(q.getId(), 1, Locale.ENGLISH, q.getUser())));
        verifyNoInteractions(content);
    }

    @Test
    void completesAndEvaluatesMixedAnswers() {
        var q = quiz(QuizState.READY);
        var first = question(q);
        var second = question(q);
        stubLoaded(q);
        var result = orchestrator.completeQuizAnswers(new CompleteQuizCommand(q.getId(), List.of(
                new SubmittedUserAnswer(first.id(), "Pikachu", "option-a"),
                new SubmittedUserAnswer(second.id(), "Eevee", "option-b")), q.getUser()));
        assertEquals(50.0, result.result().score());
        assertEquals(Map.of(first.id(), true, second.id(), false), result.result().result());
        var order = inOrder(transitions, answers);
        order.verify(transitions).markInProgress(q);
        order.verify(answers).saveAll(argThat(values -> values.size() == 2));
        order.verify(transitions).markCompleted(q);
    }

    @Test
    void incompleteSubmissionDoesNotSaveOrMarkCompleted() {
        var q = quiz(QuizState.READY);
        var first = question(q);
        question(q);
        stubLoaded(q);
        assertThrows(IllegalArgumentException.class, () -> orchestrator.completeQuizAnswers(
                new CompleteQuizCommand(q.getId(), List.of(new SubmittedUserAnswer(first.id(), "Pikachu", "option-a")), q.getUser())));
        verifyNoInteractions(answers);
        verify(transitions, never()).markCompleted(any());
    }

    @Test
    void completedQuizReturnsExistingResultWithoutWritingAgain() {
        var q = quiz(QuizState.COMPLETED);
        var question = question(q);
        question.setSingleUserAnswer(new UserAnswer(UUID.randomUUID(), "Pikachu", "option-a", true, question));
        stubLoaded(q);
        var result = orchestrator.completeQuizAnswers(new CompleteQuizCommand(q.getId(),
                List.of(new SubmittedUserAnswer(question.id(), "Eevee", "option-b")), q.getUser()));
        assertEquals(100.0, result.result().score());
        verifyNoInteractions(transitions, answers);
    }

    private void stubLoaded(Quiz quiz) {
        when(quizzes.findQuizWithQuestionsAndAnswersByIdAndUserId(quiz.getId(), quiz.getUser().id()))
                .thenReturn(Optional.of(quiz));
    }
}
