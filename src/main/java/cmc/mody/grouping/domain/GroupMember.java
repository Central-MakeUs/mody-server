package cmc.mody.grouping.domain;

import cmc.mody.common.domain.BaseEntity;
import cmc.mody.member.domain.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.DynamicUpdate;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@DynamicUpdate
@Table(
        name = "group_member",
        indexes = {
                @Index(name = "idx_group_member_member", columnList = "member_id"),
                @Index(name = "idx_group_member_group", columnList = "group_id")
        }
)
public class GroupMember extends BaseEntity {
    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(name = "group_id", nullable = false)
    private Long groupId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GroupMemberStatus groupMemberStatus = GroupMemberStatus.JOINED;

    @Column(name = "display_nickname", length = 14)
    private String displayNickname;

    @Column(name = "display_profile_image_key", length = Member.MAX_PROFILE_IMAGE_KEY_LENGTH)
    private String displayProfileImageKey;

    @Column(name = "joined_at", nullable = false)
    private LocalDateTime joinedAt;

    @Column(name = "left_at")
    private LocalDateTime leftAt;

    @Column(name = "display_order")
    private Integer displayOrder;

    public void updateDisplayOrder(int displayOrder) {
        this.displayOrder = displayOrder;
    }

    public GroupMember(Long id, Long memberId, Long groupId, LocalDateTime joinedAt) {
        super(id);
        this.memberId = memberId;
        this.groupId = groupId;
        this.joinedAt = joinedAt;
    }

    public GroupMember(
        Long id,
        Long memberId,
        Long groupId,
        String displayNickname,
        String displayProfileImageKey,
        LocalDateTime joinedAt
    ) {
        this(id, memberId, groupId, joinedAt);
        this.displayNickname = displayNickname;
        this.displayProfileImageKey = displayProfileImageKey;
    }

    /** 회원의 현재 닉네임과 프로필 이미지를 그룹 표시 정보로 복사해 참여시킨다. */
    public static GroupMember join(Long id, Member member, Long groupId, LocalDateTime joinedAt) {
        return new GroupMember(
            id,
            member.getId(),
            groupId,
            member.getNickname(),
            member.getProfileImageKey(),
            joinedAt
        );
    }

    public void leave(LocalDateTime leftAt) {
        this.groupMemberStatus = GroupMemberStatus.LEFT;
        this.leftAt = leftAt;
        delete();
    }

    /** 그날 그룹에 속해 있었는지. 참여한 날부터 포함하고, 나간 날은 뺀다. */
    public boolean wasJoinedOn(LocalDate date) {
        LocalDate joinedDate = joinedAt.toLocalDate();
        boolean joinedByThen = !joinedDate.isAfter(date);
        boolean notLeftYet = leftAt == null || leftAt.toLocalDate().isAfter(date);
        return joinedByThen && notLeftYet;
    }

    /** 그룹 닉네임이 없으면 회원 닉네임을 쓴다. */
    public String displayName(Member member) {
        return displayNickname == null ? member.getNickname() : displayNickname;
    }

    public void updateDisplayNickname(String displayNickname) {
        this.displayNickname = displayNickname;
    }

    public void updateDisplayProfileImageKey(String displayProfileImageKey) {
        this.displayProfileImageKey = displayProfileImageKey;
    }
}
