package com.board;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.board.question.QuestionService;

/**
 * 실제 Spring 컨텍스트에서 질문 서비스와 JPA 저장소를 함께 실행하는 통합 테스트입니다.
 * 반복 등록으로 생성되는 데이터는 이 테스트의 메모리 DB에 저장합니다.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:board-test")
class BoardApplicationTests {

    @Autowired
    private QuestionService questionService;

    @Test
    void testJpa() {
        for (int i = 1; i <= 300; i++) {
            String subject = String.format("테스트 데이터입니다:[%03d]", i);
            String content = "내용무";
            this.questionService.create(subject, content, null);
        }
    }
}
