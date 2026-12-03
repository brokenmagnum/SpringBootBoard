package com.board;

import lombok.Getter;
import lombok.Setter;

/** Lombok이 생성한 setter로 필드를 변경하고 getter로 읽는 예제입니다. */
@Getter
@Setter
public class HelloLombok {
    private String hello;
    private int lombok;

    public static void main(String[] args) {
        HelloLombok helloLombok = new HelloLombok();
        helloLombok.setHello("헬로");
        helloLombok.setLombok(5);

        System.out.println(helloLombok.getHello());
        System.out.println(helloLombok.getLombok());
    }
}

