package app.professor.board;

import android.content.Context;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/** Offline Chinese pinyin input: letters in, Chinese words and characters out. */
public final class Pinyin {
    public static final class Cand {
        public final String text;
        public final int consume;   // how many typed letters this candidate uses

        Cand(String t, int c) {
            text = t;
            consume = c;
        }
    }

    private final Map<String, String> syllables = new HashMap<>();
    private final Map<String, List<String>> words = new HashMap<>();
    private final List<String> wordKeys = new ArrayList<>();
    private int maxSyl = 6;
    private boolean loaded;

    public void load(Context c) {
        if (loaded) return;
        loaded = true;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open("zh.txt"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                String[] f = line.split("\t");
                if (f.length < 3) continue;
                if ("C".equals(f[0])) {
                    syllables.put(f[1], f[2]);
                    maxSyl = Math.max(maxSyl, f[1].length());
                } else {
                    List<String> l = words.get(f[1]);
                    if (l == null) {
                        l = new ArrayList<>();
                        words.put(f[1], l);
                        wordKeys.add(f[1]);
                    }
                    l.add(f[2]);
                }
            }
        } catch (Exception ignored) {
        }
    }

    /** Longest valid syllable at the start of s (0 if none). */
    private int firstSyllable(String s) {
        for (int n = Math.min(maxSyl, s.length()); n > 0; n--) {
            if (syllables.containsKey(s.substring(0, n))) return n;
        }
        return 0;
    }

    public List<Cand> candidates(String buf, int max) {
        List<Cand> out = new ArrayList<>();
        if (buf.isEmpty()) return out;
        LinkedHashSet<String> seen = new LinkedHashSet<>();
        // 1. whole-buffer words, then words that the buffer is a start of
        List<String> exact = words.get(buf);
        if (exact != null) for (String w : exact) if (seen.add(w)) out.add(new Cand(w, buf.length()));
        int s0 = firstSyllable(buf);
        boolean charsFirst = s0 == buf.length() || buf.length() <= 2;
        if (charsFirst) addChars(buf, s0, out, seen, 30);
        if (buf.length() >= 2) {
            int added = 0;
            for (String k : wordKeys) {
                if (added >= 12) break;
                if (k.length() > buf.length() && k.startsWith(buf)) {
                    for (String w : words.get(k)) {
                        if (seen.add(w)) {
                            out.add(new Cand(w, buf.length()));
                            added++;
                        }
                    }
                }
            }
        }
        // 2. words for the longest typed prefix (e.g. "nihaoma" → 你好)
        for (int n = buf.length() - 1; n >= 2 && out.size() < 6; n--) {
            List<String> ws = words.get(buf.substring(0, n));
            if (ws != null) for (String w : ws) if (seen.add(w)) out.add(new Cand(w, n));
        }
        // 3. single characters for the first syllable (or for any syllable starting with it)
        addChars(buf, s0, out, seen, max);
        while (out.size() > max) out.remove(out.size() - 1);
        return out;
    }

    private void addChars(String buf, int s, List<Cand> out, LinkedHashSet<String> seen, int max) {
        if (s > 0) {
            String chars = syllables.get(buf.substring(0, s));
            int i = 0;
            while (i < chars.length() && out.size() < max) {
                int cp = chars.codePointAt(i);
                String ch = new String(Character.toChars(cp));
                if (seen.add(ch)) out.add(new Cand(ch, s));
                i += Character.charCount(cp);
            }
        } else {
            for (Map.Entry<String, String> e : syllables.entrySet()) {
                if (!e.getKey().startsWith(buf)) continue;
                String chars = e.getValue();
                int i = 0, taken = 0;
                while (i < chars.length() && taken < 3) {
                    int cp = chars.codePointAt(i);
                    String ch = new String(Character.toChars(cp));
                    if (seen.add(ch)) {
                        out.add(new Cand(ch, buf.length()));
                        taken++;
                    }
                    i += Character.charCount(cp);
                }
                if (out.size() >= max) break;
            }
        }
    }

    public static String punct(char c) {
        switch (c) {
            case ',': return "，";
            case '.': return "。";
            case '?': return "？";
            case '!': return "！";
            case ':': return "：";
            case ';': return "；";
            default: return null;
        }
    }
}
