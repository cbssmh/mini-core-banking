package com.minibank.mini_core_banking;

import com.minibank.mini_core_banking.global.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class UnexpectedErrorLoggingTest {

    @Test
    void unexpectedErrorsKeepTheirCauseInTheLog(CapturedOutput output) {
        var response = new GlobalExceptionHandler().handleException(
                new IllegalStateException("boom-cause"),
                new MockHttpServletRequest("GET", "/accounts"));

        assertThat(response.getStatusCode().value()).isEqualTo(500);
        assertThat(output.getAll())
                .contains("unexpected error method=GET path=/accounts")
                .contains("boom-cause");
    }
}
