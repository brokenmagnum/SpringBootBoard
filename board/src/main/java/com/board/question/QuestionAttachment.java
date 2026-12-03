package com.board.question;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;

/**
 * 질문 한 건에 속한 첨부파일입니다.
 * 표시할 이름과 파일 데이터를 함께 저장해 다운로드 응답을 DB에서 구성할 수 있습니다.
 */
@Getter
@Entity
@Table(name = "question_attachment")
public class QuestionAttachment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    // 첨부파일만 조회할 때는 연결된 질문이 실제로 사용되는 시점까지 질문 조회를 미룹니다.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(nullable = false, length = 200)
    private String originalFilename;

    @Lob
    @Column(nullable = false)
    private byte[] content;

    // JPA가 조회 결과로 엔티티를 생성할 때 사용하는 기본 생성자입니다.
    protected QuestionAttachment() {
    }

    QuestionAttachment(Question question, String originalFilename, byte[] content) {
        this.question = question;
        this.originalFilename = originalFilename;
        this.content = content;
    }
}
