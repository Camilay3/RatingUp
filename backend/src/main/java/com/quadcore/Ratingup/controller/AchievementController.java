package com.quadcore.Ratingup.controller;

import com.quadcore.Ratingup.dto.achievement.AchievementResponseDTO;
import com.quadcore.Ratingup.dto.achievement.UserAchievementResponseDTO;
import com.quadcore.Ratingup.enums.AchievementCategory;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.service.AchievementService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/achievement")
public class AchievementController {
    private final AchievementService achievementService;

    public AchievementController(AchievementService achievementService) {
        this.achievementService = achievementService;
    }

    @GetMapping
    public ResponseEntity<List<AchievementResponseDTO>> getAllAchievements(
            @RequestParam(required = false) AchievementCategory category
    ) {
        return ResponseEntity.ok(achievementService.listAchievements(category));
    }

    @GetMapping("/{code}")
    public ResponseEntity<AchievementResponseDTO> getAchievementByCode(@PathVariable String code) {
        return ResponseEntity.ok(achievementService.getAchievementByCode(code));
    }

    @GetMapping("/me")
    public ResponseEntity<List<UserAchievementResponseDTO>> getMyUserAchievement(
            @AuthenticationPrincipal User user
    ) {
        if (user == null) {
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(achievementService.getUserAchievements(user.getId(), false));
    }

    @GetMapping("/users/{userId}")
    public ResponseEntity<List<UserAchievementResponseDTO>> getOtherUserAchievement(
            @PathVariable Long userId,
            @RequestParam(required = false, defaultValue = "true") boolean onlyCompleted
    ) {
        return ResponseEntity.ok(achievementService.getUserAchievements(userId, onlyCompleted));
    }
}
