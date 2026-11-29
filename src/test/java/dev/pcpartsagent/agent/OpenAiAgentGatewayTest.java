package dev.pcpartsagent.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.*;

class OpenAiAgentGatewayTest {

    private OpenAiAgentGateway gateway() {
        return new OpenAiAgentGateway(
                RestClient.builder(),
                new ObjectMapper(),
                "https://example.test",
                "placeholder",
                "gpt-5-mini",
                2500
        );
    }

    @Test
    void extractsTextFromResponsesOutputItems() throws Exception {
        String response = """
                {
                  "status": "completed",
                  "output": [
                    {"type": "reasoning", "content": []},
                    {"type": "message", "content": [
                      {"type": "output_text", "text": "[\\"GPU\\"]"}
                    ]}
                  ]
                }
                """;

        assertEquals("[\"GPU\"]", gateway().extractText(response, "SCOUT"));
    }

    @Test
    void reportsIncompleteResponseAndTokenUsageWhenNoTextExists() {
        String response = """
                {
                  "id": "resp_test",
                  "status": "incomplete",
                  "model": "gpt-5-mini-2025-08-07",
                  "incomplete_details": {"reason": "max_output_tokens"},
                  "usage": {
                    "input_tokens": 18000,
                    "output_tokens": 2500,
                    "output_tokens_details": {"reasoning_tokens": 2500}
                  },
                  "output": [{"type": "reasoning", "content": []}]
                }
                """;

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> gateway().extractText(response, "SCOUT")
        );

        assertTrue(exception.getMessage().contains("status=incomplete"));
        assertTrue(exception.getMessage().contains("incompleteReason=max_output_tokens"));
        assertTrue(exception.getMessage().contains("reasoningTokens=2500"));
        assertTrue(exception.getMessage().contains("responseId=resp_test"));
    }

    @Test
    void reportsRefusalInsteadOfGenericMissingText() {
        String response = """
                {
                  "status": "completed",
                  "output": [
                    {"type": "message", "content": [
                      {"type": "refusal", "refusal": "Request cannot be completed."}
                    ]}
                  ]
                }
                """;

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> gateway().extractText(response, "SCOUT")
        );

        assertTrue(exception.getMessage().contains("refused"));
        assertTrue(exception.getMessage().contains("Request cannot be completed."));
    }

    @Test
    void rejectsEmptyResponseBodyWithSpecificMessage() {
        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> gateway().extractText(" ", "SCOUT")
        );

        assertTrue(exception.getMessage().contains("empty HTTP response body"));
    }
}
