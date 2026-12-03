package com.board;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.commonmark.node.Node;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.springframework.stereotype.Component;

import com.board.answer.Answer;

/**
 * 저장된 Markdown 원문을 상세 화면에 표시할 HTML로 변환합니다.
 * 질문 상세 조회와 답변 등록 실패 시 같은 변환 로직을 사용해 동일한 형식으로 화면을 구성합니다.
 */
@Component
public class CommonUtil {
    public String markdown(String markdown) {
        Parser parser = Parser.builder().build();
        Node document = parser.parse(markdown);
        HtmlRenderer renderer = HtmlRenderer.builder().build();
        return renderer.render(document);
    }

    /**
     * 화면이 각 답변의 ID로 렌더링 결과를 찾을 수 있도록 HTML을 맵에 담습니다.
     * 답변의 표시 순서는 화면이 순회하는 원본 답변 목록이 결정합니다.
     */
    public Map<Integer, String> renderAnswerHtmlById(List<Answer> answers) {
    Map<Integer, String> answerHtmlById = new HashMap<>();
    for (Answer answer : answers) {
        answerHtmlById.put(answer.getId(), markdown(answer.getContent()));
    }
    return answerHtmlById;
}
}

