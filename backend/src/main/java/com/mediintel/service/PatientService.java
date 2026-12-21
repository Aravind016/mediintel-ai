package com.mediintel.service;

import com.mediintel.dto.PagedResponse;
import com.mediintel.dto.patient.CreatePatientRequest;
import com.mediintel.dto.patient.PatientDto;
import com.mediintel.dto.patient.UpdateMyPatientProfileRequest;
import com.mediintel.dto.patient.UpdatePatientRequest;
import com.mediintel.entity.Doctor;
import com.mediintel.entity.Gender;
import com.mediintel.entity.Patient;
import com.mediintel.entity.Role;
import com.mediintel.entity.User;
import com.mediintel.entity.UserStatus;
import com.mediintel.exception.ConflictException;
import com.mediintel.exception.ResourceNotFoundException;
import com.mediintel.repository.DoctorRepository;
import com.mediintel.repository.PatientRepository;
import com.mediintel.repository.UserRepository;
import com.mediintel.security.CustomUserDetails;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.Period;
import java.time.Year;
import java.util.UUID;

@Service
public class PatientService {

    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public PatientService(
            PatientRepository patientRepository,
            DoctorRepository doctorRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuditService auditService
    ) {
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional
    public Patient createUserAndPatient(
            String fullName,
            String email,
            String rawPassword,
            String phone,
            Gender gender,
            LocalDate dateOfBirth,
            Integer age,
            String bloodGroup,
            String address,
            String emergencyContactName,
            String emergencyContactPhone,
            String allergies,
            String chronicConditions,
            String medicalHistorySummary
    ) {
        String normalizedEmail = email.trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists");
        }

        String effectivePassword = (rawPassword != null && !rawPassword.isBlank())
                ? rawPassword
                : UUID.randomUUID().toString();

        User user = new User();
        user.setFullName(fullName.trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(effectivePassword));
        user.setPhone(trimToNull(phone));
        user.setRole(Role.PATIENT);
        user.setStatus(UserStatus.ACTIVE);
        user.setTokenVersion(0);
        User savedUser = userRepository.save(user);

        Patient patient = new Patient();
        patient.setUser(savedUser);
        patient.setPatientCode(generateUniquePatientCode());
        patient.setGender(gender);
        patient.setDateOfBirth(dateOfBirth);
        patient.setAge(resolveAge(age, dateOfBirth));
        patient.setBloodGroup(trimToNull(bloodGroup));
        patient.setAddress(trimToNull(address));
        patient.setEmergencyContactName(trimToNull(emergencyContactName));
        patient.setEmergencyContactPhone(trimToNull(emergencyContactPhone));
        patient.setAllergies(trimToNull(allergies));
        patient.setChronicConditions(trimToNull(chronicConditions));
        patient.setMedicalHistorySummary(trimToNull(medicalHistorySummary));
        return patientRepository.save(patient);
    }

    @Transactional
    public PatientDto registerPatientByStaff(CreatePatientRequest request, CustomUserDetails actor, String ipAddress) {
        Patient saved = createUserAndPatient(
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
                request.allergies(),
                request.chronicConditions(),
                request.medicalHistorySummary()
        );

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "CREATE_PATIENT",
                "PATIENT",
                String.valueOf(saved.getId()),
                "Registered patient " + saved.getPatientCode(),
                ipAddress
        );
        return PatientDto.from(saved);
    }

    @Transactional(readOnly = true)
    public PagedResponse<PatientDto> listPatients(
            Gender gender,
            String bloodGroup,
            String search,
            boolean assignedOnly,
            CustomUserDetails actor,
            Pageable pageable
    ) {
        if (actor != null && actor.getRole() == Role.DOCTOR && assignedOnly) {
            Doctor doc = doctorRepository.findByUserId(actor.getUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));
            Page<PatientDto> page = patientRepository
                    .searchAssignedPatientsForDoctor(doc.getId(), gender, trimToNull(bloodGroup), trimToNull(search), pageable)
                    .map(PatientDto::from);
            return PagedResponse.from(page);
        }
        Page<PatientDto> page = patientRepository
                .searchPatients(gender, trimToNull(bloodGroup), trimToNull(search), pageable)
                .map(PatientDto::from);
        return PagedResponse.from(page);
    }

    @Transactional(readOnly = true)
    public PatientDto getPatientById(Long id, CustomUserDetails actor) {
        Patient patient = patientRepository.findWithUserById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found with id: " + id));
        if (actor.getRole() == Role.PATIENT && !patient.getUser().getId().equals(actor.getUserId())) {
            throw new AccessDeniedException("Patients can only access their own profile");
        }
        return PatientDto.from(patient);
    }

    @Transactional(readOnly = true)
    public PatientDto getMyPatientProfile(CustomUserDetails actor) {
        Patient patient = patientRepository.findByUserId(actor.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found"));
        return PatientDto.from(patient);
    }

    @Transactional
    public PatientDto updatePatient(Long id, UpdatePatientRequest request, CustomUserDetails actor, String ipAddress) {
        Patient patient = patientRepository.findWithUserById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found with id: " + id));

        User user = patient.getUser();
        user.setFullName(request.fullName().trim());
        user.setPhone(trimToNull(request.phone()));
        userRepository.save(user);

        patient.setGender(request.gender());
        patient.setDateOfBirth(request.dateOfBirth());
        patient.setAge(resolveAge(request.age(), request.dateOfBirth()));
        patient.setBloodGroup(trimToNull(request.bloodGroup()));
        patient.setAddress(trimToNull(request.address()));
        patient.setEmergencyContactName(trimToNull(request.emergencyContactName()));
        patient.setEmergencyContactPhone(trimToNull(request.emergencyContactPhone()));
        patient.setAllergies(trimToNull(request.allergies()));
        patient.setChronicConditions(trimToNull(request.chronicConditions()));
        patient.setMedicalHistorySummary(trimToNull(request.medicalHistorySummary()));
        Patient saved = patientRepository.save(patient);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "UPDATE_PATIENT",
                "PATIENT",
                String.valueOf(saved.getId()),
                "Updated patient " + saved.getPatientCode(),
                ipAddress
        );
        return PatientDto.from(saved);
    }

    @Transactional
    public PatientDto updateMyPatientProfile(CustomUserDetails actor, UpdateMyPatientProfileRequest request, String ipAddress) {
        Patient patient = patientRepository.findByUserId(actor.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found"));

        User user = patient.getUser();
        user.setFullName(request.fullName().trim());
        user.setPhone(trimToNull(request.phone()));
        userRepository.save(user);

        patient.setGender(request.gender());
        patient.setDateOfBirth(request.dateOfBirth());
        patient.setAge(resolveAge(request.age(), request.dateOfBirth()));
        patient.setBloodGroup(trimToNull(request.bloodGroup()));
        patient.setAddress(trimToNull(request.address()));
        patient.setEmergencyContactName(trimToNull(request.emergencyContactName()));
        patient.setEmergencyContactPhone(trimToNull(request.emergencyContactPhone()));
        patient.setAllergies(trimToNull(request.allergies()));
        Patient saved = patientRepository.save(patient);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "UPDATE_MY_PATIENT_PROFILE",
                "PATIENT",
                String.valueOf(saved.getId()),
                "Patient updated personal details for " + saved.getPatientCode(),
                ipAddress
        );
        return PatientDto.from(saved);
    }

    private String generateUniquePatientCode() {
        long sequence = patientRepository.count() + 1;
        String year = String.valueOf(Year.now().getValue());
        String candidate;
        do {
            candidate = String.format("PAT-%s-%04d", year, sequence);
            sequence++;
        } while (patientRepository.existsByPatientCode(candidate));
        return candidate;
    }

    private Integer resolveAge(Integer providedAge, LocalDate dob) {
        if (providedAge != null) {
            return providedAge;
        }
        if (dob != null && !dob.isAfter(LocalDate.now())) {
            return Period.between(dob, LocalDate.now()).getYears();
        }
        return null;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
