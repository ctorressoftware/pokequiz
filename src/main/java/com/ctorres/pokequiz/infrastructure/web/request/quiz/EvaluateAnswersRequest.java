package com.ctorres.pokequiz.infrastructure.web.request.quiz;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.Collection;
import java.util.UUID;

public record EvaluateAnswersRequest(
        @NotNull(message = "QuizId cannot be null") UUID quizId,
        @NotEmpty(message = "Invalid answers field") Collection<@Valid UserAnswerDtoRequest> answers
) {
    @JsonCreator
    public EvaluateAnswersRequest(
            @JsonProperty("quizId") UUID quizId,
            @JsonProperty("answers") Collection<UserAnswerDtoRequest> answers) {
        this.quizId = quizId;
        this.answers = answers;
    }

    @Override
    public UUID quizId() {
        return quizId;
    }

    @Override
    public Collection<UserAnswerDtoRequest> answers() {
        return answers;
    }
}
