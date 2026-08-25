package org.example.session10.controller;

import com.langfuse.client.LangfuseClient;
import com.langfuse.client.resources.ingestion.requests.IngestionRequest;
import com.langfuse.client.resources.ingestion.types.IngestionEvent;
import com.langfuse.client.resources.ingestion.types.TraceBody;
import com.langfuse.client.resources.ingestion.types.TraceEvent;
import java.util.UUID;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LangfuseHealthController {

    private final LangfuseClient langfuseClient;

    @Autowired
    public LangfuseHealthController(LangfuseClient langfuseClient) {
        this.langfuseClient = langfuseClient;
    }

    @GetMapping("/api/v1/langfuse/health")
    public String healthCheck() {
        try {
            String traceId = UUID.randomUUID().toString();
            TraceBody traceBody = TraceBody.builder()
                    .id(traceId)
                    .name("health-check")
                    .userId("admin")
                    .metadata(Map.of("source", "session-10-demo"))
                    .build();

            TraceEvent traceEvent = TraceEvent.builder()
                    .id(UUID.randomUUID().toString())
                    .timestamp(OffsetDateTime.now(ZoneOffset.UTC).toString())
                    .body(traceBody)
                    .build();

            IngestionRequest request = IngestionRequest.builder()
                    .addBatch(IngestionEvent.traceCreate(traceEvent))
                    .build();

            // Gửi một trace kiểm tra tới Langfuse thông qua batch ingestion
            com.langfuse.client.resources.ingestion.types.IngestionResponse response = langfuseClient.ingestion().batch(request);
            
            if (!response.getErrors().isEmpty()) {
                return "Connection FAILED. Ingestion Errors: " + response.getErrors().toString();
            }
            return "Connection OK. Created trace ID: " + traceId + " | Successes: " + response.getSuccesses().size();
        } catch (Exception e) {
            return "Connection FAILED: " + e.getMessage();
        }
    }
}
