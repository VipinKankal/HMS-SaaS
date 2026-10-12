package com.hms.opd.queue;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.hms.opd.OpdVisit;
import java.util.List;
import java.util.UUID;

@Repository
public interface OpdQueueRepository extends org.springframework.data.jpa.repository.JpaRepository<OpdVisit, UUID> {

    @Query("SELECT v FROM OpdVisit v WHERE v.branchId = :branchId AND v.status IN :statuses ORDER BY v.createdAt ASC")
    Page<OpdVisit> findQueue(@Param("branchId") UUID branchId, @Param("statuses") List<String> statuses, Pageable pageable);
}
