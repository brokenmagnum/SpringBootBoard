package com.board.question;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.board.DataNotFoundException;
import com.board.answer.AnswerRepository;
import com.board.question.QuestionService.AttachmentValidationException;
import com.board.question.QuestionService.QuestionConflictException;
import com.board.user.SiteUser;

/**
 * 저장소를 모의 객체로 대체해 질문과 첨부파일의 검증 규칙, 권한 오류, 저장소에 전달하는 값을 확인합니다.
 * 첨부 교체 테스트는 저장소가 돌려준 질문의 제목, 본문, 첨부 컬렉션 상태로 결과를 검사합니다.
 */
@ExtendWith(MockitoExtension.class)
class QuestionServiceTest {

    @Mock
    private QuestionRepository questionRepository;

    @Mock
    private QuestionAttachmentRepository attachmentRepository;

    @Mock
    private AnswerRepository answerRepository;

    @InjectMocks
    private QuestionService questionService;

    @Test
    void createsQuestionWithoutAttachments() {
        SiteUser author = new SiteUser();

        questionService.create("질문 제목", "질문 내용", author);

        ArgumentCaptor<Question> saved = ArgumentCaptor.forClass(Question.class);
        verify(questionRepository).save(saved.capture());
        Question question = saved.getValue();
        assertThat(question.getSubject()).isEqualTo("질문 제목");
        assertThat(question.getContent()).isEqualTo("질문 내용");
        assertThat(question.getAuthor()).isSameAs(author);
        assertThat(question.getCreateDate()).isNotNull();
        assertThat(question.getAttachments()).isEmpty();
    }

    @Test
    void savesThreeSelectedAttachmentsAndIgnoresUnselectedInput() {
        // 비어 있는 폼 입력 칸이 파일 제한에 포함되지 않고, 경로를 포함한 대문자 확장자 파일도 받아들이는지 확인합니다.
        MockMultipartFile unselected = new MockMultipartFile("files", "", null, new byte[0]);
        MockMultipartFile first = upload("C:\\temp\\guide.PDF");

        questionService.create("질문", "내용", new SiteUser(),
                List.of(unselected, first, upload("image.png"), upload("notes.txt")));

        ArgumentCaptor<Question> saved = ArgumentCaptor.forClass(Question.class);
        verify(questionRepository).save(saved.capture());
        Question question = saved.getValue();
        assertThat(question.getAttachments()).extracting(QuestionAttachment::getOriginalFilename)
                .containsExactly("guide.PDF", "image.png", "notes.txt");
        QuestionAttachment attachment = question.getAttachments().getFirst();
        assertThat(attachment.getQuestion()).isSameAs(question);
        assertThat(attachment.getContent()).containsExactly(1, 2);
    }

    @Test
    void rejectsMoreThanThreeAttachmentsBeforeSaving() {
        List<MultipartFile> files = List.of(upload("one.txt"), upload("two.txt"),
                upload("three.txt"), upload("four.txt"));

        assertThatThrownBy(() -> questionService.create("질문", "내용", null, files))
                .isInstanceOf(AttachmentValidationException.class)
                .hasMessageContaining("최대 3개");
        verifyNoInteractions(questionRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"report.zip", "report", ".pdf"})
    void rejectsUnsupportedExtensionsBeforeSaving(String filename) {
        assertThatThrownBy(() -> questionService.create("질문", "내용", null, List.of(upload(filename))))
                .isInstanceOf(AttachmentValidationException.class)
                .hasMessageContaining("PDF, PNG, JPG, JPEG, TXT");
        verifyNoInteractions(questionRepository);
    }

    @Test
    void rejectsFileWithNameButNoContent() {
        MockMultipartFile empty = new MockMultipartFile("files", "empty.txt", null, new byte[0]);

        assertThatThrownBy(() -> questionService.create("질문", "내용", null, List.of(empty)))
                .isInstanceOf(AttachmentValidationException.class)
                .hasMessageContaining("내용이 비어 있는 파일");
        verifyNoInteractions(questionRepository);
    }

    @Test
    void rejectsAttachmentNameLongerThanTwoHundredCharacters() {
        MockMultipartFile file = upload("a".repeat(197) + ".txt");

        assertThatThrownBy(() -> questionService.create("질문", "내용", null, List.of(file)))
                .isInstanceOf(AttachmentValidationException.class)
                .hasMessageContaining("최대 200자");
        verifyNoInteractions(questionRepository);
    }

    @Test
    void replacesAttachmentAtLimitAndUpdatesQuestion() {
        // 이미 슬롯이 모두 찬 질문에서 파일 하나를 삭제하고 하나를 추가하면 허용 개수를 그대로 유지합니다.
        Question question = createQuestionByAuthor();
        addExistingAttachment(question, 11, "old.txt");
        addExistingAttachment(question, 12, "keep.pdf");
        addExistingAttachment(question, 13, "keep.png");
        when(questionRepository.findForUpdate(1)).thenReturn(Optional.of(question));
        QuestionForm form = new QuestionForm();
        form.setSubject("수정 제목");
        form.setContent("수정 내용");
        form.setVersion(question.getVersion());
        form.setRemoveAttachmentIds(List.of(11));
        form.setFiles(List.of(upload("new.txt")));

        questionService.modify(1, form, "author");

        assertThat(question.getSubject()).isEqualTo("수정 제목");
        assertThat(question.getContent()).isEqualTo("수정 내용");
        assertThat(question.getModifyDate()).isNotNull();
        assertThat(question.getVersion()).isEqualTo(1L);
        assertThat(question.getAttachments()).extracting(QuestionAttachment::getOriginalFilename)
                .containsExactly("keep.pdf", "keep.png", "new.txt");
    }

    @Test
    void rejectsModificationWhenVersionIsStale() {
        Question question = createQuestionByAuthor();
        question.setSubject("앞선 수정 제목");
        question.setContent("앞선 수정 내용");
        question.setVersion(2L);
        when(questionRepository.findForUpdate(1)).thenReturn(Optional.of(question));
        QuestionForm form = new QuestionForm();
        form.setSubject("오래된 탭 제목");
        form.setContent("오래된 탭 내용");
        form.setVersion(1L);

        assertThatThrownBy(() -> questionService.modify(1, form, "author"))
                .isInstanceOf(QuestionConflictException.class)
                .hasMessageContaining("먼저 수정");
        assertThat(question.getSubject()).isEqualTo("앞선 수정 제목");
        assertThat(question.getContent()).isEqualTo("앞선 수정 내용");
        assertThat(question.getVersion()).isEqualTo(2L);
        assertThat(question.getModifyDate()).isNull();
    }

    @Test
    void rejectsModificationWhenVersionIsMissing() {
        Question question = createQuestionByAuthor();
        question.setSubject("기존 제목");
        when(questionRepository.findForUpdate(1)).thenReturn(Optional.of(question));
        QuestionForm form = new QuestionForm();
        form.setSubject("수정 제목");
        form.setContent("수정 내용");

        assertThatThrownBy(() -> questionService.modify(1, form, "author"))
                .isInstanceOf(QuestionConflictException.class);
        assertThat(question.getSubject()).isEqualTo("기존 제목");
        assertThat(question.getVersion()).isZero();
    }

    @Test
    void rejectsRemovalOfUnknownAttachmentBeforeChangingQuestion() {
        Question question = createQuestionByAuthor();
        question.setSubject("기존 제목");
        addExistingAttachment(question, 11, "keep.txt");
        when(questionRepository.findForUpdate(1)).thenReturn(Optional.of(question));
        QuestionForm form = new QuestionForm();
        form.setSubject("수정 제목");
        form.setVersion(question.getVersion());
        // 존재하는 ID와 없는 ID를 섞어 제출했을 때 유효한 삭제 요청도 부분 적용되지 않는지 확인합니다.
        form.setRemoveAttachmentIds(List.of(11, 99));

        assertThatThrownBy(() -> questionService.modify(1, form, "author"))
                .isInstanceOf(AttachmentValidationException.class)
                .hasMessageContaining("첨부 목록이 변경");
        assertThat(question.getSubject()).isEqualTo("기존 제목");
        assertThat(question.getAttachments()).extracting(QuestionAttachment::getId).containsExactly(11);
    }

    @Test
    void rejectsModificationByAnotherUser() {
        Question question = createQuestionByAuthor();
        question.setSubject("기존 제목");
        when(questionRepository.findForUpdate(1)).thenReturn(Optional.of(question));
        QuestionForm form = new QuestionForm();
        form.setSubject("수정 제목");

        assertThatThrownBy(() -> questionService.modify(1, form, "reader"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
        assertThat(question.getSubject()).isEqualTo("기존 제목");
        assertThat(question.getModifyDate()).isNull();
    }

    @Test
    void deletesQuestionWhenRequestedByAuthor() {
        Question question = createQuestionByAuthor();
        when(questionRepository.findForUpdate(1)).thenReturn(Optional.of(question));

        questionService.delete(1, "author");

        verify(questionRepository).delete(question);
    }

    @Test
    void rejectsDeletionOfQuestionWithoutAuthor() {
        Question question = new Question();
        when(questionRepository.findForUpdate(1)).thenReturn(Optional.of(question));

        assertThatThrownBy(() -> questionService.delete(1, "reader"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
        verify(questionRepository, never()).delete(question);
    }

    @Test
    void reportsMissingQuestion() {
        when(questionRepository.findById(1)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> questionService.getQuestion(1))
                .isInstanceOf(DataNotFoundException.class)
                .hasMessage("question not found");
    }

    @Test
    void requestsTenQuestionsPerPageWithNewestFirst() {
        PageRequest pageable = PageRequest.of(2, 10, Sort.by(Sort.Direction.DESC, "createDate"));
        Page<Question> page = Page.empty(pageable);
        when(questionRepository.findAll(ArgumentMatchers.<Specification<Question>>any(), eq(pageable)))
                .thenReturn(page);

        assertThat(questionService.getList(2, "검색어")).isSameAs(page);
    }

    @Test
    void loadsDefaultListWithoutSearchSpecificationAndClampsNegativePage() {
        PageRequest pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createDate"));
        Page<Question> page = Page.empty(pageable);
        when(questionRepository.findAll(pageable)).thenReturn(page);

        assertThat(questionService.getList(-3, "   ")).isSameAs(page);
        verify(questionRepository).findAll(pageable);
        verify(questionRepository, never()).findAll(ArgumentMatchers.<Specification<Question>>any(), eq(pageable));
    }

    @Test
    void countsAnswersInBatchAndSkipsQueryForEmptyPage() {
        assertThat(questionService.getAnswerCounts(List.of())).isEmpty();
        verifyNoInteractions(answerRepository);

        Question first = new Question();
        first.setId(1);
        Question second = new Question();
        second.setId(2);
        AnswerRepository.QuestionAnswerCount row = new AnswerRepository.QuestionAnswerCount() {
            @Override
            public Integer getQuestionId() {
                return 1;
            }

            @Override
            public long getAnswerCount() {
                return 3L;
            }
        };
        when(answerRepository.countByQuestionIds(List.of(1, 2))).thenReturn(List.of(row));

        Map<Integer, Long> counts = questionService.getAnswerCounts(List.of(first, second));

        assertThat(counts).containsExactlyInAnyOrderEntriesOf(Map.of(1, 3L));
    }

    @Test
    void reportsMissingAttachmentForRequestedQuestion() {
        when(attachmentRepository.findByQuestion_IdAndId(1, 11)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> questionService.getAttachment(1, 11))
                .isInstanceOf(DataNotFoundException.class)
                .hasMessage("attachment not found");
    }

    @Test
    void countsRepeatedVoteFromSameUserOnce() {
        Question question = new Question();
        question.setVoter(new HashSet<>());
        SiteUser voter = new SiteUser();

        questionService.vote(question, voter);
        questionService.vote(question, voter);

        assertThat(question.getVoter()).containsExactly(voter);
        verify(questionRepository, atLeastOnce()).save(question);
    }

    private MockMultipartFile upload(String filename) {
        return new MockMultipartFile("files", filename, "application/octet-stream", new byte[] {1, 2});
    }

    private Question createQuestionByAuthor() {
        SiteUser author = new SiteUser();
        author.setUsername("author");
        Question question = new Question();
        question.setAuthor(author);
        return question;
    }

    private void addExistingAttachment(Question question, int id, String filename) {
        question.addAttachment(filename, new byte[] {1});
        // 이 테스트에서는 DB가 ID를 생성하지 않으므로 이미 저장된 첨부를 흉내 내기 위해 ID를 직접 넣습니다.
        ReflectionTestUtils.setField(question.getAttachments().getLast(), "id", id);
    }
}
