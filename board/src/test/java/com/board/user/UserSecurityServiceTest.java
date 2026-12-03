package com.board.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

/**
 * 저장된 사용자 정보가 인증용 객체로 옮겨지고 사용자명에 맞는 권한이 부여되는지 확인합니다.
 * 별도 로그인 요청 없이 Spring Security에 전달할 결과 객체와 사용자 미존재 예외를 검증합니다.
 */
@ExtendWith(MockitoExtension.class)
class UserSecurityServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserSecurityService userSecurityService;

    @ParameterizedTest
    @CsvSource({"admin, ROLE_ADMIN", "reader, ROLE_USER"})
    void loadsStoredCredentialsAndAssignsRole(String username, String role) {
        SiteUser user = new SiteUser();
        user.setUsername(username);
        user.setPassword("stored-password-hash");
        when(userRepository.findByusername(username)).thenReturn(Optional.of(user));

        UserDetails details = userSecurityService.loadUserByUsername(username);

        assertThat(details.getUsername()).isEqualTo(username);
        assertThat(details.getPassword()).isEqualTo("stored-password-hash");
        assertThat(details.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly(role);
    }

    @Test
    void refusesLoginLookupForUnknownUser() {
        when(userRepository.findByusername("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userSecurityService.loadUserByUsername("missing"))
                .isInstanceOf(UsernameNotFoundException.class);
    }
}
