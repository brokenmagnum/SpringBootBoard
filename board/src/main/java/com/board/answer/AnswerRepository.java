package com.board.answer;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** 답변 ID를 기준으로 기본 저장, 조회, 삭제와 질문별 답변 수 집계를 제공하는 JPA 저장소입니다. */
public interface AnswerRepository extends JpaRepository<Answer, Integer> {

    /** 목록 화면에서 현재 페이지 질문들의 답변 개수를 질문마다 따로 조회하지 않도록 한 번에 집계합니다. */
    @Query("select a.question.id as questionId, count(a.id) as answerCount from Answer a where a.question.id in :questionIds group by a.question.id")
    List<QuestionAnswerCount> countByQuestionIds(@Param("questionIds") List<Integer> questionIds);

    interface QuestionAnswerCount {
        Integer getQuestionId();

        long getAnswerCount();
    }
}
