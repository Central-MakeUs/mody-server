package cmc.mody.challenge.domain;

import cmc.mody.grouping.domain.GroupMember;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 주간 챌린지 인증 수와, 인증한 그룹원 중 지금도 그룹에 있는 사람을 섞은 순서로 담는다. */
public record ProofParticipants(int proofCount, List<GroupMember> members) {

    public static ProofParticipants shuffled(List<ChallengeProof> proofs, Map<Long, GroupMember> membersById) {
        List<GroupMember> members = new ArrayList<>(proofs.stream()
            .map(proof -> membersById.get(proof.getMemberId()))
            .filter(Objects::nonNull)
            .toList());
        Collections.shuffle(members);
        return new ProofParticipants(proofs.size(), List.copyOf(members));
    }

    public String representativeNickname() {
        return members.stream()
            .map(GroupMember::getDisplayNickname)
            .findFirst()
            .orElse(null);
    }

    public List<GroupMember> representatives(int limit) {
        return members.stream().limit(limit).toList();
    }
}
