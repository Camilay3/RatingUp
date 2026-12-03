package com.quadcore.Ratingup.service;

import com.quadcore.Ratingup.dto.profile.AdminUserUpdateRequestDTO;
import com.quadcore.Ratingup.dto.profile.ProfileResponseDTO;
import com.quadcore.Ratingup.enums.Roles;
import com.quadcore.Ratingup.exception.*;
import com.quadcore.Ratingup.model.profile.Progress;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.repository.ProgressRepository;
import com.quadcore.Ratingup.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProgressRepository progressRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AdminUserService adminUserService;

    private User admin;
    private User targetUser;

    @BeforeEach
    void setUp() {
        admin = new User();
        admin.setId(1L);
        admin.setName("Admin User Name");
        admin.setNickname("adminnick");
        admin.setEmail("admin@test.com");
        admin.setTelefone("85999998888");
        admin.setPassword("Pass123!@#");
        admin.setRole(Roles.ADMIN);
        admin.setActive(true);
        admin.setBlocked(false);

        targetUser = new User();
        targetUser.setId(2L);
        targetUser.setName("Regular User Name");
        targetUser.setNickname("regularnick");
        targetUser.setEmail("user@test.com");
        targetUser.setTelefone("85988887777");
        targetUser.setPassword("Pass123!@#");
        targetUser.setRole(Roles.USER);
        targetUser.setActive(true);
        targetUser.setBlocked(false);
    }

    @Test
    void listUsers_ShouldReturnList() {
        when(userRepository.findAll()).thenReturn(List.of(admin));

        List<ProfileResponseDTO> result = adminUserService.listUsers();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).email()).isEqualTo("admin@test.com");
        assertThat(result.get(0).active()).isTrue();
        assertThat(result.get(0).blocked()).isFalse();
    }

    @Test
    void searchUserById_ShouldReturnUser_WhenFound() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        User result = adminUserService.searchUserById(1L);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(1L);
    }

    @Test
    void searchUserById_ShouldThrowException_WhenNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminUserService.searchUserById(99L))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("Usuário não encontrado");
    }

    @Test
    void registerAdminUser_ShouldRegisterSuccessfully() {
        when(passwordEncoder.encode(anyString())).thenReturn("hashed_password");
        when(userRepository.save(any(User.class))).thenReturn(admin);

        User result = adminUserService.registerAdminUser(admin);

        assertThat(result).isNotNull();
        assertThat(result.getRole()).isEqualTo(Roles.ADMIN);
        verify(progressRepository, times(1)).save(any(Progress.class));
    }

    @Test
    void registerAdminUser_ShouldThrowException_WhenPasswordIsNull() {
        admin.setPassword(null);

        assertThatThrownBy(() -> adminUserService.registerAdminUser(admin))
                .isInstanceOf(FieldValidationException.class)
                .hasMessageContaining("A senha não pode ser nula");
    }

    @Test
    void registerAdminUser_ShouldThrowException_WhenPasswordIsInvalid() {
        admin.setPassword("weak");

        assertThatThrownBy(() -> adminUserService.registerAdminUser(admin))
                .isInstanceOf(FieldValidationException.class)
                .hasMessageContaining("Senha inválida!");
    }

    // --- UPDATE USER ---

    @Test
    void updateUser_ShouldUpdateSuccessfully() {
        AdminUserUpdateRequestDTO dto = new AdminUserUpdateRequestDTO(
                "Updated User Name", "updatednick", "updated@test.com", "85977776666");

        when(userRepository.findById(2L)).thenReturn(Optional.of(targetUser));
        when(userRepository.existsByEmailAndIdNot("updated@test.com", 2L)).thenReturn(false);
        when(userRepository.existsByNicknameAndIdNot("updatednick", 2L)).thenReturn(false);
        when(userRepository.existsByTelefoneAndIdNot("85977776666", 2L)).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User result = adminUserService.updateUser(2L, dto, admin);

        assertThat(result.getName()).isEqualTo("Updated User Name");
        assertThat(result.getNickname()).isEqualTo("updatednick");
        assertThat(result.getEmail()).isEqualTo("updated@test.com");
        assertThat(result.getTelefone()).isEqualTo("85977776666");
        verify(userRepository).save(targetUser);
    }

    @Test
    void updateUser_ShouldUpdateOnlyNonNullFields() {
        AdminUserUpdateRequestDTO dto = new AdminUserUpdateRequestDTO("Only Name Changed", null, null, null);

        when(userRepository.findById(2L)).thenReturn(Optional.of(targetUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User result = adminUserService.updateUser(2L, dto, admin);

        assertThat(result.getName()).isEqualTo("Only Name Changed");
        assertThat(result.getNickname()).isEqualTo("regularnick");
        assertThat(result.getEmail()).isEqualTo("user@test.com");
        assertThat(result.getTelefone()).isEqualTo("85988887777");
    }

    @Test
    void updateUser_ShouldThrowConflictException_WhenDuplicateFields() {
        AdminUserUpdateRequestDTO dto = new AdminUserUpdateRequestDTO(
                "Updated User Name", "duplicatenick", "dup@test.com", "85911112222");

        when(userRepository.findById(2L)).thenReturn(Optional.of(targetUser));
        when(userRepository.existsByEmailAndIdNot("dup@test.com", 2L)).thenReturn(true);
        when(userRepository.existsByNicknameAndIdNot("duplicatenick", 2L)).thenReturn(true);
        when(userRepository.existsByTelefoneAndIdNot("85911112222", 2L)).thenReturn(true);

        assertThatThrownBy(() -> adminUserService.updateUser(2L, dto, admin))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Campos duplicados");
        verify(userRepository, never()).save(any());
    }

    @Test
    void updateUser_ShouldThrowResourceNotFound_WhenUserNotFound() {
        AdminUserUpdateRequestDTO dto = new AdminUserUpdateRequestDTO("Updated User Name", null, null, null);
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminUserService.updateUser(99L, dto, admin))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Usuário não encontrado");
    }

    @Test
    void updateUser_ShouldThrowUnauthorized_WhenCallerIsNotAdmin() {
        AdminUserUpdateRequestDTO dto = new AdminUserUpdateRequestDTO("Updated User Name", null, null, null);

        assertThatThrownBy(() -> adminUserService.updateUser(2L, dto, targetUser))
                .isInstanceOf(UnauthorizedOperationException.class)
                .hasMessageContaining("Apenas administradores");
    }

    @Test
    void updateUser_ShouldThrowUnauthorized_WhenCallerIsNull() {
        AdminUserUpdateRequestDTO dto = new AdminUserUpdateRequestDTO("Updated User Name", null, null, null);

        assertThatThrownBy(() -> adminUserService.updateUser(2L, dto, null))
                .isInstanceOf(UnauthorizedOperationException.class)
                .hasMessageContaining("Apenas administradores");
    }

    @Test
    void updateUser_ShouldThrowUnauthorized_WhenAdminIsBlockedOrInactive() {
        admin.setBlocked(true);
        AdminUserUpdateRequestDTO dto = new AdminUserUpdateRequestDTO("Updated User Name", null, null, null);

        assertThatThrownBy(() -> adminUserService.updateUser(2L, dto, admin))
                .isInstanceOf(UnauthorizedOperationException.class)
                .hasMessageContaining("Conta administrativa inativa ou bloqueada");
    }

    // --- DEACTIVATE / SOFT DELETE ---

    @Test
    void deactivateUser_ShouldSoftDeleteSuccessfully() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(targetUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User result = adminUserService.deactivateUser(2L, admin);

        assertThat(result.isActive()).isFalse();
        assertThat(result.isEnabled()).isFalse();
        assertThat(result.getDeletedAt()).isNotNull();
        verify(userRepository).save(targetUser);
        verify(userRepository, never()).deleteById(any());
    }

    @Test
    void deactivateUser_ShouldThrowBusinessRule_WhenAdminDeactivatesSelf() {
        assertThatThrownBy(() -> adminUserService.deactivateUser(1L, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("própria conta");
    }

    @Test
    void deactivateUser_ShouldThrowBusinessRule_WhenAlreadyInactive() {
        targetUser.setActive(false);
        targetUser.setDeletedAt(LocalDateTime.now());
        when(userRepository.findById(2L)).thenReturn(Optional.of(targetUser));

        assertThatThrownBy(() -> adminUserService.deactivateUser(2L, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("já está desativado");
    }

    @Test
    void deactivateUser_ShouldThrowResourceNotFound_WhenNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminUserService.deactivateUser(99L, admin))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // --- REACTIVATE ---

    @Test
    void reactivateUser_ShouldReactivateSuccessfully() {
        targetUser.setActive(false);
        targetUser.setDeletedAt(LocalDateTime.now());
        when(userRepository.findById(2L)).thenReturn(Optional.of(targetUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User result = adminUserService.reactivateUser(2L, admin);

        assertThat(result.isActive()).isTrue();
        assertThat(result.getDeletedAt()).isNull();
        verify(userRepository).save(targetUser);
    }

    @Test
    void reactivateUser_ShouldThrowBusinessRule_WhenAlreadyActive() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(targetUser));

        assertThatThrownBy(() -> adminUserService.reactivateUser(2L, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("já está ativo");
    }

    // --- UPDATE ROLE ---

    @Test
    void updateUserRole_ShouldUpdateRoleSuccessfully() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(targetUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User result = adminUserService.updateUserRole(2L, Roles.ADMIN, admin);

        assertThat(result.getRole()).isEqualTo(Roles.ADMIN);
        verify(userRepository).save(targetUser);
    }

    @Test
    void updateUserRole_ShouldThrowFieldValidation_WhenRoleIsNull() {
        assertThatThrownBy(() -> adminUserService.updateUserRole(2L, null, admin))
                .isInstanceOf(FieldValidationException.class)
                .hasMessageContaining("role é obrigatória");
    }

    @Test
    void updateUserRole_ShouldThrowBusinessRule_WhenAdminChangesOwnRole() {
        assertThatThrownBy(() -> adminUserService.updateUserRole(1L, Roles.USER, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("própria permissão");
    }

    @Test
    void updateUserRole_ShouldThrowBusinessRule_WhenTargetUserIsInactive() {
        targetUser.setActive(false);
        when(userRepository.findById(2L)).thenReturn(Optional.of(targetUser));

        assertThatThrownBy(() -> adminUserService.updateUserRole(2L, Roles.ADMIN, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("usuário desativado");
    }

    // --- BLOCK / UNBLOCK ---

    @Test
    void updateUserBlockStatus_ShouldBlockUserSuccessfully() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(targetUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User result = adminUserService.updateUserBlockStatus(2L, true, admin);

        assertThat(result.isBlocked()).isTrue();
        assertThat(result.isAccountNonLocked()).isFalse();
        verify(userRepository).save(targetUser);
    }

    @Test
    void updateUserBlockStatus_ShouldUnblockUserSuccessfully() {
        targetUser.setBlocked(true);
        when(userRepository.findById(2L)).thenReturn(Optional.of(targetUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User result = adminUserService.updateUserBlockStatus(2L, false, admin);

        assertThat(result.isBlocked()).isFalse();
        assertThat(result.isAccountNonLocked()).isTrue();
        verify(userRepository).save(targetUser);
    }

    @Test
    void updateUserBlockStatus_ShouldThrowFieldValidation_WhenBlockedIsNull() {
        assertThatThrownBy(() -> adminUserService.updateUserBlockStatus(2L, null, admin))
                .isInstanceOf(FieldValidationException.class)
                .hasMessageContaining("bloqueio é obrigatório");
    }

    @Test
    void updateUserBlockStatus_ShouldThrowBusinessRule_WhenAdminBlocksSelf() {
        assertThatThrownBy(() -> adminUserService.updateUserBlockStatus(1L, true, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("própria conta");
    }

    @Test
    void updateUserBlockStatus_ShouldThrowBusinessRule_WhenTargetUserIsInactive() {
        targetUser.setActive(false);
        when(userRepository.findById(2L)).thenReturn(Optional.of(targetUser));

        assertThatThrownBy(() -> adminUserService.updateUserBlockStatus(2L, true, admin))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("usuário desativado");
    }

    @Test
    void updateUserBlockStatus_ShouldThrowUnauthorized_WhenCallerIsNotAdmin() {
        assertThatThrownBy(() -> adminUserService.updateUserBlockStatus(2L, true, targetUser))
                .isInstanceOf(UnauthorizedOperationException.class);
    }
}
