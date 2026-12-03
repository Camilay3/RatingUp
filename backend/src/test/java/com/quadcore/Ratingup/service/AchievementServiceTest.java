package com.quadcore.Ratingup.service;

import com.quadcore.Ratingup.dto.achievement.AchievementResponseDTO;
import com.quadcore.Ratingup.dto.achievement.CreateAchievementRequestDTO;
import com.quadcore.Ratingup.dto.achievement.UpdateAchievementProgressRequestDTO;
import com.quadcore.Ratingup.dto.achievement.UserAchievementResponseDTO;
import com.quadcore.Ratingup.dto.profile.ProfileResponseDTO;
import com.quadcore.Ratingup.enums.AchievementCategory;
import com.quadcore.Ratingup.enums.AchievementType;
import com.quadcore.Ratingup.event.AchievementUnlockedEvent;
import com.quadcore.Ratingup.exception.BusinessRuleViolationException;
import com.quadcore.Ratingup.exception.ConflictException;
import com.quadcore.Ratingup.exception.ResourceNotFoundException;
import com.quadcore.Ratingup.model.achievement.Achievement;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.model.profile.UserAchievement;
import com.quadcore.Ratingup.repository.AchievementRepository;
import com.quadcore.Ratingup.repository.UserAchievementRepository;
import com.quadcore.Ratingup.repository.UserAchievementSourceRepository;
import com.quadcore.Ratingup.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AchievementServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserAchievementRepository userAchievementRepository;

    @Mock
    private AchievementRepository achievementRepository;

    @Mock
    private UserAchievementSourceRepository userAchievementSourceRepository;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @InjectMocks
    private AchievementService achievementService;

    private User user;
    private Achievement achievement;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setExperience(0);

        achievement = new Achievement();
        achievement.setId(10L);
        achievement.setCode("FIRST_MATCH");
        achievement.setTitle("Primeira Partida");
        achievement.setDescription("Jogue uma partida pela primeira vez");
        achievement.setCategory(AchievementCategory.CONSISTENCY);
        achievement.setType(AchievementType.ONE_SHOT);
        achievement.setTargetValue(1);
        achievement.setRewardExperience(50);
        achievement.setRewardTitle("Iniciante");
    }

    @Test
    @DisplayName("O objetivo é desbloquear a conquista, dar XP ao usuário e emitir evento caso alcance a meta da conquista")
    void deveDesbloquearConquistaComSucesso() {
        UserAchievement emptyProgress = emptyProgress();
        when(achievementRepository.findByCode("FIRST_MATCH")).thenReturn(Optional.of(achievement));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userAchievementRepository.findForUpdate(1L, 10L)).thenReturn(Optional.of(emptyProgress));
        when(userAchievementRepository.save(any(UserAchievement.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserAchievement result = achievementService.updateUserAchievement(1L, "FIRST_MATCH", 1);

        assertTrue(result.isCompleted(), "A conquista deveria estar marcada como completa");
        assertNotNull(result.getCompletedAt(), "A data de conclusão não deve ser nula");
        assertEquals(50, user.getExperience(), "O usuário deveria ter recebido 50 de experiência(XP)");

        verify(userAchievementRepository).insertIfAbsent(1L, 10L);
        verify(userRepository, times(1)).save(user);
        verify(applicationEventPublisher, times(1)).publishEvent(any(AchievementUnlockedEvent.class));
    }

    @Test
    @DisplayName("Deve somar progresso mas não desbloquear se não atingir a meta")
    void deveSomarProgressoSemDesbloquear() {
        achievement.setTargetValue(10);
        UserAchievement emptyProgress = emptyProgress();

        when(achievementRepository.findByCode("COMPLETE_10_LESSONS")).thenReturn(Optional.of(achievement));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userAchievementRepository.findForUpdate(1L, 10L)).thenReturn(Optional.of(emptyProgress));
        when(userAchievementRepository.save(any(UserAchievement.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserAchievement result = achievementService.updateUserAchievement(1L, "COMPLETE_10_LESSONS", 1);

        assertFalse(result.isCompleted(), "A conquista NÃO deveria estar completa");
        assertEquals(1, result.getCurrentProgress(), "O progresso deveria ser 1");
        assertEquals(0, user.getExperience(), "O usuário não deveria receber XP ainda");

        verify(userRepository, never()).save(any(User.class));
        verify(applicationEventPublisher, never()).publishEvent(any());
    }

    @Test
    @DisplayName("Deve garantir que não haverá nenhuma recompensa ou mudança caso a conquista já esteja completa")
    void deveGarantirIdempotenciaSeConquistaFoiConcluida() {
        UserAchievement oldProgress = new UserAchievement();
        oldProgress.setUser(user);
        oldProgress.setAchievement(achievement);
        oldProgress.setCompleted(true);
        oldProgress.setCurrentProgress(1);

        when(achievementRepository.findByCode("FIRST_MATCH")).thenReturn(Optional.of(achievement));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userAchievementRepository.findForUpdate(1L, 10L)).thenReturn(Optional.of(oldProgress));

        UserAchievement result = achievementService.updateUserAchievement(1L, "FIRST_MATCH", 1);

        assertTrue(result.isCompleted());
        assertEquals(0, user.getExperience(), "Não pode ter XP repetido");

        verify(userRepository, never()).save(any());
        verify(userAchievementRepository, never()).save(any());
        verify(applicationEventPublisher, never()).publishEvent(any());
    }

    @Test
    @DisplayName("Deve aplicar clamp ao targetValue e ignorar incremento não positivo")
    void deveAplicarClampEIgnorarIncrementoInvalido() {
        achievement.setTargetValue(10);
        UserAchievement existing = emptyProgress();
        existing.setCurrentProgress(8);

        when(achievementRepository.findByCode("COMPLETE_10_LESSONS")).thenReturn(Optional.of(achievement));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userAchievementRepository.findForUpdate(1L, 10L)).thenReturn(Optional.of(existing));
        when(userAchievementRepository.save(any(UserAchievement.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserAchievement result = achievementService.updateUserAchievement(1L, "COMPLETE_10_LESSONS", 5);
        assertEquals(10, result.getCurrentProgress());
        assertTrue(result.isCompleted());
        assertEquals(50, user.getExperience());

        when(userAchievementRepository.findByUserIdAndAchievementCode(1L, "COMPLETE_10_LESSONS"))
                .thenReturn(Optional.of(result));
        UserAchievement ignored = achievementService.updateUserAchievement(1L, "COMPLETE_10_LESSONS", 0);
        assertSame(result, ignored);
    }

    @Test
    @DisplayName("Deve avaliar limiar absoluto de forma monotônica sem regredir progresso")
    void deveAvaliarLimiarAbsolutoDeFormaMonotonica() {
        achievement.setCode("REACH_RATING_600");
        achievement.setType(AchievementType.MILESTONE);
        achievement.setTargetValue(600);
        UserAchievement progress = emptyProgress();
        progress.setCurrentProgress(520);

        when(achievementRepository.findByCode("REACH_RATING_600")).thenReturn(Optional.of(achievement));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userAchievementRepository.findForUpdate(1L, 10L)).thenReturn(Optional.of(progress));
        when(userAchievementRepository.save(any(UserAchievement.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Valor observado menor não regride nem salva
        UserAchievement unchanged = achievementService.updateUserAchievementAbsolute(1L, "REACH_RATING_600", 480);
        assertEquals(520, unchanged.getCurrentProgress());
        verify(userAchievementRepository, never()).save(any());

        // Valor igual ou acima da meta aplica clamp e desbloqueia
        UserAchievement unlocked = achievementService.updateUserAchievementAbsolute(1L, "REACH_RATING_600", 640);
        assertEquals(600, unlocked.getCurrentProgress());
        assertTrue(unlocked.isCompleted());
        assertEquals(50, user.getExperience());
        verify(applicationEventPublisher, times(1)).publishEvent(any(AchievementUnlockedEvent.class));
    }

    @Test
    @DisplayName("Deve deduplicar evento por sourceKey e ignorar ausências sem lançar exceção")
    void deveDeduplicarPorSourceKeyETratarAusencias() {
        achievement.setTargetValue(10);
        UserAchievement empty = emptyProgress();

        when(achievementRepository.findByCode("COMPLETE_10_LESSONS")).thenReturn(Optional.of(achievement));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userAchievementSourceRepository.registerSourceIfAbsent(1L, "COMPLETE_10_LESSONS", "LESSON:1:1"))
                .thenReturn(1)
                .thenReturn(0);
        when(userAchievementRepository.findForUpdate(1L, 10L)).thenReturn(Optional.of(empty));
        when(userAchievementRepository.save(any(UserAchievement.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Optional<UserAchievement> first = achievementService.evaluateIncremental(
                1L, "COMPLETE_10_LESSONS", 1, "LESSON:1:1");
        assertTrue(first.isPresent());
        assertEquals(1, first.get().getCurrentProgress());

        Optional<UserAchievement> duplicate = achievementService.evaluateIncremental(
                1L, "COMPLETE_10_LESSONS", 1, "LESSON:1:1");
        assertTrue(duplicate.isEmpty());
        verify(userAchievementRepository, times(1)).save(any());

        when(achievementRepository.findByCode("MISSING")).thenReturn(Optional.empty());
        assertTrue(achievementService.evaluateIncremental(1L, "MISSING", 1, "X").isEmpty());
        assertTrue(achievementService.evaluateAbsolute(1L, "MISSING", 600).isEmpty());
        assertTrue(achievementService.evaluateAbsolute(null, "MISSING", 600).isEmpty());
    }

    private UserAchievement emptyProgress() {
        UserAchievement ua = new UserAchievement();
        ua.setUser(user);
        ua.setAchievement(achievement);
        ua.setCurrentProgress(0);
        ua.setCompleted(false);
        return ua;
    }

    @Test
    @DisplayName("Deve filtrar catálogo por categoria e tipo de conquista")
    void deveFiltrarCatalogoPorCategoriaETipo() {
        when(achievementRepository.findByTypeOrderByIdAsc(AchievementType.MILESTONE)).thenReturn(List.of(achievement));
        when(achievementRepository.findByCategoryAndTypeOrderByIdAsc(
                AchievementCategory.CONSISTENCY, AchievementType.ONE_SHOT))
                .thenReturn(List.of(achievement));

        assertEquals(1, achievementService.listAchievements(null, AchievementType.MILESTONE).size());
        assertEquals(1, achievementService.listAchievements(
                AchievementCategory.CONSISTENCY, AchievementType.ONE_SHOT).size());

        verify(achievementRepository).findByTypeOrderByIdAsc(AchievementType.MILESTONE);
        verify(achievementRepository).findByCategoryAndTypeOrderByIdAsc(
                AchievementCategory.CONSISTENCY, AchievementType.ONE_SHOT);
    }

    @Test
    @DisplayName("Deve filtrar conquistas do usuário por categoria e validar existência ao consultar terceiros")
    void deveFiltrarConquistasPorCategoriaEValidarTerceiro() {
        UserAchievement ua = emptyProgress();
        ua.setCompleted(true);

        when(userAchievementRepository.findByUserIdAndAchievementCategory(1L, AchievementCategory.THEORETICAL))
                .thenReturn(List.of(ua));
        when(userAchievementRepository.findByUserIdAndIsCompletedTrueAndAchievementCategory(
                1L, AchievementCategory.THEORETICAL))
                .thenReturn(List.of(ua));
        when(userRepository.existsById(2L)).thenReturn(true);
        when(userRepository.existsById(999L)).thenReturn(false);
        when(userAchievementRepository.findByUserIdAndIsCompletedTrue(2L)).thenReturn(List.of(ua));

        assertEquals(1, achievementService.getUserAchievements(1L, false, AchievementCategory.THEORETICAL).size());
        assertEquals(1, achievementService.getUserAchievements(1L, true, AchievementCategory.THEORETICAL).size());
        assertEquals(1, achievementService.getOtherUserAchievements(2L, true, null).size());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> achievementService.getOtherUserAchievements(999L, true, null));
        assertEquals("USER_NOT_FOUND", ex.getErrorCode());
    }

    @Test
    @DisplayName("Deve listar todo o catálogo ordenado quando categoria não for informada")
    void deveListarTodasAsConquistasQuandoCategoriaNula() {
        when(achievementRepository.findAllByOrderByCategoryAscIdAsc()).thenReturn(List.of(achievement));

        List<AchievementResponseDTO> result = achievementService.listAchievements(null);

        assertEquals(1, result.size());
        assertEquals("FIRST_MATCH", result.get(0).code());
        assertEquals(AchievementType.ONE_SHOT, result.get(0).type());
        verify(achievementRepository).findAllByOrderByCategoryAscIdAsc();
    }

    @Test
    @DisplayName("Deve listar catálogo filtrado por categoria quando categoria for informada")
    void deveListarConquistasFiltradasPorCategoria() {
        when(achievementRepository.findByCategoryOrderByIdAsc(AchievementCategory.THEORETICAL))
                .thenReturn(List.of());

        List<AchievementResponseDTO> result = achievementService.listAchievements(AchievementCategory.THEORETICAL);

        assertTrue(result.isEmpty());
        verify(achievementRepository).findByCategoryOrderByIdAsc(AchievementCategory.THEORETICAL);
    }

    @Test
    @DisplayName("Deve buscar conquista por código e lançar ResourceNotFoundException quando inexistente")
    void deveBuscarConquistaPorCodigoETratarAusencia() {
        when(achievementRepository.findByCode("FIRST_MATCH")).thenReturn(Optional.of(achievement));
        when(achievementRepository.findByCode("UNKNOWN")).thenReturn(Optional.empty());

        AchievementResponseDTO found = achievementService.getAchievementByCode("FIRST_MATCH");
        assertEquals("Primeira Partida", found.title());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> achievementService.getAchievementByCode("UNKNOWN"));
        assertEquals("ACHIEVEMENT_NOT_FOUND", ex.getErrorCode());
    }

    @Test
    @DisplayName("Deve retornar progresso das conquistas do usuário respeitando filtro onlyCompleted")
    void deveRetornarProgressoDoUsuarioMapeadoNoDto() {
        achievement.setTargetValue(10);
        UserAchievement ua = new UserAchievement();
        ua.setUser(user);
        ua.setAchievement(achievement);
        ua.setCurrentProgress(4);
        ua.setCompleted(false);

        when(userAchievementRepository.findByUserId(1L)).thenReturn(List.of(ua));
        List<UserAchievementResponseDTO> all = achievementService.getUserAchievements(1L, false);

        assertEquals(1, all.size());
        assertEquals("Primeira Partida", all.get(0).title());
        assertEquals(40, all.get(0).progressPercentage());
        assertEquals(AchievementCategory.CONSISTENCY, all.get(0).category());
        assertEquals(50, all.get(0).rewardExperience());
        assertEquals("Iniciante", all.get(0).rewardTitle());

        ua.setCompleted(true);
        ua.setCompletedAt(LocalDateTime.now());
        when(userAchievementRepository.findByUserIdAndIsCompletedTrue(1L)).thenReturn(List.of(ua));
        List<UserAchievementResponseDTO> onlyCompleted = achievementService.getUserAchievements(1L, true);

        assertEquals(1, onlyCompleted.size());
        assertTrue(onlyCompleted.get(0).isCompleted());
    }

    @Test
    @DisplayName("Deve criar nova conquista normalizando código e rejeitar código duplicado")
    void deveCriarConquistaENegarDuplicidade() {
        CreateAchievementRequestDTO dto = new CreateAchievementRequestDTO(
                "  first_login  ",
                "Primeiro Login",
                "Realize seu primeiro acesso à plataforma",
                AchievementCategory.CONSISTENCY,
                AchievementType.ONE_SHOT,
                1,
                25,
                "   "
        );

        when(achievementRepository.existsByCode("FIRST_LOGIN")).thenReturn(false);
        when(achievementRepository.save(any(Achievement.class))).thenAnswer(invocation -> {
            Achievement saved = invocation.getArgument(0);
            saved.setId(99L);
            return saved;
        });

        AchievementResponseDTO created = achievementService.createAchievement(dto);
        assertEquals(99L, created.id());
        assertEquals("FIRST_LOGIN", created.code());
        assertNull(created.rewardTitle());

        when(achievementRepository.existsByCode("FIRST_LOGIN")).thenReturn(true);
        assertThrows(ConflictException.class, () -> achievementService.createAchievement(dto));
    }

    @Test
    @DisplayName("Deve calcular percentual de progresso com clamp entre 0 e 100 e instanciar DTO de atualização")
    void deveCalcularPercentualComClampEInstanciarUpdateDto() {
        UserAchievement ua = new UserAchievement();
        assertEquals(0, ua.getProgressPercentage());

        achievement.setTargetValue(0);
        ua.setAchievement(achievement);
        assertEquals(0, ua.getProgressPercentage());

        achievement.setTargetValue(5);
        ua.setCurrentProgress(7);
        assertEquals(100, ua.getProgressPercentage());

        UpdateAchievementProgressRequestDTO updateDto = new UpdateAchievementProgressRequestDTO("FIRST_LOGIN", 1);
        assertEquals("FIRST_LOGIN", updateDto.achievementCode());
        assertEquals(1, updateDto.progressValue());
    }

    @Test
    @DisplayName("Deve listar apenas títulos desbloqueados incluindo Iniciante sem duplicidade")
    void deveListarTitulosDesbloqueadosComInicianteEDeduplicado() {
        UserAchievement firstLogin = emptyProgress();
        firstLogin.setCompleted(true);

        Achievement teorico = new Achievement();
        teorico.setCode("COMPLETE_10_LESSONS");
        teorico.setRewardTitle("Teórico");
        UserAchievement teoricoUnlocked = new UserAchievement();
        teoricoUnlocked.setUser(user);
        teoricoUnlocked.setAchievement(teorico);
        teoricoUnlocked.setCompleted(true);

        Achievement semTitulo = new Achievement();
        semTitulo.setCode("FIRST_LESSON");
        semTitulo.setRewardTitle("   ");
        UserAchievement semTituloUnlocked = new UserAchievement();
        semTituloUnlocked.setUser(user);
        semTituloUnlocked.setAchievement(semTitulo);
        semTituloUnlocked.setCompleted(true);

        when(userAchievementRepository.findByUserIdAndIsCompletedTrue(1L))
                .thenReturn(List.of(firstLogin, teoricoUnlocked, semTituloUnlocked));

        List<String> titles = achievementService.getUnlockedTitles(1L);

        assertEquals(List.of("Iniciante", "Teórico"), titles);
    }

    @Test
    @DisplayName("Deve atualizar título ativo quando desbloqueado e bloquear título não conquistado")
    void deveAtualizarTituloAtivoApenasSeDesbloqueado() {
        Achievement teorico = new Achievement();
        teorico.setCode("COMPLETE_10_LESSONS");
        teorico.setRewardTitle("Teórico");
        UserAchievement unlocked = new UserAchievement();
        unlocked.setUser(user);
        unlocked.setAchievement(teorico);
        unlocked.setCompleted(true);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userAchievementRepository.findByUserIdAndIsCompletedTrue(1L)).thenReturn(List.of(unlocked));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProfileResponseDTO updated = achievementService.updateActiveTitle(1L, " Teórico ");
        assertEquals("Teórico", updated.activeTitle());
        assertEquals("Teórico", user.getActiveTitle());

        BusinessRuleViolationException ex = assertThrows(BusinessRuleViolationException.class,
                () -> achievementService.updateActiveTitle(1L, "Estrategista"));
        assertEquals("TITLE_NOT_UNLOCKED", ex.getErrorCode());

        when(userRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,
                () -> achievementService.updateActiveTitle(999L, "Iniciante"));
    }
}
