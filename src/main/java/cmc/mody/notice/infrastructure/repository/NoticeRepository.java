package cmc.mody.notice.infrastructure.repository;

import cmc.mody.notice.domain.Notice;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NoticeRepository extends JpaRepository<Notice, Long> {
    /** id는 Snowflake라 등록 순서와 같다. 최신순 커서 페이지에 쓴다. */
    List<Notice> findByDeletedAtIsNullOrderByIdDesc(Pageable pageable);

    List<Notice> findByDeletedAtIsNullAndIdLessThanOrderByIdDesc(Long cursor, Pageable pageable);

    Optional<Notice> findByIdAndDeletedAtIsNull(Long id);
}
