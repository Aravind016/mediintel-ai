package com.mediintel.repository;

import com.mediintel.entity.Ward;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WardRepository extends JpaRepository<Ward, Long> {
    boolean existsByNameIgnoreCase(String name);
    List<Ward> findAllByOrderByIdAsc();
}
