package com.ctorres.pokequiz.infrastructure.web;

import com.ctorres.pokequiz.application.port.in.quiz.complete.CompleteQuizCommand;
import com.ctorres.pokequiz.application.port.in.quiz.complete.CompleteQuizResult;
import com.ctorres.pokequiz.application.port.in.quiz.create.CreateQuizCommand;
import com.ctorres.pokequiz.application.port.in.quiz.generate.GenerateQuizCommand;
import com.ctorres.pokequiz.application.port.in.quiz.generate.GenerateQuizResult;
import com.ctorres.pokequiz.application.port.in.quiz.getById.GetQuizByIdCommand;
import com.ctorres.pokequiz.application.port.in.quiz.getById.GetQuizByIdResult;
import com.ctorres.pokequiz.application.usecase.quiz.model.SubmittedUserAnswer;
import com.ctorres.pokequiz.infrastructure.mapper.QuizMapper;
import com.ctorres.pokequiz.infrastructure.mapper.UserMapper;
import com.ctorres.pokequiz.infrastructure.web.api.ApiResponse;
import com.ctorres.pokequiz.infrastructure.web.request.quiz.CreateQuizRequest;
import com.ctorres.pokequiz.infrastructure.web.request.quiz.EvaluateAnswersRequest;
import com.ctorres.pokequiz.infrastructure.web.request.quiz.GenerateQuizContentRequest;
import com.ctorres.pokequiz.infrastructure.web.response.quiz.*;
import com.ctorres.pokequiz.application.usecase.quiz.QuizOrchestrator;
import com.ctorres.pokequiz.infrastructure.security.AuthUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/quizzes")
@Tag(name = "Quiz managing", description = "Endpoints for managing quiz operations")
public class QuizController {
    private final QuizOrchestrator quizOrchestrator;
    private final UserMapper userMapper;
    private final QuizMapper mapper;

    public QuizController(QuizOrchestrator quizOrchestrator) {
        this.quizOrchestrator = quizOrchestrator;
        this.userMapper = new UserMapper();
        this.mapper = new QuizMapper();
    }

    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Quiz created successfully")
    })
    @Operation(
            summary = "Create a new quiz",
            description = "Creates a quiz in CREATED status. This is the initial step before generating quiz questions and answers."
    )
    @PreAuthorize("hasRole('USER')")
    @PostMapping
    public ResponseEntity<ApiResponse<CreateQuizResponse>> createQuiz(
            @RequestBody CreateQuizRequest request,
            @AuthenticationPrincipal AuthUser user) {
        var result = quizOrchestrator.createQuiz(new CreateQuizCommand(
                request.getDifficultLevelId(),
                userMapper.map(user)
        ));

        return ResponseEntity
                .created(URI.create("/quizzes/" + result.quizId()))
                .body(ApiResponse.success(
                        new CreateQuizResponse(result.quizId()))
                );
    }

    @Operation(
            summary = "Generate quiz contents",
            description = """
                    Generates random questions and answers for an existing quiz.

                    **State transitions:**
                    - **GENERATING:** While content generation is in progress.
                    - **READY:** When generation succeeds.
                    - **GENERATING_ERROR:** If generation fails.
                    """
    )
    @PreAuthorize("hasRole('USER')")
    @PostMapping("/{quizId}/generation")
    public ResponseEntity<ApiResponse<QuizResponse>> generateAndSaveContent(
            @PathVariable @NotNull(message = "QuizId cannot be null") UUID quizId,
            @RequestBody GenerateQuizContentRequest request,
            @RequestHeader(name = "Accept-Language", required = false) Locale locale,
            @AuthenticationPrincipal AuthUser user) {
        GenerateQuizCommand command = new GenerateQuizCommand(
                quizId,
                request.questionsQuantity(),
                locale,
                userMapper.map(user)
        );

        GenerateQuizResult result = quizOrchestrator.generateAndSaveContent(command);

        return mapper.buildQuizResponse(result.quiz(), result.result());
    }

    @Operation(
            summary = "Get quiz by ID",
            description = "Retrieves a quiz with its contents by its UUID"
    )
    @PreAuthorize("hasRole('USER')")
    @GetMapping("/{quizId}")
    public ResponseEntity<ApiResponse<QuizResponse>> getQuizById(
            @Parameter(description = "Unique identifier of the quiz", example = "550e8400-e29b-41d4-a716-446655440000")
            @PathVariable UUID quizId,
            @AuthenticationPrincipal AuthUser user) {
        GetQuizByIdCommand command = new GetQuizByIdCommand(
                quizId,
                userMapper.map(user)
        );

        GetQuizByIdResult result = quizOrchestrator.getQuizById(command);

        return mapper.buildQuizResponse(result.quiz(), result.result());
    }

    @Operation(
            summary = "Submit quiz answers",
            description = "Submits the user's answers for evaluation, saves the results, and returns the completed quiz with its score."
    )
    @PreAuthorize("hasRole('USER')")
    @PostMapping("/{quizId}/completion")
    public ResponseEntity<ApiResponse<QuizResponse>> completeQuizAnswers(
            @PathVariable @NotNull(message = "QuizId cannot be null") UUID quizId,
            @Valid @RequestBody EvaluateAnswersRequest request,
            @AuthenticationPrincipal AuthUser user) {
        CompleteQuizResult result = quizOrchestrator
                .completeQuizAnswers(new CompleteQuizCommand(quizId, request.answers().stream()
                        .map(u -> new SubmittedUserAnswer(
                                u.questionId(),
                                u.description(),
                                u.value()
                        )).collect(Collectors.toSet()),
                        userMapper.map(user)
                ));

        return mapper.buildQuizResponse(result.quiz(), result.result());
    }
}
