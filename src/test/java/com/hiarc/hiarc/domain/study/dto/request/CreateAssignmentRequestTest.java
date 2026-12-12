package com.hiarc.hiarc.domain.study.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CreateAssignmentRequestTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @Test
    @DisplayName("링크 형식은 보지 않는다 — 어떤 링크든 비어 있지만 않으면 통과한다")
    void acceptsAnyNonBlankLink() {
        // given
        CreateAssignmentRequest request = new CreateAssignmentRequest(
                "https://www.acmicpc.net/workbook/view/42", "https://solved.ac/problems?query=tier:s5", 3);

        // when
        Set<ConstraintViolation<CreateAssignmentRequest>> violations = validator.validate(request);

        // then
        assertThat(violations).isEmpty();
    }

    @Test
    @DisplayName("빈 문자열·공백·null 링크는 거절한다")
    void rejectsBlankLinks() {
        // given
        CreateAssignmentRequest blank = new CreateAssignmentRequest("", "   ", 1);
        CreateAssignmentRequest missing = new CreateAssignmentRequest(null, null, 1);

        // when
        Set<ConstraintViolation<CreateAssignmentRequest>> blankViolations = validator.validate(blank);
        Set<ConstraintViolation<CreateAssignmentRequest>> missingViolations = validator.validate(missing);

        // then
        assertThat(blankViolations)
                .extracting(v -> v.getPropertyPath().toString())
                .containsExactlyInAnyOrder("requiredProblemUrl", "practiceProblemUrl");
        assertThat(missingViolations)
                .extracting(v -> v.getPropertyPath().toString())
                .containsExactlyInAnyOrder("requiredProblemUrl", "practiceProblemUrl");
    }
}
