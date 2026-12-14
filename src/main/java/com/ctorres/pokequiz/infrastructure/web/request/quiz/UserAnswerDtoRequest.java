package com.ctorres.pokequiz.infrastructure.web.request.quiz;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record UserAnswerDtoRequest(
        @NotNull(message = "questionId cannot be null")
        UUID questionId,
        @NotBlank(message = "description field is invalid")
        @Size(max = 100, message = "description field is too long")
        String description,
        @NotBlank(message = "value field is invalid")
        @Size(max = 100, message = "value field is too long")
        String value
) {
    @JsonCreator
    public UserAnswerDtoRequest(
            @JsonProperty("questionId") UUID questionId,
            @JsonProperty("description") String description,
            @JsonProperty("value") String value) {
        this.questionId = questionId;
        this.description = description;
        this.value = value;
    }

    @Override
    public UUID questionId() {
        return questionId;
    }

    @Override
    public String description() {
        return description;
    }

    @Override
    public String value() {
        return value;
    }
}
