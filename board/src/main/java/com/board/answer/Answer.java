package com.board.answer;

import java.time.LocalDateTime;

import com.board.question.Question;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import lombok.Getter;
import lombok.Setter;
import com.board.user.SiteUser;
import java.util.Set;

/** 질문에 연결된 답변의 원문, 작성자, 작성·수정 시각을 보관합니다. */
@Getter
@Setter
@Entity
public class Answer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(columnDefinition = "TEXT")
    private String content;

    private LocalDateTime createDate; 

    // 질문을 참조하는 외래 키는 답변 쪽에서 관리합니다.
    @ManyToOne 
    private Question question;  

    @ManyToOne
    private SiteUser author;

    private LocalDateTime modifyDate;

    // 한 답변에 여러 사용자가 추천할 수 있고 각 사용자도 여러 답변을 추천할 수 있습니다.
    @ManyToMany
    Set<SiteUser> voter;
}
