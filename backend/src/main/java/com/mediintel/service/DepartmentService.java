package com.mediintel.service;

import com.mediintel.dto.department.DepartmentDto;
import com.mediintel.dto.department.SaveDepartmentRequest;
import com.mediintel.entity.Department;
import com.mediintel.exception.ConflictException;
import com.mediintel.exception.ResourceNotFoundException;
import com.mediintel.repository.DepartmentRepository;
import com.mediintel.security.CustomUserDetails;
import com.mediintel.util.RequestUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final AuditService auditService;

    public DepartmentService(DepartmentRepository departmentRepository, AuditService auditService) {
        this.departmentRepository = departmentRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<DepartmentDto> listDepartments(boolean includeInactive) {
        List<Department> list = includeInactive
                ? departmentRepository.findAllByOrderByNameAsc()
                : departmentRepository.findAllByIsActiveTrueOrderByNameAsc();
        return list.stream().map(DepartmentDto::from).toList();
    }

    @Transactional
    public DepartmentDto createDepartment(SaveDepartmentRequest request, CustomUserDetails actor, String ipAddress) {
        String name = request.name().trim();
        String code = request.code().trim().toUpperCase();
        if (departmentRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Department name already exists: " + name);
        }
        if (departmentRepository.existsByCodeIgnoreCase(code)) {
            throw new ConflictException("Department code already exists: " + code);
        }

        Department dept = new Department();
        dept.setName(name);
        dept.setCode(code);
        dept.setDescription(RequestUtils.trimToNull(request.description()));
        dept.setIsActive(request.isActive() != null ? request.isActive() : true);
        Department saved = departmentRepository.save(dept);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "CREATE_DEPARTMENT",
                "DEPARTMENT",
                String.valueOf(saved.getId()),
                "Created department " + saved.getName() + " (" + saved.getCode() + ")",
                ipAddress
        );
        return DepartmentDto.from(saved);
    }

    @Transactional
    public DepartmentDto updateDepartment(Long id, SaveDepartmentRequest request, CustomUserDetails actor, String ipAddress) {
        Department dept = departmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + id));

        String name = request.name().trim();
        String code = request.code().trim().toUpperCase();
        if (!dept.getName().equalsIgnoreCase(name) && departmentRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Department name already exists: " + name);
        }
        if (!dept.getCode().equalsIgnoreCase(code) && departmentRepository.existsByCodeIgnoreCase(code)) {
            throw new ConflictException("Department code already exists: " + code);
        }

        dept.setName(name);
        dept.setCode(code);
        dept.setDescription(RequestUtils.trimToNull(request.description()));
        if (request.isActive() != null) {
            dept.setIsActive(request.isActive());
        }
        Department saved = departmentRepository.save(dept);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "UPDATE_DEPARTMENT",
                "DEPARTMENT",
                String.valueOf(saved.getId()),
                "Updated department " + saved.getName(),
                ipAddress
        );
        return DepartmentDto.from(saved);
    }
}
