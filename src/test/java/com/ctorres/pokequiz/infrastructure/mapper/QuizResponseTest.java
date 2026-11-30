package com.ctorres.pokequiz.infrastructure.mapper;

import com.ctorres.pokequiz.application.usecase.quiz.model.QuizState;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import static com.ctorres.pokequiz.support.QuizFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class QuizResponseTest {
    @Test void responseDoesNotSerializeDomainBackReferencesOrPasswordHash() {
        var quiz = quiz(QuizState.READY);
        var question = question(quiz);
        var response = new QuizMapper().buildQuizResponse(quiz, null);
        var mapper = JsonMapper.builder().build();
        var root = mapper.readTree(mapper.writeValueAsString(response.getBody()));
        var data = root.path("data").path("quiz");
        assertEquals(quiz.getId().toString(), data.path("id").asString());
        assertEquals("test-user", data.path("username").asString());
        assertFalse(data.has("user"));
        var questionJson = data.path("questions").get(0);
        assertEquals(question.id().toString(), questionJson.path("id").asString());
        assertFalse(questionJson.has("quiz"));
        assertEquals(2, questionJson.path("answers").size());
        for (var answer : questionJson.path("answers")) {
            assertFalse(answer.has("correct"));
            assertFalse(answer.has("question"));
            assertTrue(answer.has("value"));
        }
        assertFalse(root.toString().contains("test-password-hash"));
    }
}
