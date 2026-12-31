package com.example.portal.global.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

public enum ErrorCode {

    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "요청이 올바르지 않습니다."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "인증이 필요합니다."),
    // from(401), from(403)은 먼저 선언된 UNAUTHORIZED, FORBIDDEN을 사용한다.
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다."),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "다시 로그인해 주세요."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "접근 권한이 없습니다."),
    SELF_ROLE_CHANGE(HttpStatus.FORBIDDEN, "본인의 권한은 변경할 수 없습니다."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "대상을 찾을 수 없습니다."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 HTTP 메서드입니다."),
    CONFLICT(HttpStatus.CONFLICT, "이미 존재하는 데이터입니다."),
    // from(409)는 먼저 선언된 CONFLICT를 사용한다.
    MEMBER_DEACTIVATED(HttpStatus.CONFLICT, "비활성화된 회원은 수정할 수 없습니다."),
    CONCURRENT_UPDATE(HttpStatus.CONFLICT, "다른 요청에서 먼저 변경되었습니다. 다시 시도해 주세요."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다.");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public static ErrorCode from(HttpStatusCode statusCode) {
        for (ErrorCode errorCode : values()) {
            if (errorCode.status.value() == statusCode.value()) {
                return errorCode;
            }
        }
        return statusCode.is4xxClientError() ? INVALID_REQUEST : INTERNAL_ERROR;
    }

    public HttpStatus status() {
        return status;
    }

    public String message() {
        return message;
    }
}
