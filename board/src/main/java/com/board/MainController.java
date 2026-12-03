package com.board;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

/** 게시판의 기본 진입 경로와 간단한 환영 응답을 제공합니다. */
@Controller
public class MainController {

    @GetMapping("/sbb")
    @ResponseBody
    public String index() {
        return "안녕하세요 sbb에 오신것을 환영합니다.";
    }

    // 주소창에 루트 경로를 입력한 사용자가 질문 목록 주소로 이동하도록 리다이렉트합니다.
    @GetMapping("/")
    public String root() {
        return "redirect:/question/list";
    }
}

