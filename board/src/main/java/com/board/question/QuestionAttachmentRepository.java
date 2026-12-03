package com.board.question;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/** 화면에 표시할 첨부 요약과 다운로드할 파일 데이터를 조회합니다. */
public interface QuestionAttachmentRepository extends JpaRepository<QuestionAttachment, Integer> {
    // 상세 화면과 수정 화면에는 체크박스와 링크에 필요한 ID, 파일명만 조회합니다.
    List<Summary> findByQuestion_IdOrderByIdAsc(Integer questionId);

    // 다운로드 링크의 질문 ID와 첨부 ID가 동일한 관계를 가리킬 때만 파일을 반환합니다.
    Optional<QuestionAttachment> findByQuestion_IdAndId(Integer questionId, Integer attachmentId);

    /** 파일 본문을 제외하고 화면에 사용할 값만 노출하는 Spring Data 프로젝션입니다. */
    interface Summary {
        Integer getId();

        String getOriginalFilename();
    }
}
