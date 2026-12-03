package com.quadcore.Ratingup.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quadcore.Ratingup.dto.profile.AdminUserBlockRequestDTO;
import com.quadcore.Ratingup.dto.profile.AdminUserRoleUpdateDTO;
import com.quadcore.Ratingup.dto.profile.AdminUserUpdateRequestDTO;
import com.quadcore.Ratingup.dto.profile.ProfileRequestDTO;
import com.quadcore.Ratingup.dto.profile.ProfileResponseDTO;
import com.quadcore.Ratingup.enums.Roles;
import com.quadcore.Ratingup.exception.BusinessRuleViolationException;
import com.quadcore.Ratingup.exception.ConflictException;
import com.quadcore.Ratingup.exception.ResourceNotFoundException;
import com.quadcore.Ratingup.exception.UnauthorizedOperationException;
import com.quadcore.Ratingup.handler.GlobalExceptionHandler;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.service.AdminUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AdminUserControllerTest {

    private MockMvc mockMvc;

    @Mock
    private AdminUserService adminUserService;

    @InjectMocks
    private AdminUserController adminUserController;

    private ObjectMapper objectMapper;

    private User mockedAdmin;
    private User targetUser;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();

        mockedAdmin = new User();
        mockedAdmin.setId(1L);
        mockedAdmin.setEmail("admin@test.com");
        mockedAdmin.setNickname("adminnick");
        mockedAdmin.setName("Admin User Name");
        mockedAdmin.setTelefone("123456789");
        mockedAdmin.setRole(Roles.ADMIN);
        mockedAdmin.setExperience(0);

        targetUser = new User();
        targetUser.setId(2L);
        targetUser.setEmail("user@test.com");
        targetUser.setNickname("usernick1");
        targetUser.setName("Regular User Name");
        targetUser.setTelefone("85988887777");
        targetUser.setRole(Roles.USER);
        targetUser.setExperience(10);

        mockMvc = MockMvcBuilders.standaloneSetup(adminUserController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new HandlerMethodArgumentResolver() {
                    @Override
                    public boolean supportsParameter(MethodParameter parameter) {
                        return parameter.getParameterType().isAssignableFrom(User.class);
                    }

                    @Override
                    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
                        return mockedAdmin;
                    }
                })
                .build();
    }

    @Test
    void listUsers_ShouldReturn200() throws Exception {
        ProfileResponseDTO dto = new ProfileResponseDTO(
                1L, "Admin", "nick", "admin@test.com", "123456789",
                Roles.ADMIN, LocalDateTime.now(), "avatar", 0, true, false, null, "Iniciante");
        Mockito.when(adminUserService.listUsers()).thenReturn(List.of(dto));

        mockMvc.perform(get("/admin/contas/listar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data[0].email").value("admin@test.com"))
                .andExpect(jsonPath("$.data[0].active").value(true))
                .andExpect(jsonPath("$.data[0].blocked").value(false));
    }

    @Test
    void searchUserById_ShouldReturn200() throws Exception {
        Mockito.when(adminUserService.searchUserById(1L)).thenReturn(mockedAdmin);

        mockMvc.perform(get("/admin/contas/buscar/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.email").value("admin@test.com"));
    }

    @Test
    void registerAdminUser_ShouldReturn201() throws Exception {
        ProfileRequestDTO dto = new ProfileRequestDTO("Admin User Name", "adminnick", "admin@test.com", "123456789", "Pass123!@#");

        Mockito.when(adminUserService.registerAdminUser(any(User.class))).thenReturn(mockedAdmin);

        mockMvc.perform(post("/admin/cadastro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.email").value("admin@test.com"));
    }

    @Test
    void showUserAdmin_ShouldReturn200() throws Exception {
        mockMvc.perform(get("/admin/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.email").value("admin@test.com"));
    }

    @Test
    void updateUser_ShouldReturn200() throws Exception {
        AdminUserUpdateRequestDTO dto = new AdminUserUpdateRequestDTO(
                "Updated User Name", "updatednick", "updated@test.com", "85977776666");
        targetUser.setName("Updated User Name");
        targetUser.setNickname("updatednick");
        targetUser.setEmail("updated@test.com");
        targetUser.setTelefone("85977776666");

        Mockito.when(adminUserService.updateUser(eq(2L), any(AdminUserUpdateRequestDTO.class), eq(mockedAdmin)))
                .thenReturn(targetUser);

        mockMvc.perform(put("/admin/contas/2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Usuário atualizado com sucesso"))
                .andExpect(jsonPath("$.data.email").value("updated@test.com"));
    }

    @Test
    void updateUser_ShouldReturn400_WhenValidationFails() throws Exception {
        AdminUserUpdateRequestDTO dto = new AdminUserUpdateRequestDTO("Curto", "abc", "email-invalido", "123");

        mockMvc.perform(put("/admin/contas/2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateUser_ShouldReturn409_WhenConflictOccurs() throws Exception {
        AdminUserUpdateRequestDTO dto = new AdminUserUpdateRequestDTO(
                "Updated User Name", "updatednick", "dup@test.com", "85977776666");

        Mockito.when(adminUserService.updateUser(eq(2L), any(AdminUserUpdateRequestDTO.class), eq(mockedAdmin)))
                .thenThrow(new ConflictException("Campos duplicados", List.of("Email já cadastrado")));

        mockMvc.perform(put("/admin/contas/2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isConflict());
    }

    @Test
    void deactivateUser_ShouldReturn200() throws Exception {
        targetUser.setActive(false);
        targetUser.setDeletedAt(LocalDateTime.now());

        Mockito.when(adminUserService.deactivateUser(2L, mockedAdmin)).thenReturn(targetUser);

        mockMvc.perform(delete("/admin/contas/2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Usuário desativado com sucesso"))
                .andExpect(jsonPath("$.data.active").value(false));
    }

    @Test
    void deactivateUser_ShouldReturn422_WhenBusinessRuleViolated() throws Exception {
        Mockito.when(adminUserService.deactivateUser(1L, mockedAdmin))
                .thenThrow(new BusinessRuleViolationException("Um administrador não pode desativar a própria conta"));

        mockMvc.perform(delete("/admin/contas/1"))
                .andExpect(status().is(422));
    }

    @Test
    void reactivateUser_ShouldReturn200() throws Exception {
        targetUser.setActive(true);
        targetUser.setDeletedAt(null);

        Mockito.when(adminUserService.reactivateUser(2L, mockedAdmin)).thenReturn(targetUser);

        mockMvc.perform(patch("/admin/contas/2/reativar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Usuário reativado com sucesso"))
                .andExpect(jsonPath("$.data.active").value(true));
    }

    @Test
    void updateUserRole_ShouldReturn200() throws Exception {
        AdminUserRoleUpdateDTO dto = new AdminUserRoleUpdateDTO(Roles.ADMIN);
        targetUser.setRole(Roles.ADMIN);

        Mockito.when(adminUserService.updateUserRole(2L, Roles.ADMIN, mockedAdmin)).thenReturn(targetUser);

        mockMvc.perform(patch("/admin/contas/2/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Permissão do usuário atualizada com sucesso"))
                .andExpect(jsonPath("$.data.role").value("ADMIN"));
    }

    @Test
    void updateUserRole_ShouldReturn400_WhenRoleIsNull() throws Exception {
        mockMvc.perform(patch("/admin/contas/2/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateUserRole_ShouldReturn403_WhenUnauthorized() throws Exception {
        AdminUserRoleUpdateDTO dto = new AdminUserRoleUpdateDTO(Roles.ADMIN);

        Mockito.when(adminUserService.updateUserRole(2L, Roles.ADMIN, mockedAdmin))
                .thenThrow(new UnauthorizedOperationException("Apenas administradores podem realizar esta operação"));

        mockMvc.perform(patch("/admin/contas/2/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isForbidden());
    }

    @Test
    void updateUserBlockStatus_ShouldReturn200_WhenBlocking() throws Exception {
        AdminUserBlockRequestDTO dto = new AdminUserBlockRequestDTO(true);
        targetUser.setBlocked(true);

        Mockito.when(adminUserService.updateUserBlockStatus(2L, true, mockedAdmin)).thenReturn(targetUser);

        mockMvc.perform(patch("/admin/contas/2/bloqueio")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Usuário bloqueado com sucesso"))
                .andExpect(jsonPath("$.data.blocked").value(true));
    }

    @Test
    void updateUserBlockStatus_ShouldReturn200_WhenUnblocking() throws Exception {
        AdminUserBlockRequestDTO dto = new AdminUserBlockRequestDTO(false);
        targetUser.setBlocked(false);

        Mockito.when(adminUserService.updateUserBlockStatus(2L, false, mockedAdmin)).thenReturn(targetUser);

        mockMvc.perform(patch("/admin/contas/2/bloqueio")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Usuário desbloqueado com sucesso"))
                .andExpect(jsonPath("$.data.blocked").value(false));
    }

    @Test
    void updateUserBlockStatus_ShouldReturn400_WhenBlockedIsNull() throws Exception {
        mockMvc.perform(patch("/admin/contas/2/bloqueio")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateUserBlockStatus_ShouldReturn404_WhenUserNotFound() throws Exception {
        AdminUserBlockRequestDTO dto = new AdminUserBlockRequestDTO(true);

        Mockito.when(adminUserService.updateUserBlockStatus(99L, true, mockedAdmin))
                .thenThrow(new ResourceNotFoundException("Usuário não encontrado"));

        mockMvc.perform(patch("/admin/contas/99/bloqueio")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isNotFound());
    }
}
