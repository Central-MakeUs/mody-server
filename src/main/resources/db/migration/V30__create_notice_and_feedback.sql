-- 마이페이지 공지사항. 게시일은 created_at이고, 삭제는 deleted_at으로 한다.
CREATE TABLE IF NOT EXISTS notice (
    id BIGINT NOT NULL,
    title VARCHAR(100) NOT NULL,
    content VARCHAR(5000) NOT NULL,
    created_by VARCHAR(320) NOT NULL,
    updated_by VARCHAR(320) NULL,
    created_at DATETIME(6),
    updated_at DATETIME(6),
    deleted_at DATETIME(6),
    status VARCHAR(255),
    PRIMARY KEY (id)
);

-- 마이페이지 "모디에게 의견 보내기".
CREATE TABLE IF NOT EXISTS feedback (
    id BIGINT NOT NULL,
    member_id BIGINT NOT NULL,
    feedback_type VARCHAR(30) NOT NULL,
    content VARCHAR(1000) NOT NULL,
    created_at DATETIME(6),
    updated_at DATETIME(6),
    deleted_at DATETIME(6),
    status VARCHAR(255),
    PRIMARY KEY (id),
    INDEX idx_feedback_member (member_id)
);
