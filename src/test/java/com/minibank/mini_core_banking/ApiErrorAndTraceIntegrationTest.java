package com.minibank.mini_core_banking;

import com.minibank.mini_core_banking.domain.account.history.repository.TransferHistoryRepository;
import com.minibank.mini_core_banking.domain.account.repository.AccountRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@ExtendWith(OutputCaptureExtension.class)
class ApiErrorAndTraceIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

    @DynamicPropertySource
    static void configureDataSource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.datasource.driver-class-name", postgres::getDriverClassName);
    }

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransferHistoryRepository transferHistoryRepository;

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @BeforeEach
    @AfterEach
    void clean() {
        transferHistoryRepository.deleteAllInBatch();
        accountRepository.deleteAllInBatch();
    }

    @Test
    void clientMistakesAreNotReportedAsServerErrors() throws Exception {
        assertError(send("GET", "/nope", null), 404, "NOT_FOUND");
        assertError(send("GET", "/accounts/abc", null), 400, "INVALID_REQUEST");
        assertError(send("DELETE", "/accounts", null), 405, "METHOD_NOT_ALLOWED");
    }

    @Test
    void valuesLongerThanTheColumnsAreRejected() throws Exception {
        assertError(send("POST", "/accounts", account("n".repeat(65), "owner")), 400, "INVALID_REQUEST");
        assertError(send("POST", "/accounts", account("short", "o".repeat(101))), 400, "INVALID_REQUEST");
        assertError(send("POST", "/accounts/transfer", transfer(1, 2, "k".repeat(129))), 400, "INVALID_REQUEST");
    }

    @Test
    void duplicateAccountNumberIsAConflict() throws Exception {
        assertThat(send("POST", "/accounts", account("dup", "a")).statusCode()).isEqualTo(200);

        assertError(send("POST", "/accounts", account("dup", "b")), 409, "DUPLICATE_ACCOUNT");
    }

    @Test
    void transferCanBeTracedByRequestIdWithoutExposingTheKey(CapturedOutput output) throws Exception {
        long from = createAccount("from");
        long to = createAccount("to");
        String key = "secret-" + UUID.randomUUID();
        String requestId = "trace-" + UUID.randomUUID();

        HttpRequest request = builder("/accounts/transfer")
                .header("X-Request-ID", requestId)
                .POST(HttpRequest.BodyPublishers.ofString(transfer(from, to, key)))
                .build();
        assertThat(httpClient.send(request, HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(200);

        assertThat(output.getAll().lines())
                .anyMatch(line -> line.contains("requestId=" + requestId)
                        && line.contains("transfer outcome=success"));
        assertThat(output.getAll()).doesNotContain(key);

        String history = send("GET", "/transfers", null).body();
        assertThat(history).contains(requestId).doesNotContain(key).doesNotContain("idempotencyKey");
    }

    private long createAccount(String number) throws Exception {
        String body = send("POST", "/accounts", account(number, number)).body();
        var matcher = java.util.regex.Pattern.compile("\"id\":(\\d+)").matcher(body);
        assertThat(matcher.find()).isTrue();
        return Long.parseLong(matcher.group(1));
    }

    private String account(String number, String owner) {
        return """
                {"accountNumber":"%s","balance":1000,"ownerName":"%s"}""".formatted(number, owner);
    }

    private String transfer(long from, long to, String key) {
        return """
                {"fromAccountId":%d,"toAccountId":%d,"amount":100,"idempotencyKey":"%s"}""".formatted(from, to, key);
    }

    private HttpRequest.Builder builder(String path) {
        return HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json");
    }

    private HttpResponse<String> send(String method, String path, String body) throws Exception {
        HttpRequest request = builder(path)
                .method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private void assertError(HttpResponse<String> response, int status, String code) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.body()).contains("\"code\":\"" + code + "\"");
    }
}
