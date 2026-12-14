package com.ctorres.pokequiz.infrastructure.web.request.quiz;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.Collection;

public record EvaluateAnswersRequest(
        @NotEmpty(message = "Invalid answers field")
        Collection<@Valid UserAnswerDtoRequest> answers
) {
    @JsonCreator
    public EvaluateAnswersRequest(@JsonProperty("answers") Collection<UserAnswerDtoRequest> answers) {
        this.answers = answers;
    }

    @Override
    public Collection<UserAnswerDtoRequest> answers() {
        return answers;
    }
}
