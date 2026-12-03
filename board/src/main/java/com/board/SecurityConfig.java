package com.board;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.frameoptions.XFrameOptionsHeaderWriter;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

/**
 * 로그인·로그아웃, CSRF 보호, 컨트롤러 메서드의 인증 검사를 구성합니다.
 * URL 규칙은 접근을 허용하며 작성이나 추천처럼 로그인이 필요한 기능은 각 메서드의 PreAuthorize가 보호합니다.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
public class SecurityConfig {
    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests((authorizeHttpRequests) -> authorizeHttpRequests
                .requestMatchers("/**").permitAll()) // 또는 .anyRequest().permitAll()
            // H2 콘솔이 자체 폼을 사용할 수 있도록 애플리케이션의 CSRF 검사에서 콘솔 경로를 제외합니다.
            .csrf((csrf) -> csrf
                .ignoringRequestMatchers("/h2-console/**"))
            // H2 콘솔의 프레임 사용을 고려해 동일 출처용 헤더 작성기를 추가합니다.
            .headers((headers) -> headers
                .addHeaderWriter(new XFrameOptionsHeaderWriter(
                        XFrameOptionsHeaderWriter.XFrameOptionsMode.SAMEORIGIN)))
            .formLogin((formLogin) -> formLogin
                .loginPage("/user/login")
                .defaultSuccessUrl("/"))
            .logout((logout) -> logout
                .logoutRequestMatcher(PathPatternRequestMatcher.withDefaults().matcher("/user/logout"))
                .logoutSuccessUrl("/")
                .invalidateHttpSession(true))
        ;
        return http.build();
    }

    /** 회원가입과 로그인에서 공통으로 사용할 BCrypt 비밀번호 인코더를 제공합니다. */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** 보안 설정에서 조립한 인증 관리자를 애플리케이션 빈으로 제공하는 진입점입니다. */
    @Bean
    AuthenticationManager authenticationManager(AuthenticationConfiguration authenticationConfiguration) throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }
}
