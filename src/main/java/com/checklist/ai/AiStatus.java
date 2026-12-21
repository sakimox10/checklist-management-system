package com.checklist.ai;

import java.nio.file.Path;
import java.util.List;

/** Whether the local AI tools are ready: Whisper found, Ollama running, and the Llama model downloaded. Checked at most every 15 seconds. */
public final class AiStatus {
    public final boolean enabled, whisperOk, ollamaOk, modelOk;
    public final String whisperPath;

    private AiStatus(boolean enabled, boolean whisperOk, String whisperPath, boolean ollamaOk, boolean modelOk) {
        this.enabled = enabled; this.whisperOk = whisperOk; this.whisperPath = whisperPath; this.ollamaOk = ollamaOk; this.modelOk = modelOk;
    }

    public boolean isReady() { return enabled && whisperOk && ollamaOk && modelOk; }
    public boolean isEnabled() { return enabled; }
    public boolean isWhisperOk() { return whisperOk; }
    public boolean isOllamaOk() { return ollamaOk; }
    public boolean isModelOk() { return modelOk; }
    public String getWhisperModel() { return AiSettings.whisperModel(); }
    public String getOllamaModel() { return AiSettings.ollamaModel(); }
    public String getOllamaUrl() { return AiSettings.ollamaUrl(); }
    public String getWhisperCommand() { return WhisperRunner.program(); }

    /** One plain sentence on what is missing, or null when ready. */
    public String getProblem() {
        if (!enabled) return "AI is switched off (AI_ENABLED=false in config/local.env).";
        if (!whisperOk) return "Whisper isn't installed, or the app can't find \"" + WhisperRunner.program() + "\".";
        if (!ollamaOk) return "Ollama isn't running at " + AiSettings.ollamaUrl() + ".";
        if (!modelOk) return "Ollama doesn't have the model \"" + AiSettings.ollamaModel() + "\" yet (run: ollama pull " + AiSettings.ollamaModel() + ").";
        return null;
    }

    private static volatile AiStatus last;
    private static volatile long lastAt;

    public static AiStatus get() {
        AiStatus s = last;
        if (s != null && System.currentTimeMillis() - lastAt < 15_000) return s;
        s = check();
        last = s;
        lastAt = System.currentTimeMillis();
        return s;
    }

    public static void forget() { last = null; }

    static AiStatus check() {
        if (!AiSettings.enabled()) return new AiStatus(false, false, null, false, false);
        Path w = WhisperRunner.findProgram();
        List<String> models = new OllamaClient().models();
        return new AiStatus(true, w != null, w == null ? null : w.toString(), models != null, OllamaClient.hasModel(models, AiSettings.ollamaModel()));
    }
}
