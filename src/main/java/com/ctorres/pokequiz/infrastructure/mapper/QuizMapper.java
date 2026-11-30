package com.ctorres.pokequiz.infrastructure.mapper;

import com.ctorres.pokequiz.application.usecase.quiz.model.EvaluationResult;
import com.ctorres.pokequiz.domain.model.Quiz;
import com.ctorres.pokequiz.infrastructure.persistence.entity.QuizEntity;
import com.ctorres.pokequiz.infrastructure.web.api.ApiResponse;
import com.ctorres.pokequiz.infrastructure.web.response.quiz.*;
import org.jspecify.annotations.NonNull;
import org.springframework.http.ResponseEntity;

import java.util.stream.Collectors;

public final class QuizMapper {
    private final QuizGraphMapper graph = new QuizGraphMapper();

    public Quiz map(QuizEntity entity) {
        return graph.toDomain(entity);
    }

    public QuizEntity map(Quiz domain) {
        return graph.toEntity(domain);
    }

    @NonNull
    public ResponseEntity<ApiResponse<QuizResponse>> buildQuizResponse(Quiz quiz, EvaluationResult result) {
        return ResponseEntity.ok(ApiResponse.success(new QuizResponse(
                new QuizDto(
                        quiz.getId(),
                        quiz.getStartDate(),
                        quiz.getEndDate(),
                        quiz.getState(),
                        quiz.getDifficultLevel(),
                        quiz.getQuestions().stream()
                                .map(q -> new QuestionDto(
                                        q.id(),
                                        q.description(),
                                        q.frontImageUrl(),
                                        q.backImageUrl(),
                                        q.answers().stream().map(a -> new AnswerDto(
                                                a.getDescription(),
                                                a.getCanonicalKey()
                                        )).collect(Collectors.toSet()),
                                        q.userAnswers().stream().map(ua -> new UserAnswerDto(
                                                ua.getQuestion().id(),
                                                ua.getDescription(),
                                                ua.getCanonicalKey()
                                        )).collect(Collectors.toSet())
                                )).collect(Collectors.toSet()),
                        quiz.getUser().username()
                ),
                result
        )));
    }
}