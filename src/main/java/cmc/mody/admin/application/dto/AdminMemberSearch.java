package cmc.mody.admin.application.dto;

/** 관리자 회원 검색 조건. keyword는 닉네임이나 회원 ID, state는 ALL·ACTIVE·WITHDRAWN이다. */
public record AdminMemberSearch(String keyword, String state, String loginType) {
}
