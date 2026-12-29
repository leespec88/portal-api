package com.example.portal.global.health;

import com.example.portal.global.response.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

    // 프로세스 응답 확인용이며 DB 등 의존 시스템 상태는 검사하지 않는다.
    @GetMapping
    public ApiResponse<HealthResponse> health() {
        return ApiResponse.of(new HealthResponse("UP"));
    }
}
