package com.mediintel.service;

import com.mediintel.dto.auth.AuthResponse;
import com.mediintel.dto.auth.LoginRequest;
import com.mediintel.dto.auth.RegisterRequest;
import com.mediintel.dto.auth.UserSummaryDto;
import com.mediintel.entity.Patient;
import com.mediintel.entity.Role;
import com.mediintel.entity.User;
import com.mediintel.exception.ResourceNotFoundException;
import com.mediintel.repository.PatientRepository;
import com.mediintel.repository.UserRepository;
import com.mediintel.security.CustomUserDetails;
import com.mediintel.security.JwtProperties;
import com.mediintel.security.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PatientRepository patientRepository;
    private final PatientService patientService;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final AuditService auditService;

    public AuthService(
            UserRepository userRepository,
            PatientRepository patientRepository,
            PatientService patientService,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            JwtProperties jwtProperties,
            AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.patientRepository = patientRepository;
        this.patientService = patientService;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.jwtProperties = jwtProperties;
        this.auditService = auditService;
    }

    @Transactional
    public AuthResponse registerPatient(RegisterRequest request, String ipAddress) {
        Patient savedPatient = patientService.createUserAndPatient(
                request.fullName(),
                request.email(),
                request.password(),
                request.phone(),
                request.gender(),
                request.dateOfBirth(),
                request.age(),
                request.bloodGroup(),
                request.address(),
                request.emergencyContactName(),
                request.emergencyContactPhone(),
                null,
                null,
                null
        );

        User savedUser = savedPatient.getUser();
        CustomUserDetails userDetails = new CustomUserDetails(savedUser);
        String token = jwtService.generateToken(userDetails);

        auditService.log(
                savedUser.getId(),
                savedUser.getEmail(),
                savedUser.getRole().name(),
                "REGISTER_PATIENT",
                "PATIENT",
                String.valueOf(savedPatient.getId()),
                "Self-registered patient " + savedPatient.getPatientCode(),
                ipAddress
        );

        return new AuthResponse(
                token,
                "Bearer",
                jwtProperties.getExpirationMs(),
                toSummary(savedUser, savedPatient.getPatientCode())
        );
    }

    @Transactional
    public AuthResponse login(LoginRequest request, String ipAddress) {
        String normalizedEmail = request.email().trim().toLowerCase();
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
        );

        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
        User user = userRepository.findById(userDetails.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        String token = jwtService.generateToken(userDetails);
        String patientCode = resolvePatientCode(user);

        auditService.log(
                user.getId(),
                user.getEmail(),
                user.getRole().name(),
                "LOGIN_SUCCESS",
                "USER",
                String.valueOf(user.getId()),
                "User logged in",
                ipAddress
        );

        return new AuthResponse(
                token,
                "Bearer",
                jwtProperties.getExpirationMs(),
                toSummary(user, patientCode)
        );
    }

    @Transactional
    public void logout(Long userId, String ipAddress) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.setTokenVersion(user.getTokenVersion() + 1);
        userRepository.save(user);

        auditService.log(
                user.getId(),
                user.getEmail(),
                user.getRole().name(),
                "LOGOUT",
                "USER",
                String.valueOf(user.getId()),
                "Session invalidated via token_version increment",
                ipAddress
        );
    }

    @Transactional(readOnly = true)
    public UserSummaryDto getCurrentUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return toSummary(user, resolvePatientCode(user));
    }

    private String resolvePatientCode(User user) {
        if (user.getRole() != Role.PATIENT) {
            return null;
        }
        return patientRepository.findByUserId(user.getId())
                .map(Patient::getPatientCode)
                .orElse(null);
    }

    private UserSummaryDto toSummary(User user, String patientCode) {
        return new UserSummaryDto(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole(),
                user.getStatus(),
                patientCode
        );
    }
}
