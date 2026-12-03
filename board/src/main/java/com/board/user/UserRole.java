package com.board.user;

import lombok.Getter;


/** 인증된 사용자에게 부여할 권한 문자열을 Spring Security의 ROLE_ 접두사 규칙에 맞춰 정의합니다. */
@Getter
public enum UserRole {
    ADMIN("ROLE_ADMIN"),
    USER("ROLE_USER");

    UserRole(String value) {
        this.value = value;
    }

    private String value;
}

