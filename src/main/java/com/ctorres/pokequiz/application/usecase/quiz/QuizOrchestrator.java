package com.ctorres.pokequiz.application.usecase.quiz;

import java.util.*;

import com.ctorres.pokequiz.application.annotation.Measured;
import com.ctorres.pokequiz.application.port.in.quiz.complete.CompleteQuizCommand;
import com.ctorres.pokequiz.application.port.in.quiz.complete.CompleteQuizResult;
import com.ctorres.pokequiz.application.port.in.quiz.complete.CompleteQuizUseCase;
import com.ctorres.pokequiz.application.port.in.quiz.create.CreateQuizCommand;
import com.ctorres.pokequiz.application.port.in.quiz.create.CreateQuizResult;
import com.ctorres.pokequiz.application.port.in.quiz.create.CreateQuizUseCase;
import com.ctorres.pokequiz.application.port.in.quiz.generate.GenerateQuizCommand;
import com.ctorres.pokequiz.application.port.in.quiz.generate.GenerateQuizResult;
import com.ctorres.pokequiz.application.port.in.quiz.generate.GenerateQuizUseCase;
import com.ctorres.pokequiz.application.port.in.quiz.getById.GetQuizByIdCommand;
import com.ctorres.pokequiz.application.port.in.quiz.getById.GetQuizByIdResult;
import com.ctorres.pokequiz.application.port.in.quiz.getById.GetQuizByIdUseCase;
import com.ctorres.pokequiz.application.port.out.*;
import com.ctorres.pokequiz.application.usecase.quiz.persistence.QuizStateService;
import com.ctorres.pokequiz.application.usecase.quiz.evaluation.EvaluatableQuestionAssembler;
import com.ctorres.pokequiz.application.usecase.quiz.evaluation.QuizEvaluationCore;
import com.ctorres.pokequiz.application.usecase.quiz.model.EvaluationResult;
import com.ctorres.pokequiz.application.usecase.quiz.model.QuizState;
import com.ctorres.pokequiz.application.usecase.quiz.persistence.QuizContentPersister;
import com.ctorres.pokequiz.domain.exception.DifficultLevelNotFoundException;
import com.ctorres.pokequiz.domain.exception.QuizNotFoundException;
import com.ctorres.pokequiz.domain.model.Quiz;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QuizOrchestrator
        implements CreateQuizUseCase, GetQuizByIdUseCase, GenerateQuizUseCase, CompleteQuizUseCase {
    private final EvaluatableQuestionAssembler evaluatableQuestionAssembler;
    private final QuizContentPersister quizContentPersister;
    private final QuizEvaluationCore quizEvaluationCore;
    private final QuizStateService quizStateService;
    private final UserAnswerAssembler userAnswerAssembler;
    private final UserAnswerRepository userAnswerRepository;
    private final QuizRepository quizRepository;
    private final DifficultLevelRepository difficultLevelRepository;
    private final UserRepository userRepository;
    private final StateRepository stateRepository;
    private final MetricManager metricManager;
    private final LogManager log;

    public QuizOrchestrator(
            EvaluatableQuestionAssembler evaluatableQuestionAssembler,
            QuizEvaluationCore quizEvaluationCore,
            QuizContentPersister quizContentPersister,
            QuizStateService quizStateService,
            UserAnswerAssembler userAnswerAssembler,
            UserAnswerRepository userAnswerRepository,
            QuizRepository quizRepository,
            DifficultLevelRepository difficultLevelRepository,
            UserRepository userRepository,
            StateRepository stateRepository,
            MetricManager metricManager,
            LogManager log) {
        this.evaluatableQuestionAssembler = evaluatableQuestionAssembler;
        this.quizEvaluationCore = quizEvaluationCore;
        this.quizContentPersister = quizContentPersister;
        this.quizStateService = quizStateService;
        this.userAnswerAssembler = userAnswerAssembler;
        this.userAnswerRepository = userAnswerRepository;
        this.quizRepository = quizRepository;
        this.difficultLevelRepository = difficultLevelRepository;
        this.userRepository = userRepository;
        this.stateRepository = stateRepository;
        this.metricManager = metricManager;
        this.log = log;
    }

    @Measured("pokequiz.quiz.creation.duration")
    @Transactional
    public CreateQuizResult createQuiz(CreateQuizCommand command) {
        var user = userRepository.getReferenceById(command.user().id());
        var state = stateRepository.getReferenceById(QuizState.CREATED.getId());
        var difficult = difficultLevelRepository.findById(command.difficultLevelId())
                .orElseThrow(() -> new DifficultLevelNotFoundException(command.difficultLevelId()));
        var quiz = Quiz.create(state, difficult, user);

        var inserted = quizRepository.save(quiz);

        metricManager.incrementAfterCommit(
                "pokequiz.quiz.created",
                Map.of("difficulty", difficult.description())
        );

        log.info("Quiz creation staged: quizId={}, difficulty={}; awaiting commit",
                inserted.getId(), difficult.description());

        return new CreateQuizResult(inserted.getId());
    }

    @Measured("pokequiz.quiz.get.duration")
    public GetQuizByIdResult getQuizById(GetQuizByIdCommand command) {

        if (command.quizId() == null) {
            throw new IllegalArgumentException("Invalid quizId field.");
        }

        final var quiz = quizRepository
                .findQuizWithQuestionsAndAnswersByIdAndUserId(command.quizId(), command.user().id())
                .orElseThrow(() -> new QuizNotFoundException(command.quizId()));

        if (quiz.getState().code().equals(QuizState.COMPLETED.getCode())) {
            var toEvaluate = evaluatableQuestionAssembler.assemble(quiz.getQuestions());
            var evaluation = quizEvaluationCore.processQuizResult(toEvaluate);

            return new GetQuizByIdResult(
                    quiz,
                    EvaluationResult.of(evaluation.result(), evaluation.score())
            );
        }

        return new GetQuizByIdResult(quiz, null);
    }

    @Measured("pokequiz.quiz.generation.duration")
    @Transactional(propagation = Propagation.NEVER)
    public GenerateQuizResult generateAndSaveContent(GenerateQuizCommand command) {
        final UUID quizId = command.quizId();
        final int questionsQuantity = command.questionsQuantity();

        if (quizId == null) {
            throw new IllegalArgumentException("Invalid quizId field.");
        }

        if (questionsQuantity <= 0) {
            throw new IllegalArgumentException("Invalid questionsQuantity field.");
        }

        final var quiz = quizRepository
                .findQuizByIdAndUserId(command.quizId(), command.user().id())
                .orElseThrow(() -> new QuizNotFoundException(quizId));

        var insertedQuestions = quizContentPersister
                .createAndSaveQuizContent(quiz, questionsQuantity, command.locale());

        metricManager.recordValue(
                "pokequiz.quiz.questions",
                insertedQuestions.size(),
                Map.of()
        );

        quiz.getQuestions().addAll(insertedQuestions);

        metricManager.increment(
                "pokequiz.quiz.generated",
                Map.of("difficulty", quiz.getDifficultLevel().description())
        );

        return new GenerateQuizResult(quiz, null);
    }

    @Measured("pokequiz.quiz.completion.duration")
    @Transactional
    public CompleteQuizResult completeQuizAnswers(CompleteQuizCommand command) {
        final var quizId = command.quizId();
        final var userAnswerDtos = command.userAnswers();

        if (quizId == null) {
            throw new IllegalArgumentException("Invalid quizId field.");
        }

        if (userAnswerDtos == null || userAnswerDtos.isEmpty()) {
            throw new IllegalArgumentException("Invalid answers field.");
        }

        final var quiz = quizRepository
                .findQuizWithQuestionsAndAnswersByIdAndUserId(quizId, command.user().id())
                .orElseThrow(() -> new QuizNotFoundException(quizId));

        var isQuizCompleted = quiz.getState().code().equals(QuizState.COMPLETED.getCode());

        if (isQuizCompleted) {
            log.debug("Returning existing quiz result: quizId={}", quizId);
            return getQuizResult(quiz);
        }

        quizStateService.markInProgress(quiz);
        final var questionsById = userAnswerAssembler.questionsById(quiz.getQuestions());

        final var userAnswersByQuestionId = userAnswerAssembler
                .createUserAnswersByQuestionId(command.userAnswers(), questionsById);

        userAnswerAssembler.validateAllAnswered(questionsById.keySet(), userAnswersByQuestionId.keySet());
        userAnswerAssembler.applyToQuiz(quiz, userAnswersByQuestionId);
        userAnswerRepository.saveAll(new ArrayList<>(userAnswersByQuestionId.values()));
        quizStateService.markCompleted(quiz);

        metricManager.incrementAfterCommit(
                "pokequiz.quiz.completed",
                Map.of("difficulty", quiz.getDifficultLevel().description())
        );

        CompleteQuizResult result = getQuizResult(quiz);

        metricManager.recordValueAfterCommit(
                "pokequiz.quiz.score",
                result.result().score(),
                Map.of("difficulty", result.quiz().getDifficultLevel().description())
        );

        log.info("Quiz completion staged: quizId={}, answers={}, score={}; awaiting commit",
                quizId, userAnswersByQuestionId.size(), result.result().score());

        return result;
    }

    private CompleteQuizResult getQuizResult(Quiz quiz) {
        var toEvaluate = evaluatableQuestionAssembler.assemble(quiz.getQuestions());
        var evaluation = quizEvaluationCore.processQuizResult(toEvaluate);
        return new CompleteQuizResult(
                quiz,
                EvaluationResult.of(evaluation.result(), evaluation.score())
        );
    }
}