package com.hms.modules.opd.queue;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.UUID;

import com.hms.modules.opd.entity.OpdVisit;
public interface OpdQueueRepository extends org.springframework.data.jpa.repository.JpaRepository<OpdVisit, UUID> {

    @Query("SELECT v FROM OpdVisit v WHERE v.branchId = :branchId AND v.status IN :statuses ORDER BY v.createdAt ASC")
    Page<OpdVisit> findQueue(@Param("branchId") UUID branchId, @Param("statuses") List<String> statuses, Pageable pageable);
}
