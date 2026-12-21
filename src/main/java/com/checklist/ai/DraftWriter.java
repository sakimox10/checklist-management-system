package com.checklist.ai;

import com.checklist.util.Json;

import java.util.*;

/**
 * Asks Llama (through Ollama) to turn a call transcript into a requirements draft.
 * Llama only drafts. A manager always reads, edits and approves it before anyone else sees it.
 */
public class DraftWriter {
    private final OllamaClient ollama;
    public DraftWriter() { this(new OllamaClient()); }
    public DraftWriter(OllamaClient ollama) { this.ollama = ollama; }

    static final String SYSTEM = String.join("\n",
            "You help a compliance consulting company. You read the transcript of a call with a client and write a requirements draft for the manager.",
            "Rules:",
            "- Use only what is said in the transcript. Never invent names, numbers, laws, dates or documents.",
            "- Each transcript line starts with its time, like [03:12]. Give every item the time of the line it comes from, as \"mm:ss\" (or \"h:mm:ss\").",
            "- summary: 2 to 4 plain sentences on what the client needs.",
            "- requirements: each piece of work the client wants done.",
            "- documents: each document or record the client must provide.",
            "- dates: each deadline or date mentioned, with what it is for.",
            "- questions: anything unclear or still to be confirmed with the client.",
            "- Short, clear items in plain English, one idea per item. Leave a list empty if the call has nothing for it.",
            "Reply with JSON only.");

    static Map<String, Object> schema() {
        Map<String, Object> item = Map.of("type", "object",
                "properties", Map.of("text", Map.of("type", "string"), "time", Map.of("type", "string")),
                "required", List.of("text", "time"));
        Map<String, Object> list = Map.of("type", "array", "items", item);
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("summary", Map.of("type", "string"));
        props.put("requirements", list);
        props.put("documents", list);
        props.put("dates", list);
        props.put("questions", list);
        return Map.of("type", "object", "properties", props,
                "required", List.of("summary", "requirements", "documents", "dates", "questions"));
    }

    public Draft write(Transcript t, String clientName, String callDate) throws OllamaClient.OllamaException {
        List<List<String>> parts = chunks(t.lines(), AiSettings.chunkChars());
        Draft out = new Draft();
        List<String> summaries = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int n = 0; n < parts.size(); n++) {
            String head = "Client: " + clientName + "\nCall date: " + callDate
                    + (parts.size() > 1 ? "\nThis is part " + (n + 1) + " of " + parts.size() + " of the call." : "")
                    + "\n\nTranscript:\n";
            String answer = ollama.chat(SYSTEM, head + String.join("\n", parts.get(n)), schema());
            Map<String, Object> m;
            try { m = Json.obj(Json.parse(stripFence(answer))); }
            catch (IllegalArgumentException e) { throw new OllamaClient.OllamaException("Llama's answer wasn't valid JSON. Press Try again."); }
            String s = Json.str(m.get("summary"));
            if (s != null && !s.isBlank()) summaries.add(s.trim());
            add(out.requirements, m.get("requirements"), seen);
            add(out.documents, m.get("documents"), seen);
            add(out.dates, m.get("dates"), seen);
            add(out.questions, m.get("questions"), seen);
        }
        out.summary = String.join("\n\n", summaries);
        if (out.summary.isBlank() && out.requirements.isEmpty() && out.documents.isEmpty() && out.dates.isEmpty() && out.questions.isEmpty())
            throw new OllamaClient.OllamaException("Llama found nothing to put in the draft. You can write it yourself.");
        return out;
    }

    private static void add(List<String> into, Object raw, Set<String> seen) {
        for (Object o : Json.arr(raw)) {
            String text, time = null;
            if (o instanceof String s) text = s;
            else { Map<String, Object> it = Json.obj(o); text = Json.str(it.get("text")); time = Json.str(it.get("time")); }
            if (text == null) continue;
            text = text.replaceAll("\\s+", " ").replaceAll("\\s*\\[(\\d{1,2}:)?\\d{1,2}:\\d{2}\\]\\s*$", "").trim();
            text = text.replaceAll("^[-*\u2022]\\s*", "");
            if (text.isEmpty() || !seen.add(text.toLowerCase(Locale.ROOT))) continue;
            Double sec = TimeText.parse(time);
            into.add(sec == null ? text : text + " [" + TimeText.format(sec) + "]");
        }
    }

    static String stripFence(String s) {
        s = s.trim();
        if (s.startsWith("```")) {
            s = s.replaceFirst("^```[a-zA-Z]*\\s*", "");
            if (s.endsWith("```")) s = s.substring(0, s.length() - 3);
        }
        return s.trim();
    }

    static List<List<String>> chunks(List<String> lines, int max) {
        List<List<String>> out = new ArrayList<>();
        List<String> cur = new ArrayList<>();
        int size = 0;
        for (String l : lines) {
            if (size + l.length() > max && !cur.isEmpty()) { out.add(cur); cur = new ArrayList<>(); size = 0; }
            cur.add(l);
            size += l.length() + 1;
        }
        if (!cur.isEmpty()) out.add(cur);
        return out;
    }
}
