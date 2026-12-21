package com.mediintel.repository;

import com.mediintel.entity.Staff;
import com.mediintel.entity.StaffType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StaffRepository extends JpaRepository<Staff, Long> {

    @EntityGraph(attributePaths = {"user", "department"})
    Optional<Staff> findByUserId(Long userId);

    @EntityGraph(attributePaths = {"user", "department"})
    List<Staff> findByStaffType(StaffType staffType);

    @EntityGraph(attributePaths = {"user", "department"})
    List<Staff> findAllByOrderByIdAsc();
}
