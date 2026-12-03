package com.quadcore.Ratingup.service;

import com.quadcore.Ratingup.dto.profile.AdminUserUpdateRequestDTO;
import com.quadcore.Ratingup.dto.profile.ProfileResponseDTO;
import com.quadcore.Ratingup.enums.Roles;
import com.quadcore.Ratingup.exception.*;
import com.quadcore.Ratingup.mapper.UserMapper;
import com.quadcore.Ratingup.model.profile.Progress;
import com.quadcore.Ratingup.model.profile.User;
import com.quadcore.Ratingup.repository.ProgressRepository;
import com.quadcore.Ratingup.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class AdminUserService {

    private final UserRepository userRepository;
    private final ProgressRepository progressRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminUserService(UserRepository userRepository, ProgressRepository progressRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.progressRepository = progressRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public List<ProfileResponseDTO> listUsers() {
        return userRepository.findAll()
                .stream()
                .map(UserMapper::toResponseDTO)
                .toList();
    }

    public User searchUserById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Usuário não encontrado"));
    }

    public User registerAdminUser(User user) {
        String senhaPadrao = "^(?=.*[0-9])(?=.*[a-z])(?=.*[A-Z])(?=.*[@#$%^&+=!¨])(?=\\S+$).{8,12}$";

        if (user.getPassword() == null || user.getPassword().isEmpty()) {
            throw new FieldValidationException("password", "A senha não pode ser nula");
        }
        if (!user.getPassword().matches(senhaPadrao)) {
            throw new FieldValidationException("password", "Senha inválida! A senha precisa ter entre 8 a 12 caracteres, que tenham letras maiúsculas, minúsculas, números e símbolos");
        }

        String senhaCriptografada = passwordEncoder.encode(user.getPassword());
        user.setPassword(senhaCriptografada);
        user.setRole(Roles.ADMIN);

        User savedUser = userRepository.save(user);
        Progress progresso = new Progress();
        progresso.setUser(savedUser);
        savedUser.setProgress(progresso);
        progressRepository.save(progresso);

        return savedUser;
    }

    @Transactional
    public User updateUser(Long id, AdminUserUpdateRequestDTO dto, User adminLogado) {
        validateAdminPermission(adminLogado);

        User user = findUserOrThrow(id);

        List<String> errors = new ArrayList<>();
        if (dto.email() != null && userRepository.existsByEmailAndIdNot(dto.email(), id)) {
            errors.add("Email já cadastrado");
        }
        if (dto.nickname() != null && userRepository.existsByNicknameAndIdNot(dto.nickname(), id)) {
            errors.add("Nickname já cadastrado");
        }
        if (dto.telefone() != null && userRepository.existsByTelefoneAndIdNot(dto.telefone(), id)) {
            errors.add("Telefone já cadastrado");
        }
        if (!errors.isEmpty()) {
            throw new ConflictException("Campos duplicados", errors);
        }

        if (dto.name() != null) {
            user.setName(dto.name());
        }
        if (dto.nickname() != null) {
            user.setNickname(dto.nickname());
        }
        if (dto.email() != null) {
            user.setEmail(dto.email());
        }
        if (dto.telefone() != null) {
            user.setTelefone(dto.telefone());
        }

        return userRepository.save(user);
    }

    @Transactional
    public User deactivateUser(Long id, User adminLogado) {
        validateAdminPermission(adminLogado);

        if (adminLogado.getId() != null && adminLogado.getId().equals(id)) {
            throw new BusinessRuleViolationException("Um administrador não pode desativar a própria conta");
        }

        User user = findUserOrThrow(id);

        if (!user.isActive()) {
            throw new BusinessRuleViolationException("Usuário já está desativado");
        }

        user.setActive(false);
        user.setDeletedAt(LocalDateTime.now());

        return userRepository.save(user);
    }

    @Transactional
    public User reactivateUser(Long id, User adminLogado) {
        validateAdminPermission(adminLogado);

        User user = findUserOrThrow(id);

        if (user.isActive()) {
            throw new BusinessRuleViolationException("Usuário já está ativo");
        }

        user.setActive(true);
        user.setDeletedAt(null);

        return userRepository.save(user);
    }

    @Transactional
    public User updateUserRole(Long id, Roles newRole, User adminLogado) {
        validateAdminPermission(adminLogado);

        if (newRole == null) {
            throw new FieldValidationException("role", "A role é obrigatória");
        }

        if (adminLogado.getId() != null && adminLogado.getId().equals(id)) {
            throw new BusinessRuleViolationException("Um administrador não pode alterar a própria permissão");
        }

        User user = findUserOrThrow(id);

        if (!user.isActive()) {
            throw new BusinessRuleViolationException("Não é possível alterar a permissão de um usuário desativado");
        }

        user.setRole(newRole);

        return userRepository.save(user);
    }

    @Transactional
    public User updateUserBlockStatus(Long id, Boolean blocked, User adminLogado) {
        validateAdminPermission(adminLogado);

        if (blocked == null) {
            throw new FieldValidationException("blocked", "O status de bloqueio é obrigatório");
        }

        if (adminLogado.getId() != null && adminLogado.getId().equals(id)) {
            throw new BusinessRuleViolationException("Um administrador não pode alterar o bloqueio da própria conta");
        }

        User user = findUserOrThrow(id);

        if (!user.isActive()) {
            throw new BusinessRuleViolationException("Não é possível alterar o bloqueio de um usuário desativado");
        }

        user.setBlocked(blocked);

        return userRepository.save(user);
    }

    private User findUserOrThrow(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado"));
    }

    private void validateAdminPermission(User adminLogado) {
        if (adminLogado == null || adminLogado.getRole() != Roles.ADMIN) {
            throw new UnauthorizedOperationException("Apenas administradores podem realizar esta operação");
        }
        if (!adminLogado.isEnabled() || !adminLogado.isAccountNonLocked()) {
            throw new UnauthorizedOperationException("Conta administrativa inativa ou bloqueada");
        }
    }
}
