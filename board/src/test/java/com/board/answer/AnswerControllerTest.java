package com.board.answer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.web.server.ResponseStatusException;

import com.board.CommonUtil;
import com.board.question.Question;
import com.board.question.QuestionService;
import com.board.user.SiteUser;
import com.board.user.UserService;

/**
 * 답변 컨트롤러가 등록한 답변 위치로 이동시키고 작성자가 아닌 사용자의 수정을 거절하는지 확인합니다.
 * 로그인한 사용자 이름은 Principal 인수로 전달해 컨트롤러 내부 분기를 직접 실행합니다.
 */
@ExtendWith(MockitoExtension.class)
class AnswerControllerTest {

    @Mock
    private QuestionService questionService;

    @Mock
    private AnswerService answerService;

    @Mock
    private UserService userService;

    private AnswerController controller;

    @BeforeEach
    void setUp() {
        controller = new AnswerController(questionService, answerService, userService, new CommonUtil());
    }

    @Test
    void redirectsToCreatedAnswer() {
        Question question = new Question();
        question.setId(1);
        SiteUser author = new SiteUser();
        Answer answer = new Answer();
        answer.setId(7);
        answer.setQuestion(question);
        AnswerForm form = new AnswerForm();
        form.setContent("답변 내용");
        BeanPropertyBindingResult errors = new BeanPropertyBindingResult(form, "answerForm");
        when(questionService.getQuestion(1)).thenReturn(question);
        when(userService.getUser("author")).thenReturn(author);
        when(answerService.create(question, "답변 내용", author)).thenReturn(answer);

        String view = controller.createAnswer(new ExtendedModelMap(), 1, form, errors, () -> "author");

        assertThat(view).isEqualTo("redirect:/question/detail/1#answer_7");
    }

    @Test
    void rejectsAnswerModificationByAnotherUser() {
        SiteUser author = new SiteUser();
        author.setUsername("author");
        Answer answer = new Answer();
        answer.setAuthor(author);
        AnswerForm form = new AnswerForm();
        form.setContent("수정 내용");
        BeanPropertyBindingResult errors = new BeanPropertyBindingResult(form, "answerForm");
        when(answerService.getAnswer(7)).thenReturn(answer);

        assertThatThrownBy(() -> controller.answerModify(form, errors, 7, () -> "reader"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(answerService, never()).modify(answer, "수정 내용");
    }
}
