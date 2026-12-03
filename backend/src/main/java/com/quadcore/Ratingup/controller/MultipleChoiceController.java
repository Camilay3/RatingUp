package com.quadcore.Ratingup.controller;

import com.quadcore.Ratingup.dto.board.QuizAnswerRequestDTO;
import com.quadcore.Ratingup.dto.board.QuizAnswerResultDTO;
import com.quadcore.Ratingup.dto.board.QuizResponseDTO;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.service.MultipleChoiceService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Quiz", description = "Endpoints para questões de múltipla escolha")
@RequestMapping("/multiple-choice")
@RestController
@RequiredArgsConstructor
public class MultipleChoiceController {

    private final MultipleChoiceService multipleChoiceService;

    @GetMapping("/session/quiz/{subtopicId}")
    public ResponseEntity<QuizResponseDTO> getQuiz(@PathVariable("subtopicId") Long subtopicId) {
        return ResponseEntity.ok(multipleChoiceService.getQuiz(subtopicId));
    }

    @PostMapping("/session/quiz/answer")
    public ResponseEntity<QuizAnswerResultDTO> answerQuiz(
            @AuthenticationPrincipal User user,
            @RequestBody @Valid QuizAnswerRequestDTO dto
    ) {
        QuizAnswerResultDTO result = user == null
                ? multipleChoiceService.answerQuiz(dto)
                : multipleChoiceService.answerQuiz(dto, user.getId());
        return ResponseEntity.ok(result);
    }
}