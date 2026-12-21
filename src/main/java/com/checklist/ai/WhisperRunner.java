package com.checklist.ai;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Runs Whisper on this computer to turn a call recording into text with times.
 * Default: the openai-whisper command line ("whisper file --model small --output_format json --output_dir DIR").
 * WHISPER_ENGINE=mlx uses MLX Whisper instead (much faster on Apple chips); if it isn't installed, or it fails,
 * the normal whisper is used. WHISPER_COMMAND may instead hold a full command with {input}, {outdir}, {model},
 * {language} and {prompt} placeholders. The hint words (WHISPER_HINTS) go to Whisper as its initial prompt.
 */
public class WhisperRunner {

    public static class WhisperException extends Exception {
        public WhisperException(String m) { super(m); }
    }

    /** Which program does the work. */
    public enum Engine { OPENAI, MLX, CUSTOM }

    /** Usual install places on a Mac, added after the normal PATH, so Tomcat finds Homebrew and pipx tools. */
    private static final List<String> EXTRA_PATH = List.of("/opt/homebrew/bin", "/usr/local/bin", "/usr/bin", "/bin");

    static String pathValue() {
        String p = System.getenv("PATH");
        StringBuilder b = new StringBuilder(p == null ? "" : p);
        List<String> extra = new ArrayList<>(EXTRA_PATH);
        String home = System.getProperty("user.home");
        if (home != null && !home.isBlank()) extra.add(Paths.get(home, ".local", "bin").toString()); // where pipx puts mlx_whisper
        for (String e : extra) {
            if (!(":" + b + ":").contains(":" + e + ":")) { if (b.length() > 0) b.append(File.pathSeparator); b.append(e); }
        }
        return b.toString();
    }

    /** The program part of WHISPER_COMMAND (first word): the normal openai-whisper program, or a custom command. */
    static String openaiProgram() {
        List<String> parts = split(AiSettings.whisperCommand());
        return parts.isEmpty() ? "whisper" : parts.get(0);
    }

    static String mlxProgram() {
        List<String> parts = split(AiSettings.mlxCommand());
        return parts.isEmpty() ? "mlx_whisper" : parts.get(0);
    }

    static boolean customCommand() { return AiSettings.whisperCommand().contains("{input}"); }

    /** The engine that will run: a custom WHISPER_COMMAND first, then MLX when chosen and installed, otherwise openai-whisper. */
    public static Engine engine() {
        if (customCommand()) return Engine.CUSTOM;
        if ("mlx".equals(AiSettings.whisperEngine()) && find(mlxProgram()) != null) return Engine.MLX;
        return Engine.OPENAI;
    }

    /** The program name to show when Whisper can't be found. */
    static String program() {
        if (!customCommand() && "mlx".equals(AiSettings.whisperEngine())) return mlxProgram() + "\" or \"" + openaiProgram();
        return openaiProgram();
    }

    /** Short name of the Whisper in use, for the draft's "written by" line, such as "Whisper small" or "MLX Whisper small". */
    public static String label() { return label(engine()); }

    static String label(Engine e) {
        if (e == Engine.MLX) {
            String m = AiSettings.mlxModel();
            String shortName = AiSettings.setting("WHISPER_MLX_MODEL") == null ? AiSettings.whisperModel() : m.substring(m.lastIndexOf('/') + 1);
            return "MLX Whisper " + shortName;
        }
        return "Whisper " + AiSettings.whisperModel();
    }

    /** Full path of the Whisper program that will run, or null when it can't be found. */
    public static Path findProgram() {
        Engine e = engine();
        return find(e == Engine.MLX ? mlxProgram() : openaiProgram());
    }

    static Path find(String prog) {
        if (prog.contains("/")) {
            Path p = Paths.get(prog);
            return Files.isRegularFile(p) && Files.isExecutable(p) ? p : null;
        }
        for (String dir : pathValue().split(File.pathSeparator)) {
            if (dir.isBlank()) continue;
            Path p = Paths.get(dir, prog);
            if (Files.isRegularFile(p) && Files.isExecutable(p)) return p;
        }
        return null;
    }

    List<String> command(Path input, Path outDir) { return command(engine(), input, outDir, null); }

    /** The command line for one engine. exe is the openai-whisper program found (used to check whether it can repeat the hint words). */
    List<String> command(Engine e, Path input, Path outDir, Path exe) {
        String lang = AiSettings.whisperLanguage();
        String prompt = AiSettings.whisperPrompt();
        if (e == Engine.CUSTOM) {
            List<String> out = new ArrayList<>();
            for (String part : split(AiSettings.whisperCommand())) {
                if (part.equals("{language}") && lang == null) continue;
                if (part.contains("{prompt}") && prompt == null) {
                    // drop "--prompt {prompt}" completely when there are no hint words
                    if (part.equals("{prompt}") && !out.isEmpty() && out.get(out.size() - 1).startsWith("-")) out.remove(out.size() - 1);
                    continue;
                }
                out.add(part.replace("{input}", input.toString()).replace("{outdir}", outDir.toString())
                        .replace("{model}", AiSettings.whisperModel()).replace("{language}", lang == null ? "" : lang)
                        .replace("{prompt}", prompt == null ? "" : prompt));
            }
            return out;
        }
        if (e == Engine.MLX) {
            List<String> out = new ArrayList<>(split(AiSettings.mlxCommand()));
            out.addAll(List.of(input.toString(), "--model", AiSettings.mlxModel(), "--output-format", "json",
                    "--output-dir", outDir.toString(), "--verbose", "False"));
            if (lang != null) out.addAll(List.of("--language", lang));
            if (prompt != null) out.addAll(List.of("--initial-prompt", prompt));
            return out;
        }
        List<String> out = new ArrayList<>(split(AiSettings.whisperCommand()));
        out.addAll(List.of(input.toString(), "--model", AiSettings.whisperModel(), "--output_format", "json",
                "--output_dir", outDir.toString(), "--verbose", "False"));
        if (lang != null) out.addAll(List.of("--language", lang));
        if (prompt != null) {
            out.addAll(List.of("--initial_prompt", prompt));
            // newer openai-whisper can repeat the hint words for every 30-second part, not only the first
            if (exe != null && canCarryPrompt(exe)) out.addAll(List.of("--carry_initial_prompt", "True"));
        }
        return out;
    }

    private static final Map<String, Boolean> CARRY = new java.util.concurrent.ConcurrentHashMap<>();

    /** Whether this openai-whisper has --carry_initial_prompt (version 20250625 and later). Asked once per program. */
    static boolean canCarryPrompt(Path exe) {
        String key;
        try { key = exe + "@" + Files.getLastModifiedTime(exe).toMillis(); } catch (IOException e) { key = exe.toString(); }
        return CARRY.computeIfAbsent(key, k -> {
            try {
                List<String> cmd = new ArrayList<>(split(AiSettings.whisperCommand()));
                cmd.add("--help");
                ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
                pb.environment().put("PATH", pathValue());
                Process p = pb.start();
                ByteArrayOutputStream log = new ByteArrayOutputStream();
                Thread t = new Thread(() -> drain(p.getInputStream(), log), "cms-whisper-help");
                t.setDaemon(true);
                t.start();
                if (!p.waitFor(60, TimeUnit.SECONDS)) { p.destroyForcibly(); return false; }
                t.join(2000);
                return log.toString(StandardCharsets.UTF_8).contains("--carry_initial_prompt");
            } catch (IOException e) {
                return false;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        });
    }

    private String lastLabel;

    /** The Whisper that made the last transcript, such as "MLX Whisper small". */
    public String lastLabel() { return lastLabel == null ? label() : lastLabel; }

    public Transcript transcribe(Path audio) throws WhisperException {
        Engine e = engine();
        if (e == Engine.MLX) {
            try {
                return transcribe(Engine.MLX, find(mlxProgram()), audio);
            } catch (WhisperException ex) {
                // MLX Whisper failed (for example its model couldn't be downloaded): try the normal whisper if it is installed
                Path normal = find(openaiProgram());
                if (normal == null || ex.getMessage().startsWith("Whisper took longer") || ex.getMessage().startsWith("Transcription was stopped")) throw ex;
                java.util.logging.Logger.getLogger(WhisperRunner.class.getName())
                        .warning("MLX Whisper failed, using the normal whisper instead: " + ex.getMessage());
                return transcribe(Engine.OPENAI, normal, audio);
            }
        }
        return transcribe(e, find(openaiProgram()), audio);
    }

    private Transcript transcribe(Engine engine, Path exe, Path audio) throws WhisperException {
        if (exe == null) throw new WhisperException("Whisper isn't installed on this computer, or the app can't find it. See \"AI setup\" in the README.");
        Path outDir = null;
        try {
            outDir = Files.createTempDirectory("cms-whisper-");
            List<String> cmd = command(engine, audio, outDir, engine == Engine.OPENAI ? exe : null);
            ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true).directory(outDir.toFile());
            pb.environment().put("PATH", pathValue());
            pb.environment().put("PYTHONIOENCODING", "utf-8");
            Process proc = pb.start();
            ByteArrayOutputStream log = new ByteArrayOutputStream();
            Thread drain = new Thread(() -> drain(proc.getInputStream(), log), "cms-whisper-output");
            drain.setDaemon(true);
            drain.start();
            boolean done = proc.waitFor(AiSettings.timeoutMinutes(), TimeUnit.MINUTES);
            if (!done) {
                proc.destroyForcibly();
                throw new WhisperException("Whisper took longer than " + AiSettings.timeoutMinutes() + " minutes and was stopped.");
            }
            drain.join(2000);
            String out = log.toString(StandardCharsets.UTF_8);
            if (proc.exitValue() != 0) throw new WhisperException("Whisper stopped with an error: " + lastLines(out));
            Path json;
            try (Stream<Path> s = Files.list(outDir)) {
                json = s.filter(p -> p.toString().endsWith(".json")).findFirst().orElse(null);
            }
            if (json == null) throw new WhisperException("Whisper finished but wrote no transcript. " + lastLines(out));
            Transcript t = Transcript.fromWhisperJson(Files.readString(json, StandardCharsets.UTF_8));
            if (t.isEmpty()) throw new WhisperException("Whisper heard no speech in this recording.");
            lastLabel = label(engine);
            return t;
        } catch (IOException e) {
            throw new WhisperException("Whisper could not be started: " + e.getMessage());
        } catch (IllegalArgumentException e) {
            throw new WhisperException("Whisper's transcript could not be read: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new WhisperException("Transcription was stopped because the app is shutting down.");
        } finally {
            if (outDir != null) deleteTree(outDir);
        }
    }

    private static void drain(InputStream in, ByteArrayOutputStream log) {
        byte[] buf = new byte[8192];
        try {
            int n;
            while ((n = in.read(buf)) > 0) {
                synchronized (log) { if (log.size() < 200_000) log.write(buf, 0, n); }
            }
        } catch (IOException ignored) { }
    }

    static String lastLines(String out) {
        String[] lines = out.strip().split("\\R");
        StringBuilder b = new StringBuilder();
        for (int i = Math.max(0, lines.length - 3); i < lines.length; i++) b.append(lines[i].strip()).append(' ');
        String s = b.toString().strip();
        return s.length() > 400 ? s.substring(s.length() - 400) : s;
    }

    private static void deleteTree(Path dir) {
        try (Stream<Path> s = Files.walk(dir)) {
            s.sorted(Comparator.reverseOrder()).forEach(p -> { try { Files.deleteIfExists(p); } catch (IOException ignored) { } });
        } catch (IOException ignored) { }
    }

    /** Splits a command into words; "double" or 'single' quotes keep spaces inside one word. */
    static List<String> split(String s) {
        List<String> out = new ArrayList<>();
        if (s == null) return out;
        StringBuilder cur = new StringBuilder();
        char q = 0;
        boolean has = false;
        for (char c : s.toCharArray()) {
            if (q != 0) { if (c == q) q = 0; else cur.append(c); }
            else if (c == '"' || c == '\'') { q = c; has = true; }
            else if (Character.isWhitespace(c)) { if (has || cur.length() > 0) { out.add(cur.toString()); cur.setLength(0); has = false; } }
            else cur.append(c);
        }
        if (has || cur.length() > 0) out.add(cur.toString());
        return out;
    }
}
