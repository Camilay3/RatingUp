package com.quadcore.Ratingup.model.achievement;

import com.quadcore.Ratingup.enums.AchievementCategory;
import com.quadcore.Ratingup.enums.AchievementType;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity(name = "achievements")
@Table(name = "achievements", uniqueConstraints = {
    @UniqueConstraint(name = "uk_achievement_code", columnNames = {"code"})
})
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class Achievement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Código é obrigatório.")
    @Size(min = 5, max = 50)
    @Column(name = "code", nullable = false, length = 50, unique = true)
    private String code;

    @NotBlank(message = "Título é obrigatório.")
    @Size(min = 3, max = 100)
    @Column(name = "title", nullable = false, length = 100)
    private String title;

    @NotBlank(message = "Descrição é obrigatória.")
    @Size(min = 10, max = 200)
    @Column(name = "description", nullable = false, length = 200)
    private String description;

    @NotNull(message = "Categoria é obrigatória.")
    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 30)
    private AchievementCategory category;

    @NotNull(message = "Tipo é obrigatório.")
    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private AchievementType type = AchievementType.ONE_SHOT;

    @Positive(message = "Valor de meta deve ser positivo.")
    @Column(name = "target_value", nullable = false)
    private int targetValue;

    @PositiveOrZero(message = "XP de recompensa não pode ser negativo.")
    @Column(name = "reward_experience", nullable = false)
    private int rewardExperience;

    @Size(max = 50)
    @Column(name = "reward_title", length = 50)
    private String rewardTitle;
}
