package com.checklist.ai;

import java.util.List;

/**
 * Settings for the local AI tools, read from config/local.env (environment variables) or -D system properties.
 * Everything runs on this computer: Whisper turns the recording into text, and Ollama runs Llama to write the draft.
 * No cloud service is called.
 */
public final class AiSettings {
    private AiSettings() {}

    static String setting(String name) {
        String v = System.getenv(name);
        if (v == null || v.isBlank()) v = System.getProperty(name);
        return v == null || v.isBlank() ? null : v.trim();
    }

    private static String or(String name, String def) { String v = setting(name); return v == null ? def : v; }

    private static int intOr(String name, int def) {
        try { String v = setting(name); return v == null ? def : Integer.parseInt(v); } catch (NumberFormatException e) { return def; }
    }

    /** Set AI_ENABLED=false to switch the AI off completely (the Client calls page still works for typing drafts by hand). */
    public static boolean enabled() { return !"false".equalsIgnoreCase(or("AI_ENABLED", "true")); }

    /** The Whisper program. Default "whisper" (openai-whisper, e.g. brew install openai-whisper). May be a full path,
     *  or a full command with {input}, {outdir}, {model} and {language} placeholders (for whisper.cpp and others). */
    public static String whisperCommand() { return or("WHISPER_COMMAND", "whisper"); }
    public static String whisperModel() { return or("WHISPER_MODEL", "small"); }
    /** Language code such as "en" or "hi". Empty means Whisper detects it. */
    public static String whisperLanguage() { return setting("WHISPER_LANGUAGE"); }

    /** Which Whisper runs: "openai" (default, the openai-whisper "whisper" command) or "mlx"
     *  (MLX Whisper, much faster on Apple chips). When MLX Whisper isn't installed, the normal whisper is used instead. */
    public static String whisperEngine() {
        String v = or("WHISPER_ENGINE", "openai").toLowerCase(java.util.Locale.ROOT);
        return v.equals("mlx") || v.equals("mlx-whisper") || v.equals("mlx_whisper") || v.equals("apple") ? "mlx" : "openai";
    }
    /** The MLX Whisper program (pipx install mlx-whisper). May be a full path. */
    public static String mlxCommand() { return or("WHISPER_MLX_COMMAND", "mlx_whisper"); }
    /** The MLX model: WHISPER_MLX_MODEL if set (a Hugging Face name or a local folder), otherwise the one that matches WHISPER_MODEL. */
    public static String mlxModel() {
        String v = setting("WHISPER_MLX_MODEL");
        if (v != null) return v;
        String m = whisperModel();
        if (m.contains("/")) return m;
        return switch (m) {
            case "tiny" -> "mlx-community/whisper-tiny";
            case "turbo", "large-v3-turbo" -> "mlx-community/whisper-large-v3-turbo";
            case "large" -> "mlx-community/whisper-large-v3-mlx";
            default -> "mlx-community/whisper-" + m + "-mlx";
        };
    }

    /** Words Whisper should expect in calls (used when WHISPER_HINTS isn't set). Common terms for an Indian compliance firm. */
    public static final List<String> DEFAULT_HINTS = List.of(
            "PAN card", "Aadhaar", "GST", "GSTIN", "GSTR-1", "GSTR-3B", "GSTR-9", "TDS", "TCS", "TAN", "ITR", "Form 16",
            "Form 26AS", "ROC", "MCA", "CIN", "DIN", "DSC", "AOC-4", "MGT-7", "MSME", "Udyam", "EPF", "ESIC",
            "professional tax", "FSSAI", "IEC", "LUT", "e-way bill", "e-invoice", "input tax credit", "KYC");
    /** Longest prompt passed to Whisper. Whisper reads only about 220 tokens of prompt, so a longer list loses words. */
    public static final int MAX_PROMPT_CHARS = 600;

    /** The hint words: WHISPER_HINTS as a comma-separated list, the default list when it isn't set, none when it is "none" or "off". */
    public static List<String> whisperHints() {
        String v = setting("WHISPER_HINTS");
        if (v == null) return DEFAULT_HINTS;
        if (v.equalsIgnoreCase("none") || v.equalsIgnoreCase("off")) return List.of();
        java.util.LinkedHashMap<String, String> seen = new java.util.LinkedHashMap<>();
        for (String w : v.split("[,;\\n]")) {
            String t = w.strip().replaceAll("\\s+", " ");
            if (t.startsWith("\"") && t.endsWith("\"") && t.length() > 1) t = t.substring(1, t.length() - 1).strip();
            if (!t.isEmpty()) seen.putIfAbsent(t.toLowerCase(java.util.Locale.ROOT), t);
        }
        return List.copyOf(seen.values());
    }

    /** The text given to Whisper as its initial prompt, built from the hint words, or null when there are none.
     *  Words that would make it longer than MAX_PROMPT_CHARS are left out. */
    public static String whisperPrompt() {
        List<String> hints = whisperHints();
        if (hints.isEmpty()) return null;
        StringBuilder b = new StringBuilder("Glossary: ");
        int used = 0;
        for (String h : hints) {
            String add = (used == 0 ? "" : ", ") + h;
            if (b.length() + add.length() + 1 > MAX_PROMPT_CHARS) break;
            b.append(add);
            used++;
        }
        return used == 0 ? null : b.append('.').toString();
    }

    public static String ollamaUrl() {
        String u = or("OLLAMA_URL", "http://localhost:11434");
        return u.endsWith("/") ? u.substring(0, u.length() - 1) : u;
    }
    public static String ollamaModel() { return or("OLLAMA_MODEL", "llama3.1:8b"); }
    /** How much text Llama reads at once. 16384 fits about an hour of talk on a 16 GB Mac. */
    public static int ollamaContext() { return Math.max(2048, intOr("OLLAMA_NUM_CTX", 16384)); }
    /** Longest time one transcription or one draft may take before it is stopped. */
    public static int timeoutMinutes() { return Math.max(1, intOr("AI_TIMEOUT_MINUTES", 90)); }
    /** Biggest call recording that can be uploaded, in MB. */
    public static int maxUploadMb() { return Math.max(1, intOr("CALL_MAX_MB", 300)); }
    /** Transcript characters sent to Llama in one go; longer calls are split into parts. */
    public static int chunkChars() { return Math.max(2000, intOr("AI_CHUNK_CHARS", 30000)); }
}
