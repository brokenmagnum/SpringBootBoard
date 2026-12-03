package com.board.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.validation.BeanPropertyBindingResult;

/** 비밀번호 확인 결과에 따라 가입을 요청하거나 해당 입력 칸에 오류를 등록하는지 검증합니다. */
@ExtendWith(MockitoExtension.class)
class UserControllerTest {

    @Mock
    private UserService userService;

    @InjectMocks
    private UserController userController;

    @Test
    void registersUserAndRedirectsWhenPasswordsMatch() {
        UserCreateForm form = createSignupForm();
        BeanPropertyBindingResult errors = new BeanPropertyBindingResult(form, "userCreateForm");

        String view = userController.signup(form, errors);

        assertThat(view).isEqualTo("redirect:/");
        assertThat(errors.hasErrors()).isFalse();
        verify(userService).create("reader", "reader@example.com", "test-password");
    }

    @Test
    void showsFieldErrorWhenPasswordConfirmationDoesNotMatch() {
        UserCreateForm form = createSignupForm();
        form.setPassword2("different-password");
        BeanPropertyBindingResult errors = new BeanPropertyBindingResult(form, "userCreateForm");

        String view = userController.signup(form, errors);

        assertThat(view).isEqualTo("signup_form");
        assertThat(errors.getFieldError("password2")).isNotNull();
        assertThat(errors.getFieldError("password2").getCode()).isEqualTo("passwordInCorrect");
        verifyNoInteractions(userService);
    }

    private UserCreateForm createSignupForm() {
        UserCreateForm form = new UserCreateForm();
        form.setUsername("reader");
        form.setEmail("reader@example.com");
        form.setPassword1("test-password");
        form.setPassword2("test-password");
        return form;
    }
}
