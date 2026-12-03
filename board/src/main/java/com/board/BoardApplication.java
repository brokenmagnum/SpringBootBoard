package com.board;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 게시판 서버를 시작하는 진입점입니다.
 * 이 클래스가 속한 com.board 아래의 컨트롤러, 서비스, 저장소를 애플리케이션 구성에 포함합니다.
 */
@SpringBootApplication
public class BoardApplication {

	public static void main(String[] args) {
		SpringApplication.run(BoardApplication.class, args);
	}

}
