package com.board.question;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.board.answer.Answer;

import jakarta.persistence.CascadeType; 
import jakarta.persistence.Column; 
import jakarta.persistence.Entity; 
import jakarta.persistence.GeneratedValue; 
import jakarta.persistence.GenerationType; 
import jakarta.persistence.Id;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToMany; 

import lombok.Getter; 
import lombok.Setter; 

import jakarta.persistence.ManyToOne;
import com.board.user.SiteUser;
import java.util.Set;


/**
 * 질문 원문과 작성 이력을 보관하는 게시판 엔티티입니다.
 * 답변과 첨부파일은 질문 생명주기에 맞춰 정리되며, 추천 사용자는 별도 관계로 연결됩니다.
 */
@Getter 
@Setter 
@Entity 
public class Question { 
    @Id 
    @GeneratedValue(strategy = GenerationType.IDENTITY) 
    private Integer id; 

    @Column(length = 200) 
    private String subject; 

    // 본문은 수정 화면에서 편집할 수 있도록 작성 당시의 Markdown 원문으로 보관합니다.
    @Column(columnDefinition = "TEXT") 
    private String content; 

    private LocalDateTime createDate; 

    // 답변의 외래 키는 Answer가 관리합니다. 질문을 삭제할 때 연결된 답변도 함께 삭제합니다.
    @OneToMany(mappedBy = "question", cascade = CascadeType.REMOVE) 
    private List<Answer> answerList; 

    @ManyToOne
    private SiteUser author;

    private LocalDateTime modifyDate;

    @ManyToMany
    Set<SiteUser> voter;

    // 새 첨부는 질문과 함께 저장됩니다. 목록에서 제외한 첨부는 질문을 유지한 상태에서도 삭제됩니다.
    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<QuestionAttachment> attachments = new ArrayList<>();

    // 수정 화면을 연 시점과 저장 시점의 버전을 비교해 오래된 편집의 덮어쓰기를 방지합니다.
    @Column(nullable = false, columnDefinition = "bigint default 0")
    private long version;

    // 목록에 담기는 첨부 엔티티에도 현재 질문을 지정해 양쪽 관계를 함께 설정합니다.
    void addAttachment(String filename, byte[] content) {
        this.attachments.add(new QuestionAttachment(this, filename, content));
    }

    void increaseVersion() {
        this.version++;
    }

}

