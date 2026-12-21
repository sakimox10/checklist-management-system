package com.checklist.ai;

import com.checklist.util.Json;

import java.util.*;

/** A call transcript: short pieces of speech, each with its start and end time in seconds. */
public final class Transcript {
    public record Segment(double start, double end, String text) {
        public String getStartText() { return TimeText.format(start); }
        public long getStartSeconds() { return (long) Math.floor(start); }
        public String getText() { return text; }
    }

    private final List<Segment> segments;
    public Transcript(List<Segment> segments) { this.segments = List.copyOf(segments); }
    public List<Segment> getSegments() { return segments; }
    public boolean isEmpty() { return segments.isEmpty(); }
    public double duration() { return segments.isEmpty() ? 0 : segments.get(segments.size() - 1).end(); }

    /** Reads Whisper's JSON: openai-whisper ("segments" with start/end in seconds) or whisper.cpp ("transcription" with offsets in ms). */
    public static Transcript fromWhisperJson(String json) {
        Map<String, Object> root = Json.obj(Json.parse(json));
        List<Segment> out = new ArrayList<>();
        if (root.containsKey("segments")) {
            for (Object o : Json.arr(root.get("segments"))) {
                Map<String, Object> s = Json.obj(o);
                add(out, Json.num(s.get("start")), Json.num(s.get("end")), Json.str(s.get("text")));
            }
        } else if (root.containsKey("transcription")) {
            for (Object o : Json.arr(root.get("transcription"))) {
                Map<String, Object> s = Json.obj(o);
                Map<String, Object> off = Json.obj(s.get("offsets"));
                Double a = Json.num(off.get("from")), b = Json.num(off.get("to"));
                add(out, a == null ? null : a / 1000.0, b == null ? null : b / 1000.0, Json.str(s.get("text")));
            }
        } else {
            throw new IllegalArgumentException("Whisper's output has no segments");
        }
        return new Transcript(out);
    }

    private static void add(List<Segment> out, Double start, Double end, String text) {
        if (text == null) return;
        String t = text.replaceAll("\\s+", " ").trim();
        if (t.isEmpty()) return;
        double s = start == null ? (out.isEmpty() ? 0 : out.get(out.size() - 1).end()) : start;
        double e = end == null || end < s ? s : end;
        out.add(new Segment(s, e, t));
    }

    /** Saved form in client_calls.transcript_json. */
    public String toJson() {
        List<Object> l = new ArrayList<>();
        for (Segment s : segments) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("start", Math.round(s.start() * 100) / 100.0);
            m.put("end", Math.round(s.end() * 100) / 100.0);
            m.put("text", s.text());
            l.add(m);
        }
        return Json.write(Map.of("segments", l));
    }

    public static Transcript fromSaved(String json) {
        if (json == null || json.isBlank()) return new Transcript(List.of());
        try { return fromWhisperJson(json); } catch (RuntimeException e) { return new Transcript(List.of()); }
    }

    /** One line per piece, like "[03:12] We need the GST certificate.", as Llama reads it. */
    public List<String> lines() {
        List<String> l = new ArrayList<>();
        for (Segment s : segments) l.add("[" + TimeText.format(s.start()) + "] " + s.text());
        return l;
    }
}
