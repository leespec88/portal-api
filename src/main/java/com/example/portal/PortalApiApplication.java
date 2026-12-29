package com.example.portal;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

// 기본 사용자 자동 생성을 끈다. 켜두면 임시 비밀번호가 로그에 출력된다.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class PortalApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(PortalApiApplication.class, args);
    }
}
