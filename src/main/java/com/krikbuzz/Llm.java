package com.krikbuzz;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class Llm {
  @Value("${llm.key}") String key;
  @Value("${llm.model}") String model;
  private final RestClient http;
  Llm() {
    var f = new SimpleClientHttpRequestFactory();
    f.setConnectTimeout(Duration.ofSeconds(3)); f.setReadTimeout(Duration.ofSeconds(8));
    http = RestClient.builder().requestFactory(f).build();
  }
  /** Returns null on any failure, so every caller has a fallback. */
  public String ask(String prompt) {
    if (key.isBlank()) return null;
    for (String m : List.of("gemini-3.5-flash-lite", model)) {   // second one is the backup
      try {
        byte[] raw = http.post().uri("https://generativelanguage.googleapis.com/v1beta/models/" + m + ":generateContent")
                .header("x-goog-api-key", key)
                .header("Content-Type", "application/json")
                .body(Map.of("contents", List.of(Map.of("parts", List.of(Map.of("text", prompt))))))
                .retrieve().body(byte[].class);
        String t = new com.fasterxml.jackson.databind.ObjectMapper().readTree(raw)
                .at("/candidates/0/content/parts/0/text").asText().trim();
        if (!t.isEmpty()) return t;
      } catch (Exception e) {
        System.err.println("LLM failed (" + m + "): " + e.getMessage() + " | " + e.getCause());
      }
    }
    return null;
  }
}
