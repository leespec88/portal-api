package com.example.portal.global.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class GlobalExceptionHandlerLoggingTest {

    @Test
    void logsCauseTypesAndSqlStateWithoutMessages(CapturedOutput output) {
        SQLException cause = new SQLException("inner-detail", "23505");
        IllegalStateException failure = new IllegalStateException("outer-detail", cause);
        // 순환 cause chain에서도 로깅이 끝나야 한다.
        // MVC를 거치면 Spring의 handler 탐색이 먼저 순환에 빠지므로 직접 호출한다.
        cause.initCause(failure);

        new GlobalExceptionHandler().handleUnexpected(failure);

        assertThat(output)
                .contains(IllegalStateException.class.getName())
                .contains(SQLException.class.getName() + " [SQLState=23505]")
                .doesNotContain("outer-detail", "inner-detail");
    }
}
