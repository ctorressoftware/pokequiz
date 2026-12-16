package com.ctorres.pokequiz.application.usecase.quiz.persistence;

import com.ctorres.pokequiz.application.port.out.LogManager;
import com.ctorres.pokequiz.application.port.out.QuizRepository;
import com.ctorres.pokequiz.application.port.out.StateRepository;
import com.ctorres.pokequiz.application.usecase.quiz.exception.*;
import com.ctorres.pokequiz.application.usecase.quiz.model.QuizState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static com.ctorres.pokequiz.support.QuizFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class QuizStateServiceTest {
    private final QuizRepository quizzes = mock(QuizRepository.class);
    private final StateRepository states = mock(StateRepository.class);
    private final LogManager log = mock(LogManager.class);
    private final QuizStateService service = new QuizStateService(quizzes, states, log);

    @BeforeEach void setupStates() {
        for (var state : QuizState.values()) {
            when(states.getReferenceById(state.getId())).thenReturn(state(state));
        }
    }

    @Test void successfulClaimUpdatesDomainState() {
        var quiz = quiz(QuizState.CREATED);
        when(quizzes.compareAndSetState(quiz.getId(), state(QuizState.GENERATING), state(QuizState.CREATED))).thenReturn(1);
        service.claimGenerating(quiz);
        assertEquals(state(QuizState.GENERATING), quiz.getState());
    }

    @Test void rejectedClaimLeavesDomainStateUnchanged() {
        var quiz = quiz(QuizState.CREATED);
        assertThrows(QuizInvalidStateGenerationException.class, () -> service.claimGenerating(quiz));
        assertEquals(state(QuizState.CREATED), quiz.getState());
        verify(quizzes).compareAndSetState(quiz.getId(), state(QuizState.GENERATING), state(QuizState.CREATED));
        verify(log).warn("Quiz state transition rejected: quizId={}, expected=CREATED, target=GENERATING", quiz.getId());
    }

    @Test void successfulReadyTransitionUpdatesDomainState() {
        var quiz = quiz(QuizState.GENERATING);
        when(quizzes.compareAndSetState(quiz.getId(), state(QuizState.READY), state(QuizState.GENERATING))).thenReturn(1);
        service.markReady(quiz);
        assertEquals(state(QuizState.READY), quiz.getState());
    }

    @Test void rejectedReadyTransitionLeavesDomainStateUnchanged() {
        var quiz = quiz(QuizState.GENERATING);
        assertThrows(QuizInvalidStateTransitionException.class, () -> service.markReady(quiz));
        assertEquals(state(QuizState.GENERATING), quiz.getState());
    }

    @Test void successfulFailureTransitionUpdatesDomainState() {
        var quiz = quiz(QuizState.GENERATING);
        when(quizzes.compareAndSetState(quiz.getId(), state(QuizState.GENERATING_ERROR), state(QuizState.GENERATING))).thenReturn(1);
        service.markGeneratingError(quiz);
        assertEquals(state(QuizState.GENERATING_ERROR), quiz.getState());
    }
}
