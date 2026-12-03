package com.board.question;

import java.util.ArrayList;
import java.util.List;

import org.springframework.web.multipart.MultipartFile;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 질문 등록과 수정 화면에서 공통으로 받는 입력입니다.
 * 제목과 본문의 기본 제약은 폼에서 검증하고, 현재 저장된 목록까지 필요한 첨부 규칙은 서비스에서 검증합니다.
 */
@Getter
@Setter
public class QuestionForm {
    @NotEmpty(message = "제목은 필수항목입니다.")
    @Size(max = 200)
    private String subject;

    @NotEmpty(message = "내용은 필수항목입니다.")
    private String content;

    // 이번 제출에서 추가할 파일과 기존 파일 중 삭제할 ID를 별도로 받습니다.
    // 선택 항목이 없는 요청도 같은 흐름으로 처리하도록 빈 목록을 기본값으로 둡니다.
    private List<MultipartFile> files = new ArrayList<>();
    private List<Integer> removeAttachmentIds = new ArrayList<>();

    // 수정 화면을 연 시점의 질문 버전을 함께 제출해 앞선 편집이 덮어쓰이지 않도록 확인합니다.
    private Long version;
}
