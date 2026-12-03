package com.board.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.board.DataNotFoundException;

/** 회원 서비스가 비밀번호 인코딩을 위임하고 인코더의 결과를 사용자에 저장하는지 확인합니다. */
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    @Test
    void savesNewUserWithEncodedPassword() {
        when(passwordEncoder.encode("test-password")).thenReturn("encoded-password");

        SiteUser user = userService.create("reader", "reader@example.com", "test-password");

        assertThat(user.getUsername()).isEqualTo("reader");
        assertThat(user.getEmail()).isEqualTo("reader@example.com");
        assertThat(user.getPassword()).isEqualTo("encoded-password");
        verify(userRepository).save(user);
    }

    @Test
    void returnsUserForRequestedUsername() {
        SiteUser user = new SiteUser();
        when(userRepository.findByusername("reader")).thenReturn(Optional.of(user));

        assertThat(userService.getUser("reader")).isSameAs(user);
    }

    @Test
    void reportsMissingUser() {
        when(userRepository.findByusername("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getUser("missing"))
                .isInstanceOf(DataNotFoundException.class)
                .hasMessage("siteuser not found");
    }
}
