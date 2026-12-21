package com.mediintel.service;

import com.mediintel.dto.PagedResponse;
import com.mediintel.dto.doctor.*;
import com.mediintel.entity.AppointmentStatus;
import com.mediintel.entity.Department;
import com.mediintel.entity.Doctor;
import com.mediintel.entity.Role;
import com.mediintel.entity.User;
import com.mediintel.entity.UserStatus;
import com.mediintel.exception.ConflictException;
import com.mediintel.exception.ResourceNotFoundException;
import com.mediintel.repository.AppointmentRepository;
import com.mediintel.repository.DepartmentRepository;
import com.mediintel.repository.DoctorRepository;
import com.mediintel.repository.UserRepository;
import com.mediintel.security.CustomUserDetails;
import com.mediintel.util.RequestUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Year;

@Service
public class DoctorService {

    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final AppointmentRepository appointmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public DoctorService(
            DoctorRepository doctorRepository,
            UserRepository userRepository,
            DepartmentRepository departmentRepository,
            AppointmentRepository appointmentRepository,
            PasswordEncoder passwordEncoder,
            AuditService auditService
    ) {
        this.doctorRepository = doctorRepository;
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.appointmentRepository = appointmentRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PagedResponse<DoctorDto> listDoctors(
            Long departmentId,
            Boolean available,
            String specialization,
            String search,
            Pageable pageable
    ) {
        Page<DoctorDto> page = doctorRepository.searchDoctors(
                departmentId,
                available,
                RequestUtils.trimToNull(specialization),
                RequestUtils.trimToNull(search),
                pageable
        ).map(DoctorDto::from);
        return PagedResponse.from(page);
    }

    @Transactional(readOnly = true)
    public DoctorDto getDoctorById(Long id) {
        Doctor doctor = doctorRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found with id: " + id));
        return DoctorDto.from(doctor);
    }

    @Transactional(readOnly = true)
    public DoctorDto getMyDoctorProfile(CustomUserDetails actor) {
        Doctor doctor = doctorRepository.findByUserId(actor.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));
        return DoctorDto.from(doctor);
    }

    @Transactional
    public DoctorDto createDoctor(CreateDoctorRequest request, CustomUserDetails actor, String ipAddress) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists");
        }
        String license = request.licenseNumber().trim().toUpperCase();
        if (doctorRepository.existsByLicenseNumberIgnoreCase(license)) {
            throw new ConflictException("A doctor with this license number already exists");
        }

        Department department = departmentRepository.findById(request.departmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + request.departmentId()));

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setPhone(RequestUtils.trimToNull(request.phone()));
        user.setRole(Role.DOCTOR);
        user.setStatus(UserStatus.ACTIVE);
        user.setTokenVersion(0);
        User savedUser = userRepository.save(user);

        Doctor doctor = new Doctor();
        doctor.setUser(savedUser);
        doctor.setDepartment(department);
        doctor.setDoctorCode(generateUniqueDoctorCode());
        doctor.setLicenseNumber(license);
        doctor.setSpecialization(request.specialization().trim());
        doctor.setQualifications(request.qualifications().trim());
        doctor.setExperienceYears(request.experienceYears() != null ? request.experienceYears() : 0);
        doctor.setConsultationFee(request.consultationFee());
        doctor.setIsAvailable(request.isAvailable() != null ? request.isAvailable() : true);
        doctor.setMaxDailyAppointments(request.maxDailyAppointments() != null ? request.maxDailyAppointments() : 20);
        Doctor savedDoctor = doctorRepository.save(doctor);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "CREATE_DOCTOR",
                "DOCTOR",
                String.valueOf(savedDoctor.getId()),
                "Registered doctor " + savedDoctor.getDoctorCode() + " in " + department.getName(),
                ipAddress
        );
        return DoctorDto.from(savedDoctor);
    }

    @Transactional
    public DoctorDto updateDoctor(Long id, UpdateDoctorRequest request, CustomUserDetails actor, String ipAddress) {
        Doctor doctor = doctorRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found with id: " + id));
        Department department = departmentRepository.findById(request.departmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + request.departmentId()));

        User user = doctor.getUser();
        user.setFullName(request.fullName().trim());
        user.setPhone(RequestUtils.trimToNull(request.phone()));
        userRepository.save(user);

        doctor.setDepartment(department);
        doctor.setSpecialization(request.specialization().trim());
        doctor.setQualifications(request.qualifications().trim());
        if (request.experienceYears() != null) {
            doctor.setExperienceYears(request.experienceYears());
        }
        doctor.setConsultationFee(request.consultationFee());
        doctor.setIsAvailable(request.isAvailable());
        doctor.setMaxDailyAppointments(request.maxDailyAppointments());
        Doctor saved = doctorRepository.save(doctor);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "UPDATE_DOCTOR",
                "DOCTOR",
                String.valueOf(saved.getId()),
                "Updated doctor " + saved.getDoctorCode(),
                ipAddress
        );
        return DoctorDto.from(saved);
    }

    @Transactional
    public DoctorDto updateMyDoctorProfile(CustomUserDetails actor, UpdateMyDoctorProfileRequest request, String ipAddress) {
        Doctor doctor = doctorRepository.findByUserId(actor.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));

        User user = doctor.getUser();
        user.setFullName(request.fullName().trim());
        user.setPhone(RequestUtils.trimToNull(request.phone()));
        userRepository.save(user);

        doctor.setSpecialization(request.specialization().trim());
        doctor.setQualifications(request.qualifications().trim());
        if (request.experienceYears() != null) {
            doctor.setExperienceYears(request.experienceYears());
        }
        if (request.consultationFee() != null) {
            doctor.setConsultationFee(request.consultationFee());
        }
        if (request.isAvailable() != null) {
            doctor.setIsAvailable(request.isAvailable());
        }
        Doctor saved = doctorRepository.save(doctor);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "UPDATE_MY_DOCTOR_PROFILE",
                "DOCTOR",
                String.valueOf(saved.getId()),
                "Doctor updated own profile " + saved.getDoctorCode(),
                ipAddress
        );
        return DoctorDto.from(saved);
    }

    @Transactional
    public DoctorDto updateAvailability(Long id, boolean isAvailable, CustomUserDetails actor, String ipAddress) {
        Doctor doctor = doctorRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found with id: " + id));
        enforceAdminOrOwner(doctor, actor);

        doctor.setIsAvailable(isAvailable);
        Doctor saved = doctorRepository.save(doctor);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "UPDATE_DOCTOR_AVAILABILITY",
                "DOCTOR",
                String.valueOf(saved.getId()),
                "Set availability=" + isAvailable + " for " + saved.getDoctorCode(),
                ipAddress
        );
        return DoctorDto.from(saved);
    }

    @Transactional(readOnly = true)
    public DoctorWorkloadDto getDoctorWorkload(Long id, CustomUserDetails actor) {
        Doctor doctor = doctorRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found with id: " + id));
        enforceAdminOrOwner(doctor, actor);

        long upcoming = appointmentRepository.countByDoctorIdAndStatusIn(
                doctor.getId(), AppointmentService.ACTIVE_APPOINTMENT_STATUSES);
        long completed = appointmentRepository.countByDoctorIdAndStatusIn(
                doctor.getId(), java.util.Set.of(AppointmentStatus.COMPLETED));
        long cancelled = appointmentRepository.countByDoctorIdAndStatusIn(
                doctor.getId(), java.util.Set.of(AppointmentStatus.CANCELLED));

        return new DoctorWorkloadDto(
                doctor.getId(),
                doctor.getDoctorCode(),
                doctor.getUser().getFullName(),
                doctor.getDepartment().getName(),
                doctor.getSpecialization(),
                doctor.getIsAvailable(),
                doctor.getMaxDailyAppointments(),
                upcoming,
                completed,
                cancelled
        );
    }

    private void enforceAdminOrOwner(Doctor doctor, CustomUserDetails actor) {
        if (actor.getRole() == Role.ADMIN) {
            return;
        }
        if (actor.getRole() == Role.DOCTOR && doctor.getUser().getId().equals(actor.getUserId())) {
            return;
        }
        throw new AccessDeniedException("Only an administrator or the doctor themselves can access this action");
    }

    private String generateUniqueDoctorCode() {
        long sequence = doctorRepository.count() + 1;
        String year = String.valueOf(Year.now().getValue());
        String candidate;
        do {
            candidate = String.format("DOC-%s-%04d", year, sequence);
            sequence++;
        } while (doctorRepository.existsByDoctorCode(candidate));
        return candidate;
    }
}
