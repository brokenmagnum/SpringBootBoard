package com.board.answer;

import com.board.question.Question;
import com.board.user.SiteUser;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.Optional;
import com.board.DataNotFoundException;

import java.time.LocalDateTime;

/**
 * 답변의 저장과 조회를 담당합니다.
 * 수정과 삭제의 작성자 확인은 이 서비스를 호출하는 답변 컨트롤러에서 수행합니다.
 */
@RequiredArgsConstructor
@Service
public class AnswerService {

    private final AnswerRepository answerRepository;

    // 저장한 답변을 반환해 컨트롤러가 새로 부여된 ID로 상세 화면의 앵커를 만들 수 있게 합니다.
    public Answer create(Question question, String content, SiteUser author) {
        Answer answer = new Answer();
        answer.setContent(content);
        answer.setCreateDate(LocalDateTime.now());
        answer.setQuestion(question);
        answer.setAuthor(author);
        this.answerRepository.save(answer);
        return answer;
    }

    public Answer getAnswer(Integer id) {
        Optional<Answer> answer = this.answerRepository.findById(id);
        if (answer.isPresent()) {
            return answer.get();
        } else {
            throw new DataNotFoundException("answer not found");
        }
    }

    // 답변 수정
    public void modify(Answer answer, String content) {
        // 처음 작성한 시각은 보존하고, 수정 시각을 별도로 기록합니다.
        answer.setContent(content);
        answer.setModifyDate(LocalDateTime.now());
        this.answerRepository.save(answer);
    }

    // 삭제
    public void delete(Answer answer) {
        this.answerRepository.delete(answer);
    }

    // 추천
    public void vote(Answer answer, SiteUser siteUser) {
        // 추천 목록이 Set이므로 같은 사용자의 반복 요청을 한 건으로 유지합니다.
        answer.getVoter().add(siteUser);
        this.answerRepository.save(answer);
    }
}
