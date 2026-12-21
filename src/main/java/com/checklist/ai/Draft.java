package com.checklist.ai;

import java.util.ArrayList;
import java.util.List;

/** A requirements draft: a short summary and four lists. Each list line may end with a call time like [03:12]. */
public class Draft {
    public String summary = "";
    public final List<String> requirements = new ArrayList<>();
    public final List<String> documents = new ArrayList<>();
    public final List<String> dates = new ArrayList<>();
    public final List<String> questions = new ArrayList<>();

    public static String lines(List<String> l) { return String.join("\n", l); }
}
