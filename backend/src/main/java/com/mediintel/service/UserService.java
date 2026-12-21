package com.mediintel.service;

import com.mediintel.dto.PagedResponse;
import com.mediintel.dto.user.*;
import com.mediintel.entity.Role;
import com.mediintel.entity.User;
import com.mediintel.entity.UserStatus;
import com.mediintel.exception.BadRequestException;
import com.mediintel.exception.ConflictException;
import com.mediintel.exception.ResourceNotFoundException;
import com.mediintel.repository.UserRepository;
import com.mediintel.security.CustomUserDetails;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PagedResponse<UserDto> listUsers(Role role, UserStatus status, String search, Pageable pageable) {
        String normalizedSearch = trimToNull(search);
        Page<UserDto> page = userRepository.searchUsers(role, status, normalizedSearch, pageable)
                .map(UserDto::from);
        return PagedResponse.from(page);
    }

    @Transactional(readOnly = true)
    public UserDto getUserById(Long id) {
        return UserDto.from(findUser(id));
    }

    @Transactional
    public UserDto createUser(CreateUserRequest request, CustomUserDetails actor, String ipAddress) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists");
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setPhone(trimToNull(request.phone()));
        user.setRole(request.role());
        user.setStatus(request.status() != null ? request.status() : UserStatus.ACTIVE);
        user.setTokenVersion(0);

        User saved = userRepository.save(user);
        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "CREATE_USER",
                "USER",
                String.valueOf(saved.getId()),
                "Created user " + saved.getEmail() + " with role " + saved.getRole(),
                ipAddress
        );
        return UserDto.from(saved);
    }

    @Transactional
    public UserDto updateUser(Long id, UpdateUserRequest request, CustomUserDetails actor, String ipAddress) {
        User user = findUser(id);

        if (user.getId().equals(actor.getUserId())) {
            if (request.role() != Role.ADMIN) {
                throw new BadRequestException("Administrators cannot remove their own ADMIN role");
            }
            if (request.status() != UserStatus.ACTIVE) {
                throw new BadRequestException("Administrators cannot deactivate or lock their own account");
            }
        }

        boolean roleChanged = user.getRole() != request.role();
        boolean statusDeactivated = request.status() != UserStatus.ACTIVE && user.getStatus() != request.status();

        user.setFullName(request.fullName().trim());
        user.setPhone(trimToNull(request.phone()));
        user.setRole(request.role());
        user.setStatus(request.status());
        if (roleChanged || statusDeactivated) {
            user.setTokenVersion(user.getTokenVersion() + 1);
        }

        User saved = userRepository.save(user);
        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "UPDATE_USER",
                "USER",
                String.valueOf(saved.getId()),
                "Updated user " + saved.getEmail() + " (role=" + saved.getRole() + ", status=" + saved.getStatus() + ")",
                ipAddress
        );
        return UserDto.from(saved);
    }

    @Transactional
    public UserDto updateUserStatus(Long id, UpdateUserStatusRequest request, CustomUserDetails actor, String ipAddress) {
        User user = findUser(id);
        if (user.getId().equals(actor.getUserId()) && request.status() != UserStatus.ACTIVE) {
            throw new BadRequestException("Administrators cannot deactivate or lock their own account");
        }

        user.setStatus(request.status());
        if (request.status() != UserStatus.ACTIVE) {
            user.setTokenVersion(user.getTokenVersion() + 1);
        }

        User saved = userRepository.save(user);
        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "UPDATE_USER_STATUS",
                "USER",
                String.valueOf(saved.getId()),
                "Changed status of " + saved.getEmail() + " to " + saved.getStatus(),
                ipAddress
        );
        return UserDto.from(saved);
    }

    @Transactional(readOnly = true)
    public UserDto getMyProfile(Long userId) {
        return UserDto.from(findUser(userId));
    }

    @Transactional
    public UserDto updateMyProfile(CustomUserDetails actor, UpdateProfileRequest request, String ipAddress) {
        User user = findUser(actor.getUserId());
        user.setFullName(request.fullName().trim());
        user.setPhone(trimToNull(request.phone()));
        User saved = userRepository.save(user);

        auditService.log(
                saved.getId(),
                saved.getEmail(),
                saved.getRole().name(),
                "UPDATE_PROFILE",
                "USER",
                String.valueOf(saved.getId()),
                "Updated personal profile",
                ipAddress
        );
        return UserDto.from(saved);
    }

    @Transactional
    public void changeMyPassword(CustomUserDetails actor, ChangePasswordRequest request, String ipAddress) {
        User user = findUser(actor.getUserId());
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Current password is incorrect");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BadRequestException("New password must differ from current password");
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setTokenVersion(user.getTokenVersion() + 1);
        userRepository.save(user);

        auditService.log(
                user.getId(),
                user.getEmail(),
                user.getRole().name(),
                "CHANGE_PASSWORD",
                "USER",
                String.valueOf(user.getId()),
                "Password changed and prior sessions revoked",
                ipAddress
        );
    }

    private User findUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
