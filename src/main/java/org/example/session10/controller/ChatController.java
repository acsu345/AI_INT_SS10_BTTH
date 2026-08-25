package org.example.session10.controller;

import dev.langchain4j.model.chat.ChatLanguageModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.langfuse.client.LangfuseClient;
import com.langfuse.client.resources.ingestion.requests.IngestionRequest;
import com.langfuse.client.resources.ingestion.types.IngestionEvent;
import com.langfuse.client.resources.ingestion.types.TraceBody;
import com.langfuse.client.resources.ingestion.types.TraceEvent;
import com.langfuse.client.resources.ingestion.types.CreateGenerationBody;
import com.langfuse.client.resources.ingestion.types.CreateGenerationEvent;
import java.util.UUID;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@RestController
@RequestMapping("/api/v1/chat")
public class ChatController {
    private final ChatLanguageModel chatLanguageModel;
    private final LangfuseClient langfuseClient;

    public ChatController(ChatLanguageModel chatLanguageModel, LangfuseClient langfuseClient) {
        this.chatLanguageModel = chatLanguageModel;
        this.langfuseClient = langfuseClient;
    }

    @GetMapping
    public String handleChat(@RequestParam String chat){
        String traceId = UUID.randomUUID().toString();
        
        // Execute LLM call
        String response = chatLanguageModel.generate(chat);
        
        try {
            // 1. Create a Trace
            TraceBody traceBody = TraceBody.builder()
                    .id(traceId)
                    .name("chat-completion")
                    .build();
            TraceEvent traceEvent = TraceEvent.builder()
                    .id(UUID.randomUUID().toString())
                    .timestamp(OffsetDateTime.now(ZoneOffset.UTC).toString())
                    .body(traceBody)
                    .build();

            // 2. Create a Generation (LLM span)
            CreateGenerationBody generationBody = CreateGenerationBody.builder()
                    .id(UUID.randomUUID().toString())
                    .traceId(traceId)
                    .name("langchain4j-generate")
                    .input(chat)
                    .output(response)
                    .build();
            CreateGenerationEvent generationEvent = CreateGenerationEvent.builder()
                    .id(UUID.randomUUID().toString())
                    .timestamp(OffsetDateTime.now(ZoneOffset.UTC).toString())
                    .body(generationBody)
                    .build();

            // 3. Batch send to Langfuse
            IngestionRequest request = IngestionRequest.builder()
                    .addBatch(IngestionEvent.traceCreate(traceEvent))
                    .addBatch(IngestionEvent.generationCreate(generationEvent))
                    .build();

            langfuseClient.ingestion().batch(request);
        } catch (Exception e) {
            System.err.println("Failed to send trace to Langfuse: " + e.getMessage());
        }

        return response;
    }
}
