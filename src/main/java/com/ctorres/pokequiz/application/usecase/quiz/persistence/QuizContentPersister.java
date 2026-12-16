package com.ctorres.pokequiz.application.usecase.quiz.persistence;

import com.ctorres.pokequiz.application.annotation.Measured;
import com.ctorres.pokequiz.application.port.out.LogManager;
import com.ctorres.pokequiz.application.usecase.quiz.exception.QuestionQuantityException;
import com.ctorres.pokequiz.domain.model.Answer;
import com.ctorres.pokequiz.domain.model.Question;
import com.ctorres.pokequiz.domain.model.Quiz;
import com.ctorres.pokequiz.application.usecase.quiz.exception.GenerationModuleException;
import com.ctorres.pokequiz.application.usecase.quiz.QuestionService;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
public class QuizContentPersister {
    private final QuestionService questionService;
    private final QuizStateService quizStateService;
    private final QuestionPersister questionPersister;
    private final LogManager log;

    public QuizContentPersister(
            QuestionService questionService,
            QuizStateService quizStateService,
            QuestionPersister questionPersister,
            LogManager log) {
        this.questionService = questionService;
        this.quizStateService = quizStateService;
        this.questionPersister = questionPersister;
        this.log = log;
    }

    private List<Question> createQuizContent(Quiz quiz, int questionsQuantity, Locale locale) {

        final var generated = questionService.generateQuestions(questionsQuantity, locale);

        if (generated.isEmpty()) {
            throw new GenerationModuleException("An error occurred generating questions and answers.");
        }

        return generated.stream().map(item -> {

            Question question = Question.create(
                    item.question().description(),
                    true,
                    item.question().pokemonFrontImage(),
                    item.question().pokemonBackImage(),
                    quiz,
                    new HashSet<>(),
                    new HashSet<>()
            );

            var answers = item.answers().stream()
                    .map(answer -> Answer.create(
                            answer.description(),
                            answer.canonicalKey(),
                            answer.correct(),
                            true,
                            question
                    ))
                    .collect(Collectors.toSet());

            question.answers().addAll(answers);
            return question;

        }).toList();
    }

    @Measured("pokequiz.quiz.content.persistence")
    public Collection<Question> createAndSaveQuizContent(Quiz quiz, int questionsQuantity, Locale locale) {
        quizStateService.claimGenerating(quiz);
        log.info("Quiz generation claimed: quizId={}, requestedQuestions={}",
                quiz.getId(), questionsQuantity);
        String phase = "generation";
        Collection<Question> saved;
        try {
            Collection<Question> questions = createQuizContent(quiz, questionsQuantity, locale);
            phase = "persistence";
            log.debug("Quiz content assembled: quizId={}, questions={}", quiz.getId(), questions.size());
            saved = questionPersister.save(quiz, questions);
        } catch (RuntimeException e) {
            if (e instanceof QuestionQuantityException) {
                log.warn("Quiz generation rejected: quizId={}, requestedQuestions={}",
                        quiz.getId(), questionsQuantity);
            } else {
                log.error("Quiz content operation failed: quizId={}, phase={}", quiz.getId(), phase, e);
            }
            quizStateService.markGeneratingError(quiz);
            log.info("Quiz marked as GENERATING_ERROR: quizId={}", quiz.getId());
            throw e;
        }
        log.info("Quiz content persisted: quizId={}, questions={}, state=READY",
                quiz.getId(), saved.size());
        return saved;
    }
}
