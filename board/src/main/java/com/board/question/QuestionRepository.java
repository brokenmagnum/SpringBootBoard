package com.board.question;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

/** 질문의 기본 저장·조회와 사용자 검색 조건을 적용한 페이지 조회를 제공합니다. */
public interface QuestionRepository extends JpaRepository<Question, Integer> {
    Question findBySubject(String subject);

    Question findBySubjectAndContent(String subject, String content);

    List<Question> findBySubjectLike(String subject);

    @EntityGraph(attributePaths = "author")
    Page<Question> findAll(Pageable pageable);

    @EntityGraph(attributePaths = "author")
    Page<Question> findAll(Specification<Question> spec, Pageable pageable);

    /**
     * 변경 트랜잭션에서 질문 행에 쓰기 잠금을 걸어 조회합니다.
     * 같은 질문에 대한 수정과 삭제가 서로의 첨부 목록 검증과 갱신 사이에 끼어드는 것을 방지합니다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from Question q where q.id = :id")
    Optional<Question> findForUpdate(@Param("id") Integer id);
}
