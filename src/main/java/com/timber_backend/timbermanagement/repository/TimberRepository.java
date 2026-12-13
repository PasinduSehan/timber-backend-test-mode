package com.timber_backend.timbermanagement.repository;

import com.timber_backend.timbermanagement.model.TimberItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TimberRepository extends JpaRepository<TimberItem, Long> {

    // Method නමෙන්ම Spring Data JPA ඉබේම SQL LIKE query එක හදනවා
    List<TimberItem> findByWoodTypeContainingIgnoreCase(String woodType);

    // Threshold එකට වඩා අඩු stock items හොයන්න
    List<TimberItem> findByVolumeCubicFtLessThanEqual(double threshold);
}