package cmc.mody.challenge.infrastructure.repository;

import cmc.mody.challenge.domain.GroupChallenge;
import cmc.mody.challenge.domain.GroupChallengeStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GroupChallengeRepository extends JpaRepository<GroupChallenge, Long> {
    List<GroupChallenge> findByGroupIdAndDeletedAtIsNull(Long groupId);

    boolean existsByGroupIdAndGlobalWeeklyChallengeIdAndDeletedAtIsNull(Long groupId, Long globalWeeklyChallengeId);

    List<GroupChallenge> findByGlobalWeeklyChallengeIdAndDeletedAtIsNull(Long globalWeeklyChallengeId);

    Optional<GroupChallenge> findFirstByChallengeIdAndGlobalWeeklyChallengeIdIsNotNullAndDeletedAtIsNull(
        Long challengeId
    );

    long countByGlobalWeeklyChallengeIdAndDeletedAtIsNull(Long globalWeeklyChallengeId);

    Optional<GroupChallenge> findByGroupIdAndChallengeIdInAndGroupChallengeStatusAndDeletedAtIsNull(
        Long groupId,
        Collection<Long> challengeIds,
        GroupChallengeStatus status
    );

    List<GroupChallenge> findAllByGroupIdAndChallengeIdInAndGroupChallengeStatusAndDeletedAtIsNull(
        Long groupId,
        Collection<Long> challengeIds,
        GroupChallengeStatus status
    );

    List<GroupChallenge> findByGroupIdAndChallengeIdInAndGroupChallengeStatusInAndDeletedAtIsNullOrderByEndedAtAscIdAsc(
        Long groupId,
        Collection<Long> challengeIds,
        Collection<GroupChallengeStatus> statuses
    );

    Optional<GroupChallenge> findByIdAndGroupIdAndDeletedAtIsNull(Long id, Long groupId);

    Optional<GroupChallenge> findByIdAndDeletedAtIsNull(Long id);

    @Query("""
        select gc from GroupChallenge gc
         where gc.groupId = :groupId
           and gc.challengeId in :challengeIds
           and gc.groupChallengeStatus = :status
           and gc.deletedAt is null
         order by gc.completedAt desc, gc.id desc
        """)
    List<GroupChallenge> findByStatusLatestFirst(
        @Param("groupId") Long groupId,
        @Param("challengeIds") Collection<Long> challengeIds,
        @Param("status") GroupChallengeStatus status,
        Limit limit
    );

    default Optional<GroupChallenge> findLatestByStatus(
        Long groupId,
        Collection<Long> challengeIds,
        GroupChallengeStatus status
    ) {
        return findByStatusLatestFirst(groupId, challengeIds, status, Limit.of(1)).stream().findFirst();
    }

    /** date가 기간(startsOn~endsOn) 안에 있는 그룹 챌린지를 마감이 빠른 순으로 찾는다. */
    @Query("""
        select gc from GroupChallenge gc
         where gc.groupId = :groupId
           and gc.challengeId in :challengeIds
           and gc.groupChallengeStatus in :statuses
           and gc.startsOn <= :date
           and gc.endsOn >= :date
           and gc.deletedAt is null
         order by gc.endsOn asc, gc.id asc
        """)
    List<GroupChallenge> findOpenOn(
        @Param("groupId") Long groupId,
        @Param("challengeIds") Collection<Long> challengeIds,
        @Param("statuses") Collection<GroupChallengeStatus> statuses,
        @Param("date") LocalDate date
    );

    @Query("""
        select count(gc) from GroupChallenge gc
         where gc.groupId = :groupId
           and gc.groupChallengeStatus = :status
           and gc.completedAt >= :startAt
           and gc.completedAt < :endAt
           and gc.deletedAt is null
        """)
    long countCompletedBetween(
        @Param("groupId") Long groupId,
        @Param("status") GroupChallengeStatus status,
        @Param("startAt") LocalDateTime startAt,
        @Param("endAt") LocalDateTime endAt
    );
}
