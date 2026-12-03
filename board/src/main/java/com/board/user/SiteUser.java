package com.board.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import lombok.Getter;
import lombok.Setter;

/** 로그인에 쓰는 사용자명과 비밀번호 해시, 회원 이메일을 보관하는 엔티티입니다. */
@Getter
@Setter
@Entity
public class SiteUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 같은 이름으로 여러 회원이 가입하면 로그인 대상을 하나로 정할 수 없으므로 DB에서 중복을 막습니다.
    @Column(unique = true)
    private String username;

    private String password;

    // 이메일 중복도 DB 제약으로 다뤄 여러 가입 요청이 동시에 들어올 때 동일한 기준을 적용합니다.
    @Column(unique = true)
    private String email;
}
