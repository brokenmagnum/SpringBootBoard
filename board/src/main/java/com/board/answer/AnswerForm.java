package com.board.answer;

import jakarta.validation.constraints.NotEmpty;

import lombok.Getter;
import lombok.Setter;

/** 답변 등록과 수정 화면에서 제출한 원문을 받아 검증 오류와 함께 화면에 돌려줄 수 있는 폼입니다. */
@Getter
@Setter
public class AnswerForm {
    @NotEmpty(message = "내용은 필수항목입니다.")
    private String content;
}
