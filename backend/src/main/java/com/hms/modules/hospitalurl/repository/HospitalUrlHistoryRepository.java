package com.hms.modules.hospitalurl.repository;

import com.hms.modules.hospitalurl.entity.HospitalUrlHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.UUID;
import java.util.List;

@Repository
public interface HospitalUrlHistoryRepository extends JpaRepository<HospitalUrlHistory, UUID> {

    List<HospitalUrlHistory> findByHospitalUrlIdOrderByCreatedAtDesc(UUID hospitalUrlId);
}
