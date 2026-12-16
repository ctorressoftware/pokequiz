package com.ctorres.pokequiz.application.usecase.quiz.persistence;

import com.ctorres.pokequiz.application.port.out.LogManager;
import com.ctorres.pokequiz.application.port.out.QuizRepository;
import com.ctorres.pokequiz.application.port.out.StateRepository;
import com.ctorres.pokequiz.domain.model.Quiz;
import com.ctorres.pokequiz.application.usecase.quiz.model.QuizState;
import com.ctorres.pokequiz.application.usecase.quiz.exception.QuizInvalidStateGenerationException;
import com.ctorres.pokequiz.application.usecase.quiz.exception.QuizInvalidStateTransitionException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QuizStateService {
    private final QuizRepository quizRepository;
    private final StateRepository stateRepository;
    private final LogManager log;

    public QuizStateService(QuizRepository quizRepository, StateRepository stateRepository, LogManager log) {
        this.quizRepository = quizRepository;
        this.stateRepository = stateRepository;
        this.log = log;
    }

    @Transactional
    public void claimGenerating(Quiz quiz) {
        var created = stateRepository.getReferenceById(QuizState.CREATED.getId());
        var generating = stateRepository.getReferenceById(QuizState.GENERATING.getId());
        var claimed = quizRepository.compareAndSetState(quiz.getId(), generating, created);
        if (claimed == 0) {
            log.warn("Quiz state transition rejected: quizId={}, expected=CREATED, target=GENERATING", quiz.getId());
            throw new QuizInvalidStateGenerationException(quiz.getId());
        }
        quiz.setState(generating);
        log.debug("Quiz state update staged: quizId={}, from=CREATED, to=GENERATING", quiz.getId());
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void markReady(Quiz quiz) {
        var generating = stateRepository.getReferenceById(QuizState.GENERATING.getId());
        var ready = stateRepository.getReferenceById(QuizState.READY.getId());
        var claimed = quizRepository.compareAndSetState(quiz.getId(), ready, generating);
        if (claimed == 0) {
            log.warn("Quiz state transition rejected: quizId={}, expected=GENERATING, target=READY", quiz.getId());
            throw new QuizInvalidStateTransitionException(quiz.getId());
        }
        quiz.setState(ready);
        log.debug("Quiz state update staged: quizId={}, from=GENERATING, to=READY", quiz.getId());
    }

    public void markInProgress(Quiz quiz) {
        var ready = stateRepository.getReferenceById(QuizState.READY.getId());
        var inProgress = stateRepository.getReferenceById(QuizState.IN_PROGRESS.getId());
        var claimed = quizRepository.compareAndSetState(quiz.getId(), inProgress, ready);
        if (claimed == 0) {
            log.warn("Quiz state transition rejected: quizId={}, expected=READY, target=IN_PROGRESS", quiz.getId());
            throw new QuizInvalidStateTransitionException(quiz.getId());
        }
        quiz.setState(inProgress);
        log.debug("Quiz state update staged: quizId={}, from=READY, to=IN_PROGRESS", quiz.getId());
    }

    public void markCompleted(Quiz quiz) {
        var inProgress = stateRepository.getReferenceById(QuizState.IN_PROGRESS.getId());
        var completed = stateRepository.getReferenceById(QuizState.COMPLETED.getId());
        var claimed = quizRepository.compareAndSetState(quiz.getId(), completed, inProgress);
        if (claimed == 0) {
            log.warn("Quiz state transition rejected: quizId={}, expected=IN_PROGRESS, target=COMPLETED", quiz.getId());
            throw new QuizInvalidStateTransitionException(quiz.getId());
        }
        quiz.setState(completed);
        log.debug("Quiz state update staged: quizId={}, from=IN_PROGRESS, to=COMPLETED", quiz.getId());
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void markGeneratingError(Quiz quiz) {
        var generating = stateRepository.getReferenceById(QuizState.GENERATING.getId());
        var generatingError = stateRepository.getReferenceById(QuizState.GENERATING_ERROR.getId());
        var claimed = quizRepository.compareAndSetState(quiz.getId(), generatingError, generating);
        if (claimed == 0) {
            log.warn("Quiz state transition rejected: quizId={}, expected=GENERATING, target=GENERATING_ERROR", quiz.getId());
            throw new QuizInvalidStateTransitionException(quiz.getId());
        }
        quiz.setState(generatingError);
        log.debug("Quiz state update staged: quizId={}, from=GENERATING, to=GENERATING_ERROR", quiz.getId());
    }
}
