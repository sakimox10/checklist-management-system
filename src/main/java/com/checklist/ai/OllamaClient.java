package com.checklist.ai;

import com.checklist.util.Json;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;

/** Talks to Ollama, which runs Llama on this computer (default http://localhost:11434). No cloud service is called. */
public class OllamaClient {

    public static class OllamaException extends Exception {
        public OllamaException(String m) { super(m); }
    }

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .proxy(HttpClient.Builder.NO_PROXY)
            .build();

    /** Names of the models Ollama has downloaded, or null when Ollama can't be reached. */
    public List<String> models() {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(AiSettings.ollamaUrl() + "/api/tags")).timeout(Duration.ofSeconds(5)).GET().build();
            HttpResponse<String> r = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() != 200) return null;
            List<String> out = new ArrayList<>();
            for (Object o : Json.arr(Json.obj(Json.parse(r.body())).get("models"))) {
                String n = Json.str(Json.obj(o).get("name"));
                if (n != null) out.add(n);
            }
            return out;
        } catch (IOException | RuntimeException e) {
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    /** True when the list holds the model ("llama3.1:8b", or "llama3.1" meaning "llama3.1:latest"). */
    public static boolean hasModel(List<String> models, String wanted) {
        if (models == null || wanted == null) return false;
        String w = wanted.contains(":") ? wanted : wanted + ":latest";
        for (String m : models) if (m.equals(wanted) || m.equals(w)) return true;
        return false;
    }

    /** Asks the model and returns its answer text. With a schema, Ollama makes the answer follow that JSON shape. */
    public String chat(String system, String user, Map<String, Object> schema) throws OllamaException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", AiSettings.ollamaModel());
        body.put("stream", false);
        if (schema != null) body.put("format", schema);
        body.put("options", Map.of("temperature", 0.1, "num_ctx", AiSettings.ollamaContext()));
        body.put("messages", List.of(Map.of("role", "system", "content", system), Map.of("role", "user", "content", user)));
        HttpRequest req = HttpRequest.newBuilder(URI.create(AiSettings.ollamaUrl() + "/api/chat"))
                .timeout(Duration.ofMinutes(AiSettings.timeoutMinutes()))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(Json.write(body)))
                .build();
        HttpResponse<String> r;
        try {
            r = http.send(req, HttpResponse.BodyHandlers.ofString());
        } catch (java.net.http.HttpTimeoutException e) {
            throw new OllamaException("Llama took longer than " + AiSettings.timeoutMinutes() + " minutes and was stopped.");
        } catch (IOException e) {
            throw new OllamaException("Ollama isn't running at " + AiSettings.ollamaUrl() + ". Open the Ollama app (or run \"ollama serve\"), then press Try again.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new OllamaException("Drafting was stopped because the app is shutting down.");
        }
        if (r.statusCode() == 404) throw new OllamaException("Ollama doesn't have the model \"" + AiSettings.ollamaModel() + "\". Run: ollama pull " + AiSettings.ollamaModel());
        if (r.statusCode() != 200) throw new OllamaException("Ollama answered with an error (" + r.statusCode() + "): " + shorten(r.body()));
        try {
            String content = Json.str(Json.obj(Json.obj(Json.parse(r.body())).get("message")).get("content"));
            if (content == null || content.isBlank()) throw new OllamaException("Llama gave an empty answer.");
            return content;
        } catch (IllegalArgumentException e) {
            throw new OllamaException("Ollama's answer could not be read.");
        }
    }

    private static String shorten(String s) {
        if (s == null) return "";
        s = s.replaceAll("\\s+", " ").trim();
        return s.length() > 300 ? s.substring(0, 300) + "..." : s;
    }
}
