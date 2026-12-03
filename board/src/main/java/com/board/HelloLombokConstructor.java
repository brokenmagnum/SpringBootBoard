package com.board;

import lombok.Getter; 
import lombok.RequiredArgsConstructor; 

/** Lombok이 final 필드를 받는 생성자를 만들고 getter로 값을 읽을 수 있게 하는 예제입니다. */
@RequiredArgsConstructor 
@Getter 
public class HelloLombokConstructor { 
    private final String hello; 
    private final int lombok; 

    public static void main(String[] args) { 
        HelloLombokConstructor helloLombokConstructor = new HelloLombokConstructor("헬로", 5); 
        System.out.println(helloLombokConstructor.getHello()); 
        System.out.println(helloLombokConstructor.getLombok()); 
    } 
}
