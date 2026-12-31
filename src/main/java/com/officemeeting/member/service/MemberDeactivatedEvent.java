package com.officemeeting.member.service;

/** 계정이 비활성화되었음을 알린다. member가 다른 도메인을 직접 부르면 순환 참조가 생기므로 이벤트를 쓴다. */
public record MemberDeactivatedEvent(Long memberId) {

}
