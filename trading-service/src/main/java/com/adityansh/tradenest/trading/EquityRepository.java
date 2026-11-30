package com.adityansh.tradenest.trading;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface EquityRepository extends JpaRepository<EquitySnapshot, Long> {
    List<EquitySnapshot> findByUserIdAndTsAfterOrderByTsAsc(Long userId, Instant after);

    @Modifying
    @Query("delete from EquitySnapshot e where e.ts < :cutoff")
    int deleteOlderThan(@Param("cutoff") Instant cutoff);
}
