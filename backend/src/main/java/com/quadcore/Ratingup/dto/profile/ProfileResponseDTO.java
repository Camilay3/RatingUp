package com.quadcore.Ratingup.dto.profile;

import com.quadcore.Ratingup.enums.Roles;
import com.quadcore.Ratingup.model.profile.User;

import java.time.LocalDateTime;

public record ProfileResponseDTO(
        Long id,
        String name,
        String nickname,
        String email,
        String telefone,
        Roles role,
        LocalDateTime creationDate,
        String avatarUrl,
        int experience,
        boolean active,
        boolean blocked,
        LocalDateTime deletedAt,
        String activeTitle
) {
    public ProfileResponseDTO(User user) {
        this(
                user.getId(),
                user.getName(),
                user.getNickname(),
                user.getEmail(),
                user.getTelefone(),
                user.getRole(),
                user.getCreationDate(),
                user.getAvatarurl(),
                user.getExperience(),
                user.isActive(),
                user.isBlocked(),
                user.getDeletedAt(),
                user.getActiveTitle() != null && !user.getActiveTitle().isBlank()
                        ? user.getActiveTitle()
                        : User.DEFAULT_TITLE
        );
    }
}
