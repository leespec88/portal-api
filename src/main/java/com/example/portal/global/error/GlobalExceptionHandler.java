package com.example.portal.global.error;

import java.sql.SQLException;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.Errors;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    // @Valid @RequestBody 검증 실패
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        ErrorResponse body = ErrorResponse.of(
                ErrorCode.INVALID_REQUEST, toFieldErrors(exception.getBindingResult()).toList());
        return super.handleExceptionInternal(exception, body, headers, status, request);
    }

    // @RequestParam, @PathVariable 등 메서드 파라미터 제약 검증 실패
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException exception,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        // 반환값 검증 실패는 서버 오류이므로 상세 내용을 노출하지 않는다.
        if (exception.isForReturnValue()) {
            return handleExceptionInternal(exception, null, headers, status, request);
        }
        List<ErrorResponse.FieldError> errors = exception.getParameterValidationResults().stream()
                .flatMap(this::toFieldErrors)
                .toList();
        ErrorResponse body = ErrorResponse.of(ErrorCode.INVALID_REQUEST, errors);
        return super.handleExceptionInternal(exception, body, headers, status, request);
    }

    // Spring MVC 표준 예외의 기본 본문(ProblemDetail)을 ErrorResponse로 바꾼다.
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception exception,
            Object body,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        Object errorBody = body instanceof ErrorResponse ? body : ErrorResponse.of(ErrorCode.from(status));
        return super.handleExceptionInternal(exception, errorBody, headers, status, request);
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusiness(BusinessException exception) {
        ErrorCode errorCode = exception.errorCode();
        return ResponseEntity.status(errorCode.status()).body(ErrorResponse.of(errorCode));
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponse> handleOptimisticLock(OptimisticLockingFailureException exception) {
        ErrorCode errorCode = ErrorCode.CONCURRENT_UPDATE;
        return ResponseEntity.status(errorCode.status()).body(ErrorResponse.of(errorCode));
    }

    // 인증·인가 예외는 Spring Security 필터가 401/403으로 처리하도록 다시 던진다.
    @ExceptionHandler({AccessDeniedException.class, AuthenticationException.class})
    public void rethrowSecurityException(RuntimeException exception) {
        throw exception;
    }

    // 예외 메시지에는 개인정보가 섞일 수 있어 타입과 스택만 남긴다.
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception exception) {
        log.error("Unhandled exception", sanitize(exception, Collections.newSetFromMap(new IdentityHashMap<>())));
        return ResponseEntity.status(ErrorCode.INTERNAL_ERROR.status())
                .body(ErrorResponse.of(ErrorCode.INTERNAL_ERROR));
    }

    // cause chain을 따라가며 message를 제거한다. seen은 순환 참조를 끊는다.
    private Throwable sanitize(Throwable source, Set<Throwable> seen) {
        if (source == null || !seen.add(source)) {
            return null;
        }
        String description = source.getClass().getName();
        if (source instanceof SQLException sqlException) {
            description += " [SQLState=" + sqlException.getSQLState() + "]";
        }
        RuntimeException sanitized = new RuntimeException(description, sanitize(source.getCause(), seen));
        sanitized.setStackTrace(source.getStackTrace());
        return sanitized;
    }

    // 입력값(rejected value)은 개인정보일 수 있어 응답에 담지 않는다.
    private Stream<ErrorResponse.FieldError> toFieldErrors(Errors errors) {
        return Stream.concat(
                errors.getFieldErrors().stream()
                        .map(error -> new ErrorResponse.FieldError(error.getField(), error.getDefaultMessage())),
                errors.getGlobalErrors().stream()
                        .map(error -> new ErrorResponse.FieldError(error.getObjectName(), error.getDefaultMessage())));
    }

    private Stream<ErrorResponse.FieldError> toFieldErrors(ParameterValidationResult result) {
        if (result instanceof ParameterErrors errors) {
            return toFieldErrors((Errors) errors);
        }
        String name = result.getMethodParameter().getParameterName();
        return result.getResolvableErrors().stream()
                .map(error -> new ErrorResponse.FieldError(name, error.getDefaultMessage()));
    }
}
