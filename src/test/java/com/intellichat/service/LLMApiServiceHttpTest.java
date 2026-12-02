package com.intellichat.service;

import com.sun.net.httpserver.HttpServer;
import com.intellichat.model.ChatMessage;
import com.intellichat.model.ResponseStyle;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Exercises the real HTTP path against a local stub server. The stub stands in for Gemini only for
 * status-code and wire-format checks; live Gemini verification is a separate step.
 */
class LLMApiServiceHttpTest {

    private static final String KEY = "test-key-b41c08";
    private static final String GEMINI_PATH = "/v1beta/openai/chat/completions";

    private HttpServer server;
    private final AtomicReference<String> lastBody = new AtomicReference<>();
    private final AtomicReference<String> lastAuth = new AtomicReference<>();
    private volatile int status = 200;
    private volatile String responseBody = "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\" Hello there \"}}]}";

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            lastBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            lastAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] bytes = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private String endpoint() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + GEMINI_PATH;
    }

    private LLMApiService gemini(String model) {
        return new LLMApiService(new AIProviderConfig(AIProviderConfig.ProviderType.GEMINI, KEY, endpoint(), model, 0.7));
    }

    private AIException expectFailure(LLMApiService service) {
        AIException ex = assertThrows(AIException.class,
                () -> service.generateResponse(List.of(ChatMessage.user("ping")), ResponseStyle.SIMPLE));
        assertFalse(String.valueOf(ex.getMessage()).contains(KEY), "API key leaked into error message");
        return ex;
    }

    @Test
    void successfulGeminiResponseIsParsedAndSentWithTheEnteredModelAndKey() throws Exception {
        String reply = gemini("gemini-3.8-flash").generateResponse(List.of(
                ChatMessage.user("First question"),
                ChatMessage.assistant("First answer", ResponseStyle.SIMPLE),
                ChatMessage.user("Second question")), ResponseStyle.SIMPLE);

        assertEquals("Hello there", reply);
        assertEquals("Bearer " + KEY, lastAuth.get());
        assertTrue(lastBody.get().contains("\"model\":\"gemini-3.8-flash\""));
        int first = lastBody.get().indexOf("First question");
        int second = lastBody.get().indexOf("Second question");
        assertTrue(first > 0 && second > first, "conversation history must be sent in order");
    }

    @Test
    void authenticationFailureIsReportedAsAuthenticationError() {
        status = 401;
        responseBody = "{\"error\":{\"message\":\"API key not valid. Key was " + KEY + "\"}}";
        AIException ex = expectFailure(gemini("gemini-3.8-flash"));
        assertEquals(AIException.ErrorType.AUTHENTICATION_ERROR, ex.getErrorType());
        assertTrue(ex.getMessage().contains("Invalid or expired API key"));
    }

    @Test
    void forbiddenIsReportedAsAuthenticationErrorWithRedactedDetail() {
        status = 403;
        responseBody = "{\"error\":{\"message\":\"Permission denied for key " + KEY + "\"}}";
        AIException ex = expectFailure(gemini("gemini-3.8-flash"));
        assertEquals(AIException.ErrorType.AUTHENTICATION_ERROR, ex.getErrorType());
        assertTrue(ex.getMessage().contains("[REDACTED]"));
    }

    @Test
    void missingModelIsReportedAsConfigurationError() {
        status = 404;
        responseBody = "{\"error\":{\"message\":\"models/gemini-1.5-flash is not found\"}}";
        AIException ex = expectFailure(gemini("gemini-1.5-flash"));
        assertEquals(AIException.ErrorType.CONFIGURATION_ERROR, ex.getErrorType());
        assertTrue(ex.getMessage().contains("gemini-1.5-flash"));
    }

    @Test
    void rateLimitIsReportedAsRateLimitError() {
        status = 429;
        responseBody = "{\"error\":{\"message\":\"Quota exceeded\"}}";
        AIException ex = expectFailure(gemini("gemini-3.8-flash"));
        assertEquals(AIException.ErrorType.RATE_LIMIT_EXCEEDED, ex.getErrorType());
    }

    @Test
    void serverErrorIsReportedAsApiError() {
        status = 500;
        responseBody = "internal failure";
        AIException ex = expectFailure(gemini("gemini-3.8-flash"));
        assertEquals(AIException.ErrorType.API_ERROR, ex.getErrorType());
        assertTrue(ex.getMessage().contains("500"));
    }

    @Test
    void unreachableHostWithShortConnectTimeoutIsReportedAsNetworkError() {
        HttpClient shortTimeout = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(300)).build();
        LLMApiService service = new LLMApiService(
                new AIProviderConfig(AIProviderConfig.ProviderType.GEMINI, KEY,
                        "http://10.255.255.1:9" + GEMINI_PATH, "gemini-3.8-flash", 0.7),
                shortTimeout, null);
        AIException ex = expectFailure(service);
        assertEquals(AIException.ErrorType.NETWORK_ERROR, ex.getErrorType());
    }

    @Test
    void malformedProviderResponseIsRejectedWithoutLeakingKey() {
        responseBody = "{\"unexpected\":\"" + KEY + "\"}";
        AIException ex = expectFailure(gemini("gemini-3.8-flash"));
        assertEquals(AIException.ErrorType.INVALID_RESPONSE, ex.getErrorType());
    }

    @Test
    void ollamaRequestsStillSendNoAuthorizationHeader() throws Exception {
        responseBody = "{\"message\":{\"role\":\"assistant\",\"content\":\"Local hello\"}}";
        LLMApiService ollama = new LLMApiService(new AIProviderConfig(AIProviderConfig.ProviderType.OLLAMA,
                "", endpoint(), "qwen3.5:9b", 0.7));
        String reply = ollama.generateResponse(List.of(ChatMessage.user("hi")), ResponseStyle.SIMPLE);
        assertEquals("Local hello", reply);
        assertNull(lastAuth.get());
        assertTrue(lastBody.get().contains("\"stream\":false"));
    }
}
