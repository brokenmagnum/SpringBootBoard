package com.board;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.board.answer.Answer;

/** 상세 화면에 전달되는 HTML 구조와 답변 ID별 렌더링 결과를 검증합니다. */
class CommonUtilTest {

    private final CommonUtil commonUtil = new CommonUtil();

    @Test
    void rendersMarkdownHeadingAndList() {
        String html = commonUtil.markdown("# 제목\n\n- **강조**\n- 일반 항목");

        assertThat(html).contains("<h1>제목</h1>", "<ul>", "<li><strong>강조</strong></li>",
                "<li>일반 항목</li>");
    }

    @Test
    void mapsRenderedAnswersToTheirIds() {
        // 연속되지 않은 ID를 사용해 화면에서 쓰는 키가 목록 위치 대신 DB의 답변 ID인지 확인합니다.
        Answer first = new Answer();
        first.setId(7);
        first.setContent("**첫 답변**");
        Answer second = new Answer();
        second.setId(9);
        second.setContent("`코드`");

        assertThat(commonUtil.renderAnswerHtmlById(List.of(first, second)))
                .hasSize(2)
                .containsEntry(7, "<p><strong>첫 답변</strong></p>\n")
                .containsEntry(9, "<p><code>코드</code></p>\n");
    }

    @Test
    void returnsEmptyMapWhenThereAreNoAnswers() {
        assertThat(commonUtil.renderAnswerHtmlById(List.of())).isEmpty();
    }
}
