package dev.pcpartsagent.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class OpenAiAgentGateway implements AgentGateway {
    private final RestClient client;
    private final ObjectMapper mapper;
    private final String model;
    private final int maxOutputTokens;

    public OpenAiAgentGateway(
            RestClient.Builder builder,
            ObjectMapper mapper,
            @Value("${pcpartsagent.openai.base-url}") String baseUrl,
            @Value("${pcpartsagent.openai.api-key:}") String apiKey,
            @Value("${pcpartsagent.openai.model}") String model,
            @Value("${pcpartsagent.openai.max-output-tokens:2500}") int maxOutputTokens) {
        RestClient.Builder configured = builder.baseUrl(baseUrl);
        if (apiKey != null && !apiKey.isBlank()) {
            configured.defaultHeader("Authorization", "Bearer " + apiKey);
        }
        this.client = configured.build();
        this.mapper = mapper;
        this.model = model;
        this.maxOutputTokens = maxOutputTokens;
    }

    @Override
    public String run(String role, String instructions, String context) {
        String input = "ROLE: " + role + "\n\nINSTRUCTIONS:\n" + instructions
                + "\n\nINVESTIGATION CONTEXT:\n" + context;
        Map<String, Object> body = Map.of(
                "model", model,
                "input", input,
                "max_output_tokens", maxOutputTokens,
                "reasoning", Map.of("effort", "low"),
                "store", false
        );
        try {
            String response = client.post()
                    .uri("/v1/responses")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);
            return extractText(response, role);
        } catch (RestClientResponseException ex) {
            throw new IllegalStateException("OpenAI request failed (" + ex.getStatusCode()
                    + "): " + safeMessage(ex.getResponseBodyAsString()), ex);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not complete " + role + " agent request: "
                    + ex.getMessage(), ex);
        }
    }

    String extractText(String response, String role) throws Exception {
        if (response == null || response.isBlank()) {
            throw new IllegalStateException("OpenAI returned an empty HTTP response body.");
        }

        JsonNode root = mapper.readTree(response);
        List<String> outputTypes = new ArrayList<>();
        for (JsonNode item : root.path("output")) {
            outputTypes.add(item.path("type").asText("unknown"));
        }
        String responseStatus = root.path("status").asText("unknown");
        if (!"completed".equals(responseStatus) && !"unknown".equals(responseStatus)) {
            throw new IllegalStateException("OpenAI response did not complete. " + diagnostics(root, outputTypes));
        }

        JsonNode direct = root.path("output_text");
        if (direct.isTextual() && !direct.asText().isBlank()) {
            return direct.asText();
        }

        List<String> textParts = new ArrayList<>();
        List<String> refusals = new ArrayList<>();
        for (JsonNode item : root.path("output")) {
            for (JsonNode content : item.path("content")) {
                String contentType = content.path("type").asText("");
                if ("output_text".equals(contentType)) {
                    String value = content.path("text").asText("");
                    if (!value.isBlank()) textParts.add(value);
                } else if ("refusal".equals(contentType)) {
                    String value = content.path("refusal").asText("");
                    if (!value.isBlank()) refusals.add(value);
                }
            }
        }
        if (!textParts.isEmpty()) {
            return String.join("\n", textParts);
        }
        if (!refusals.isEmpty()) {
            throw new IllegalStateException("OpenAI refused the " + role + " request: "
                    + truncate(String.join(" ", refusals), 300));
        }

        throw new IllegalStateException("OpenAI returned no text output. " + diagnostics(root, outputTypes));
    }

    private String diagnostics(JsonNode root, List<String> outputTypes) {
        JsonNode usage = root.path("usage");
        JsonNode outputDetails = usage.path("output_tokens_details");
        String status = root.path("status").asText("unknown");
        String incompleteReason = root.path("incomplete_details").path("reason").asText("none");
        String error = root.path("error").isMissingNode() || root.path("error").isNull()
                ? "none" : truncate(root.path("error").toString(), 300);
        return "responseId=" + root.path("id").asText("unknown")
                + ", status=" + status
                + ", incompleteReason=" + incompleteReason
                + ", model=" + root.path("model").asText(model)
                + ", outputItemTypes=" + outputTypes
                + ", inputTokens=" + usage.path("input_tokens").asText("unknown")
                + ", outputTokens=" + usage.path("output_tokens").asText("unknown")
                + ", reasoningTokens=" + outputDetails.path("reasoning_tokens").asText("unknown")
                + ", error=" + error;
    }

    private String safeMessage(String body) {
        if (body == null || body.isBlank()) return "No error details returned";
        return truncate(body, 500);
    }

    private String truncate(String value, int maxLength) {
        if (value == null) return "";
        return value.length() > maxLength ? value.substring(0, maxLength) + "..." : value;
    }
}
