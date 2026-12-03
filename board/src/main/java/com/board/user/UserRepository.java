package com.board.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** 회원 정보 저장과 로그인의 사용자명 조회에 사용하는 JPA 저장소입니다. */
public interface UserRepository extends JpaRepository<SiteUser, Long> {
    // 인증에서는 내부 PK 대신 폼에 입력한 사용자명으로 회원을 찾습니다.
    Optional<SiteUser> findByusername(String username);
}
