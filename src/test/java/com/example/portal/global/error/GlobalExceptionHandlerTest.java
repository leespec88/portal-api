package com.example.portal.global.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

class GlobalExceptionHandlerTest {

    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new FailingController())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void bodyValidationFailureReturnsFieldError() throws Exception {
        postJson("/test/body", "{\"name\":\"\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.errors[0].field").value("name"));
    }

    @Test
    void parameterValidationFailureReturnsParameterName() throws Exception {
        mockMvc.perform(get("/test/parameter").param("page", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.errors[0].field").value("page"));
    }

    @Test
    void objectLevelValidationFailureReturnsObjectName() throws Exception {
        postJson("/test/object", "{\"first\":\"a\",\"second\":\"b\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("matchingRequest"));
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        postJson("/test/body", "{")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void typeMismatchReturns400() throws Exception {
        mockMvc.perform(get("/test/parameter").param("page", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void validationFailureDoesNotEchoRejectedValue() throws Exception {
        String body = postJson("/test/password", "{\"password\":\"pw-123\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("password"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(body).doesNotContain("pw-123");
    }

    @Test
    void unexpectedExceptionDoesNotExposeInternalMessage() throws Exception {
        String body = mockMvc.perform(get("/test/failure"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(body).doesNotContain("secret-detail");
    }

    private ResultActions postJson(String path, String json) throws Exception {
        return mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    record NameRequest(@NotBlank String name) {
    }

    record PasswordRequest(@Size(min = 12) String password) {
    }

    @Matching
    record MatchingRequest(String first, String second) {
    }

    @Target(ElementType.TYPE)
    @Retention(RetentionPolicy.RUNTIME)
    @Constraint(validatedBy = MatchingValidator.class)
    @interface Matching {

        String message() default "values do not match";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    public static class MatchingValidator implements ConstraintValidator<Matching, MatchingRequest> {

        @Override
        public boolean isValid(MatchingRequest request, ConstraintValidatorContext context) {
            return request.first().equals(request.second());
        }
    }

    @RestController
    static class FailingController {

        @PostMapping("/test/body")
        void body(@Valid @RequestBody NameRequest request) {
        }

        @PostMapping("/test/password")
        void password(@Valid @RequestBody PasswordRequest request) {
        }

        @PostMapping("/test/object")
        void object(@Valid @RequestBody MatchingRequest request) {
        }

        @GetMapping("/test/parameter")
        void parameter(@RequestParam("page") @Min(1) int page) {
        }

        @GetMapping("/test/failure")
        void fail() {
            throw new IllegalStateException("secret-detail");
        }
    }
}
