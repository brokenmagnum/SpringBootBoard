package com.board.question;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.ui.ConcurrentModel;
import org.springframework.validation.BeanPropertyBindingResult;

import com.board.CommonUtil;
import com.board.question.QuestionService.AttachmentValidationException;
import com.board.question.QuestionService.QuestionConflictException;
import com.board.user.SiteUser;
import com.board.user.UserService;

/**
 * 서비스 결과에 따라 질문 컨트롤러가 폼 오류와 다운로드 응답을 어떻게 구성하는지 확인합니다.
 * 컨트롤러를 직접 호출하므로 폼 검증 결과는 테스트에서 준비합니다.
 */
@ExtendWith(MockitoExtension.class)
class QuestionControllerTest {

    @Mock
    private QuestionService questionService;

    @Mock
    private UserService userService;

    @Test
    void returnsQuestionFormWhenFieldsAreInvalid() {
        QuestionController controller = new QuestionController(questionService, userService, new CommonUtil());
        QuestionForm form = new QuestionForm();
        BeanPropertyBindingResult errors = new BeanPropertyBindingResult(form, "questionForm");
        errors.rejectValue("subject", "NotEmpty");

        String view = controller.questionCreate(form, errors, () -> "author");

        assertThat(view).isEqualTo("question_form");
        verifyNoInteractions(questionService, userService);
    }

    @Test
    void showsAttachmentValidationErrorOnQuestionForm() {
        QuestionController controller = new QuestionController(questionService, userService, new CommonUtil());
        QuestionForm form = new QuestionForm();
        form.setSubject("질문 제목");
        form.setContent("질문 내용");
        BeanPropertyBindingResult errors = new BeanPropertyBindingResult(form, "questionForm");
        SiteUser author = new SiteUser();
        when(userService.getUser("author")).thenReturn(author);
        doThrow(new AttachmentValidationException("첨부파일을 확인해 주세요."))
                .when(questionService).create(form.getSubject(), form.getContent(), author, form.getFiles());

        String view = controller.questionCreate(form, errors, () -> "author");

        assertThat(view).isEqualTo("question_form");
        assertThat(errors.getGlobalError()).isNotNull();
        assertThat(errors.getGlobalError().getCode()).isEqualTo("attachment.invalid");
        assertThat(errors.getGlobalError().getDefaultMessage()).isEqualTo("첨부파일을 확인해 주세요.");
    }

    @Test
    void returnsDownloadWithOriginalFilenameAndContent() {
        QuestionController controller = new QuestionController(questionService, userService, new CommonUtil());
        // 한글과 공백이 모두 있는 이름을 사용해 응답 헤더를 파싱했을 때 표시 이름이 유지되는지 확인합니다.
        QuestionAttachment attachment = new QuestionAttachment(new Question(), "안내 자료.pdf", new byte[] {1, 2});
        when(questionService.getAttachment(1, 11)).thenReturn(attachment);

        ResponseEntity<byte[]> response = controller.downloadAttachment(1, 11);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        HttpHeaders headers = response.getHeaders();
        assertThat(headers.getContentType()).isEqualTo(MediaType.APPLICATION_OCTET_STREAM);
        assertThat(headers.getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
        ContentDisposition disposition = headers.getContentDisposition();
        assertThat(disposition.getType()).isEqualTo("attachment");
        assertThat(disposition.getFilename()).isEqualTo("안내 자료.pdf");
        assertThat(response.getBody()).containsExactly(1, 2);
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "abc", "?page=1", ""})
    void fallsBackToFirstPageWhenPageParameterIsInvalid(String rawPage) {
        QuestionController controller = new QuestionController(questionService, userService, new CommonUtil());
        ConcurrentModel model = new ConcurrentModel();
        Page<Question> emptyPage = Page.empty();
        when(questionService.getList(0, "스프링")).thenReturn(emptyPage);
        when(questionService.getAnswerCounts(List.of())).thenReturn(Map.of());

        String view = controller.list(model, rawPage, "스프링");

        assertThat(view).isEqualTo("question_list");
        assertThat(model.getAttribute("paging")).isSameAs(emptyPage);
        assertThat(model.getAttribute("answerCountByQuestionId")).isEqualTo(Map.of());
        assertThat(model.getAttribute("kw")).isEqualTo("스프링");
        verify(questionService).getList(0, "스프링");
    }

    @Test
    void populatesVersionWhenOpeningModifyForm() {
        QuestionController controller = new QuestionController(questionService, userService, new CommonUtil());
        ConcurrentModel model = new ConcurrentModel();
        QuestionForm form = new QuestionForm();
        Question question = new Question();
        question.setSubject("기존 제목");
        question.setContent("기존 내용");
        question.setVersion(3L);
        when(questionService.getEditableQuestion(5, "author")).thenReturn(question);
        when(questionService.getAttachments(5)).thenReturn(List.of());

        String view = controller.questionModify(model, form, 5, () -> "author");

        assertThat(view).isEqualTo("question_form");
        assertThat(form.getSubject()).isEqualTo("기존 제목");
        assertThat(form.getContent()).isEqualTo("기존 내용");
        assertThat(form.getVersion()).isEqualTo(3L);
        assertThat(model.getAttribute("questionId")).isEqualTo(5);
    }

    @Test
    void returnsConflictStatusAndErrorMessageWhenQuestionWasModifiedElsewhere() {
        QuestionController controller = new QuestionController(questionService, userService, new CommonUtil());
        ConcurrentModel model = new ConcurrentModel();
        QuestionForm form = new QuestionForm();
        form.setSubject("내 수정");
        form.setContent("내 내용");
        form.setVersion(0L);
        BeanPropertyBindingResult errors = new BeanPropertyBindingResult(form, "questionForm");
        MockHttpServletResponse response = new MockHttpServletResponse();
        doThrow(new QuestionConflictException("다른 화면에서 질문이 먼저 수정됐습니다."))
                .when(questionService).modify(5, form, "author");
        when(questionService.getAttachments(5)).thenReturn(List.of());

        String view = controller.questionModify(model, form, errors, () -> "author", 5, response);

        assertThat(view).isEqualTo("question_form");
        assertThat(response.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(model.getAttribute("questionConflict")).isEqualTo(true);
        assertThat(errors.getGlobalError()).isNotNull();
        assertThat(errors.getGlobalError().getCode()).isEqualTo("question.conflict");
    }
}
