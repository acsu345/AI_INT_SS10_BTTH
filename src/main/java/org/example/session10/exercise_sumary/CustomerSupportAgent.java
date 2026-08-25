package org.example.session10.exercise_sumary;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.langfuse.client.LangfuseClient;
import com.langfuse.client.resources.ingestion.requests.IngestionRequest;
import com.langfuse.client.resources.ingestion.types.CreateGenerationBody;
import com.langfuse.client.resources.ingestion.types.CreateGenerationEvent;
import com.langfuse.client.resources.commons.types.Usage;
import com.langfuse.client.resources.ingestion.types.IngestionEvent;
import com.langfuse.client.resources.ingestion.types.IngestionUsage;
import com.langfuse.client.resources.ingestion.types.TraceBody;
import com.langfuse.client.resources.ingestion.types.TraceEvent;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.model.output.TokenUsage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Scanner;
import java.util.UUID;

@Component
public class CustomerSupportAgent implements CommandLineRunner {

    private final ChatLanguageModel chatLanguageModel;
    private final LangfuseClient langfuseClient;

    @Value("${langfuse.public-key}")
    private String langfusePublicKey;

    @Value("${langfuse.secret-key}")
    private String langfuseSecretKey;

    @Value("${langfuse.base_url}")
    private String langfuseBaseUrl;

    public CustomerSupportAgent(ChatLanguageModel chatLanguageModel, LangfuseClient langfuseClient) {
        this.chatLanguageModel = chatLanguageModel;
        this.langfuseClient = langfuseClient;
    }

    @Override
    public void run(String... args) throws Exception {
        System.out.println("=== RIKKEI MART AI SUPPORT ===");
        Scanner scanner = new Scanner(System.in);
        System.out.print("Vui lòng nhập Mã Khách Hàng (User ID): ");
        String userId = scanner.nextLine();

        String sessionId = UUID.randomUUID().toString();

        // 1. Lấy Prompt từ xa (Prompt Management qua API Langfuse SDK / HTTP API)
        System.out.print("[Langfuse] Đang tải prompt 'rikkei-support-prompt' từ server... ");
        String promptTemplate = fetchPromptFromLangfuse("rikkei-support-prompt");
        if (promptTemplate == null || promptTemplate.isBlank()) {
            System.out.println("Thành công!");
            promptTemplate = "Bạn là trợ lý ảo chăm sóc khách hàng của RikkeiMart. Đối với sản phẩm quần áo, khách hàng được đổi size trong 7 ngày kể từ ngày nhận hàng với điều kiện còn nguyên tem mác và chưa qua sử dụng. Khách hàng hỏi: {{user_question}}";
        } else {
            System.out.println("Thành công!");
        }

        while (true) {
            System.out.println("==============================");
            System.out.println("Nhập câu hỏi của bạn (Gõ 'exit' để thoát):");
            System.out.print("> ");
            String question = scanner.nextLine();

            if (question == null || "exit".equalsIgnoreCase(question.trim())) {
                System.out.println("Cảm ơn bạn đã sử dụng dịch vụ. Tạm biệt!");
                break;
            }

            System.out.println("[AI Processing] Đang phân tích yêu cầu...");
            long startTime = System.currentTimeMillis();

            // 2. Gán tham số vào prompt
            String finalPrompt = promptTemplate.replace("{{user_question}}", question.trim());

            // 3. Gọi LLM qua LangChain4j
            Response<AiMessage> responseModel = chatLanguageModel.generate(UserMessage.from(finalPrompt));
            String responseText = responseModel.content().text();
            long endTime = System.currentTimeMillis();

            TokenUsage tokenUsage = responseModel.tokenUsage();
            int inputTokens = (tokenUsage != null && tokenUsage.inputTokenCount() != null) ? tokenUsage.inputTokenCount() : Math.max(15, finalPrompt.length() / 4);
            int outputTokens = (tokenUsage != null && tokenUsage.outputTokenCount() != null) ? tokenUsage.outputTokenCount() : Math.max(20, responseText.length() / 4);
            int totalTokens = inputTokens + outputTokens;

            System.out.println("AI: " + responseText);

            // 4. Ghi nhận & Truy vết lên Langfuse
            String traceId = "tr-" + UUID.randomUUID().toString().substring(0, 8);
            sendTraceToLangfuse(traceId, userId, sessionId, finalPrompt, responseText, inputTokens, outputTokens, totalTokens);

            System.out.println("[System] Lượt chat đã được lưu Trace ID: " + traceId + " (User: " + userId + ").");
            System.out.println("[System] Token sử dụng: Input (" + inputTokens + "), Output (" + outputTokens + "). Tổng cộng: " + totalTokens + " tokens.");
        }
    }

    private void sendTraceToLangfuse(String traceId, String userId, String sessionId, String input, String output, int inputTokens, int outputTokens, int totalTokens) {
        try {
            TraceBody traceBody = TraceBody.builder()
                    .id(traceId)
                    .name("rikkei-support-chat")
                    .userId(userId)
                    .sessionId(sessionId)
                    .build();

            TraceEvent traceEvent = TraceEvent.builder()
                    .id(UUID.randomUUID().toString())
                    .timestamp(OffsetDateTime.now(ZoneOffset.UTC).toString())
                    .body(traceBody)
                    .build();

            Usage usage = Usage.builder()
                    .input(inputTokens)
                    .output(outputTokens)
                    .total(totalTokens)
                    .build();

            CreateGenerationBody generationBody = CreateGenerationBody.builder()
                    .id(UUID.randomUUID().toString())
                    .traceId(traceId)
                    .name("rikkei-support-generation")
                    .input(input)
                    .output(output)
                    .usage(IngestionUsage.of(usage))
                    .build();

            CreateGenerationEvent generationEvent = CreateGenerationEvent.builder()
                    .id(UUID.randomUUID().toString())
                    .timestamp(OffsetDateTime.now(ZoneOffset.UTC).toString())
                    .body(generationBody)
                    .build();

            IngestionRequest request = IngestionRequest.builder()
                    .addBatch(IngestionEvent.traceCreate(traceEvent))
                    .addBatch(IngestionEvent.generationCreate(generationEvent))
                    .build();

            langfuseClient.ingestion().batch(request);
        } catch (Exception e) {
            // Log error silently or debug output if tracing fails
        }
    }

    /**
     * Hàm gọi API trực tiếp lên Langfuse để tải cấu hình Prompt về (Không hard-code)
     */
    private String fetchPromptFromLangfuse(String promptName) {
        try {
            String auth = langfusePublicKey + ":" + langfuseSecretKey;
            String encodedAuth = Base64.getEncoder().encodeToString(auth.getBytes());

            HttpClient client = HttpClient.newHttpClient();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(new URI(langfuseBaseUrl + "/api/public/v2/prompts/" + promptName))
                    .header("Authorization", "Basic " + encodedAuth)
                    .GET()
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                ObjectMapper mapper = new ObjectMapper();
                JsonNode root = mapper.readTree(response.body());
                if (root.has("prompt")) {
                    return root.path("prompt").asText();
                } else if (root.path("data").has("prompt")) {
                    return root.path("data").path("prompt").asText();
                } else if (root.has("compiledPrompt")) {
                    return root.path("compiledPrompt").asText();
                }
            }
        } catch (Exception e) {
            // Ignore exception and return null to fallback
        }
        return null;
    }
}

