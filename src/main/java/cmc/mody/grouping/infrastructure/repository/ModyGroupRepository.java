package cmc.mody.grouping.infrastructure.repository;

import cmc.mody.grouping.domain.ModyGroup;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ModyGroupRepository extends JpaRepository<ModyGroup, Long> {
    boolean existsByCode(String code);

    Optional<ModyGroup> findByCodeAndDeletedAtIsNull(String code);

    Optional<ModyGroup> findByLegacyCodeAndDeletedAtIsNull(String code);

    List<ModyGroup> findByDeletedAtIsNullOrderByCreatedAtDesc();

    /** 그룹의 챌린지 상태를 바꾸는 요청을 한 줄로 세우기 위해 그룹 행을 잠근다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from ModyGroup g where g.id = :groupId")
    Optional<ModyGroup> findByIdForUpdate(@Param("groupId") Long groupId);
}
