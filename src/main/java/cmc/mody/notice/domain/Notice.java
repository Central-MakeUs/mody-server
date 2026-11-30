package cmc.mody.notice.domain;

import cmc.mody.common.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 마이페이지 공지사항. 게시일은 등록 시각(createdAt)이고, 삭제하면 앱 목록에서 사라진다. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "notice")
public class Notice extends BaseEntity {
    public static final int TITLE_MAX_LENGTH = 100;
    public static final int CONTENT_MAX_LENGTH = 5000;

    @Column(name = "title", nullable = false, length = TITLE_MAX_LENGTH)
    private String title;

    @Column(name = "content", nullable = false, length = CONTENT_MAX_LENGTH)
    private String content;

    @Column(name = "created_by", nullable = false, length = 320)
    private String createdBy;

    @Column(name = "updated_by", length = 320)
    private String updatedBy;

    public Notice(Long id, String title, String content, String createdBy) {
        super(id);
        this.title = title;
        this.content = content;
        this.createdBy = createdBy;
    }

    public void update(String title, String content, String updatedBy) {
        this.title = title;
        this.content = content;
        this.updatedBy = updatedBy;
    }
}
