package com.mediintel.repository;

import com.mediintel.entity.Department;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DepartmentRepository extends JpaRepository<Department, Long> {
    boolean existsByNameIgnoreCase(String name);
    boolean existsByCodeIgnoreCase(String code);
    List<Department> findAllByIsActiveTrueOrderByNameAsc();
    List<Department> findAllByOrderByNameAsc();
}
