package com.board.answer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.board.DataNotFoundException;
import com.board.question.Question;
import com.board.user.SiteUser;

/** 답변 서비스가 연결 관계와 작성 이력을 설정한 뒤 저장소를 어떻게 호출하는지 검증합니다. */
@ExtendWith(MockitoExtension.class)
class AnswerServiceTest {

    @Mock
    private AnswerRepository answerRepository;

    @InjectMocks
    private AnswerService answerService;

    @Test
    void createsAnswerLinkedToQuestionAndAuthor() {
        Question question = new Question();
        SiteUser author = new SiteUser();

        Answer answer = answerService.create(question, "답변 내용", author);

        assertThat(answer.getContent()).isEqualTo("답변 내용");
        assertThat(answer.getQuestion()).isSameAs(question);
        assertThat(answer.getAuthor()).isSameAs(author);
        assertThat(answer.getCreateDate()).isNotNull();
        verify(answerRepository).save(answer);
    }

    @Test
    void returnsRequestedAnswer() {
        Answer answer = new Answer();
        when(answerRepository.findById(1)).thenReturn(Optional.of(answer));

        assertThat(answerService.getAnswer(1)).isSameAs(answer);
    }

    @Test
    void reportsMissingAnswer() {
        when(answerRepository.findById(1)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> answerService.getAnswer(1))
                .isInstanceOf(DataNotFoundException.class)
                .hasMessage("answer not found");
    }

    @Test
    void updatesAnswerContentAndModificationDate() {
        Answer answer = new Answer();
        answer.setContent("기존 답변");
        LocalDateTime created = LocalDateTime.of(2024, 1, 1, 0, 0);
        answer.setCreateDate(created);

        answerService.modify(answer, "새 답변");

        assertThat(answer.getContent()).isEqualTo("새 답변");
        assertThat(answer.getModifyDate()).isNotNull();
        assertThat(answer.getCreateDate()).isEqualTo(created);
        verify(answerRepository).save(answer);
    }

    @Test
    void deletesRequestedAnswer() {
        Answer answer = new Answer();

        answerService.delete(answer);

        verify(answerRepository).delete(answer);
    }

    @Test
    void savesAnswerWithNewVoter() {
        Answer answer = new Answer();
        SiteUser existingVoter = new SiteUser();
        SiteUser voter = new SiteUser();
        // 기존 추천자를 둬 새 사용자의 추천이 전체 목록을 덮어쓰는 경우도 검출합니다.
        answer.setVoter(new HashSet<>());
        answer.getVoter().add(existingVoter);

        answerService.vote(answer, voter);

        assertThat(answer.getVoter()).containsExactlyInAnyOrder(existingVoter, voter);
        verify(answerRepository).save(answer);
    }
}
