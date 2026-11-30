package com.ctorres.pokequiz.support;

import com.ctorres.pokequiz.domain.model.*;
import com.ctorres.pokequiz.domain.model.auth.User;
import java.util.HashSet;
import java.util.UUID;

public final class QuizFixtures {
    private QuizFixtures() {}

    public static QuizState state(com.ctorres.pokequiz.application.usecase.quiz.model.QuizState value) {
        return new QuizState(value.getId(), value.getCode(), value.getCode(), true);
    }

    public static Quiz quiz(com.ctorres.pokequiz.application.usecase.quiz.model.QuizState state) {
        return Quiz.create(state(state), new DifficultLevel(new UUID(0, 20), "NORMAL", true),
                User.create("test-user", "test-password-hash"));
    }

    public static Question question(Quiz quiz) {
        var question = Question.create("Which Pokémon?", true, null, null, quiz,
                new HashSet<>(), new HashSet<>());
        question.answers().add(Answer.create("Pikachu", "option-a", true, true, question));
        question.answers().add(Answer.create("Eevee", "option-b", false, true, question));
        quiz.getQuestions().add(question);
        return question;
    }
}
