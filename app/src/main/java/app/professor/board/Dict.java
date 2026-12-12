package app.professor.board;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** On-device word prediction: built-in Sorani words + words and word-pairs learned from the user. */
public final class Dict {
    private static final int MAX_WORDS = 5000, MAX_BIGRAMS = 5000;

    static final String[] BASE = {
            "و", "لە", "بە", "بۆ", "کە", "ئەم", "ئەو", "ئەمە", "ئەوە", "من", "تۆ", "ئێمە", "ئێوە", "ئەوان",
            "هەموو", "زۆر", "کەم", "باش", "خراپ", "سڵاو", "چۆنی", "چۆنن", "سوپاس", "بەڵێ", "نەخێر", "ئەگەر",
            "بەڵام", "چونکە", "هەروەها", "پاشان", "ئێستا", "دواتر", "ئەمڕۆ", "سبەی", "دوێنێ", "کات", "ڕۆژ",
            "شەو", "بەیانی", "ئێوارە", "هەفتە", "مانگ", "ساڵ", "ماڵ", "ماڵەوە", "خێزان", "دایک", "باوک",
            "برا", "خوشک", "هاوڕێ", "منداڵ", "کوڕ", "کچ", "ژن", "پیاو", "کوردستان", "کورد", "کوردی",
            "هەولێر", "سلێمانی", "دهۆک", "کەرکووک", "هەڵەبجە", "زاخۆ", "ڕانیە", "زمان", "کتێب", "قوتابخانە",
            "زانکۆ", "مامۆستا", "قوتابی", "کار", "پارە", "بازاڕ", "شار", "گوند", "ئاو", "نان", "چا",
            "خواردن", "خواردنەوە", "دەزانم", "نازانم", "دەمەوێت", "نامەوێت", "دەتوانم", "ناتوانم", "دەکەم",
            "ناکەم", "دەچم", "دێم", "هات", "چوو", "بوو", "هەیە", "نییە", "بێت", "بکە", "بڕۆ", "وەرە", "بزانە",
            "بنووسە", "بخوێنە", "ببینە", "گوێ", "چاو", "دەست", "دڵ", "سەر", "خۆشەویست", "خۆشەویستی", "جوان",
            "گەورە", "بچووک", "نوێ", "کۆن", "گەرم", "سارد", "خێرا", "هێواش", "ئاسان", "سەخت", "پێویست",
            "گرنگ", "یەکەم", "دووەم", "یەک", "دوو", "سێ", "چوار", "پێنج", "شەش", "حەوت", "هەشت", "نۆ", "دە",
            "سەد", "هەزار", "چی", "کێ", "کوێ", "کەی", "بۆچی", "چەند", "چۆن", "کامە", "ئایا", "تەنها", "هەر",
            "هیچ", "هەندێک", "زیاتر", "کەمتر", "باشترین", "لەگەڵ", "بەبێ", "لەسەر", "لەژێر", "لەناو",
            "نێوان", "پێش", "دوای", "بەرەو", "هەتا", "ئیتر", "خوا", "ئینشاڵڵا", "ماشاڵڵا", "بەخێربێیت",
            "شەوباش", "بەیانیباش", "ئێوارەباش", "پیرۆزە", "پیرۆزبێت", "نەورۆز", "جەژن", "تەندروستی",
            "نەخۆش", "دکتۆر", "نەخۆشخانە", "ئۆتۆمبێل", "ڕێگا", "مۆبایل", "تەلەفۆن", "ئینتەرنێت", "وێنە",
            "ڤیدیۆ", "نامە", "پەیام", "ژمارە", "ناو", "ناونیشان", "هەواڵ", "حکومەت", "وڵات", "جیهان",
            "خەڵک", "گەل", "مێژوو", "ئازادی", "ئاشتی", "خۆشحاڵ", "دڵخۆش", "ببورە", "تکایە", "فەرموو",
            "باشە", "ئاسایی", "ڕاستە", "هەڵەیە", "کێشە", "چارەسەر", "یارمەتی", "پرسیار", "وەڵام", "بیرۆکە",
            "پڕۆژە", "ئەپ", "کیبۆرد", "بەرنامە", "کۆمپیوتەر", "یاری", "تۆپ", "وەرزش", "مۆسیقا", "گۆرانی",
            "فیلم", "چیرۆک", "شیعر", "هونەر", "ڕەنگ", "سوور", "سەوز", "زەرد", "شین", "ڕەش", "سپی",
            "دەکات", "دەڵێت", "دەبێت", "نابێت", "دەتوانیت", "دەزانیت", "دەتەوێت", "بیر", "ژیان", "مرۆڤ",
            "خۆم", "خۆت", "خۆی", "ئێوە", "پێم", "پێت", "پێی", "لێرە", "لەوێ", "ئێرە", "ئەوێ", "ئەوەی",
            "ئەمەی", "بەیەکەوە", "هەمیشە", "هەرگیز", "جارێک", "جاران", "زووتر", "درەنگ", "زوو", "ئامادە",
            "Kurdistan", "Kurdî", "spas", "silav", "baş", "erê", "na", "çawa", "çi", "kî", "ez", "tu", "em", "hûn"
    };

    private final SharedPreferences sp;
    private final Context ctx;
    private final HashMap<String, Integer> freq = new HashMap<>();
    private final HashMap<String, Integer> bi = new HashMap<>();
    private final HashSet<String> base = new HashSet<>(Arrays.asList(BASE));
    private int gen;
    private boolean dirty;

    public Dict(Context c) {
        ctx = c.getApplicationContext();
        sp = ctx.getSharedPreferences("pb_dict", Context.MODE_PRIVATE);
        gen = Prefs.i(ctx, Prefs.DICT_GEN, 0);
        parse(sp.getString("w", ""), freq);
        parse(sp.getString("b", ""), bi);
    }

    private static void parse(String s, Map<String, Integer> m) {
        if (s == null || s.isEmpty()) return;
        for (String line : s.split("\n")) {
            int t = line.lastIndexOf('\t');
            if (t <= 0) continue;
            try {
                m.put(line.substring(0, t), Integer.parseInt(line.substring(t + 1)));
            } catch (NumberFormatException ignored) {
            }
        }
    }

    private static String ser(Map<String, Integer> m, int max) {
        List<Map.Entry<String, Integer>> l = new ArrayList<>(m.entrySet());
        if (l.size() > max) {
            l.sort((a, b) -> b.getValue() - a.getValue());
            l = l.subList(0, max);
        }
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, Integer> e : l) b.append(e.getKey()).append('\t').append(e.getValue()).append('\n');
        return b.toString();
    }

    /** If the dictionary was cleared from settings, drop what is in memory. */
    public void syncGeneration() {
        int g = Prefs.i(ctx, Prefs.DICT_GEN, 0);
        if (g != gen) {
            gen = g;
            freq.clear();
            bi.clear();
            dirty = false;
        }
    }

    public void save() {
        syncGeneration();
        if (!dirty) return;
        sp.edit().putString("w", ser(freq, MAX_WORDS)).putString("b", ser(bi, MAX_BIGRAMS)).apply();
        dirty = false;
    }

    public static void clearAll(Context c) {
        c.getSharedPreferences("pb_dict", Context.MODE_PRIVATE).edit().clear().apply();
        Prefs.put(c, Prefs.DICT_GEN, Prefs.i(c, Prefs.DICT_GEN, 0) + 1);
    }

    public static int learnedCount(Context c) {
        String s = c.getSharedPreferences("pb_dict", Context.MODE_PRIVATE).getString("w", "");
        if (s == null || s.isEmpty()) return 0;
        return s.split("\n").length;
    }

    private static String key(String w) {
        return w.toLowerCase(Locale.ROOT);
    }

    private static boolean hasLetter(String s) {
        for (int i = 0; i < s.length(); i++) if (Character.isLetter(s.charAt(i))) return true;
        return false;
    }

    public void learn(String word, String prev) {
        if (word == null) return;
        word = word.trim();
        if (word.length() < 2 || word.length() > 40 || !hasLetter(word)) return;
        String k = key(word);
        Integer f = freq.get(k);
        freq.put(k, f == null ? 1 : f + 1);
        if (prev != null && !prev.isEmpty()) {
            String bk = key(prev) + " " + k;
            Integer v = bi.get(bk);
            bi.put(bk, v == null ? 1 : v + 1);
        }
        dirty = true;
    }

    private int get(Map<String, Integer> m, String k) {
        Integer v = m.get(k);
        return v == null ? 0 : v;
    }

    public List<String> suggest(String prefix, String prev, int max) {
        String p = key(prefix);
        String pl = Kurdish.normalizeLoose(p);
        String pv = prev == null ? "" : key(prev);
        HashMap<String, Integer> score = new HashMap<>();
        if (p.isEmpty()) {
            if (pv.isEmpty()) return new ArrayList<>();
            String pre = pv + " ";
            for (Map.Entry<String, Integer> e : bi.entrySet()) {
                if (e.getKey().startsWith(pre)) score.put(e.getKey().substring(pre.length()), e.getValue());
            }
        } else {
            consider(p, pl, pv, freq.keySet(), score);
            consider(p, pl, pv, base, score);
        }
        List<Map.Entry<String, Integer>> l = new ArrayList<>(score.entrySet());
        l.sort((a, b) -> b.getValue() - a.getValue());
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, Integer> e : l) {
            if (out.size() >= max) break;
            out.add(e.getKey());
        }
        return out;
    }

    private void consider(String p, String pl, String pv, Collection<String> words, HashMap<String, Integer> score) {
        for (String w0 : words) {
            String w = key(w0);
            if (w.equals(p) || score.containsKey(w)) continue;
            int s;
            if (w.startsWith(p)) {
                s = 10;
            } else {
                String wl = Kurdish.normalizeLoose(w);
                if (wl.equals(pl)) s = 60;                       // spelling fix: سلاو → سڵاو
                else if (pl.length() >= 2 && wl.startsWith(pl)) s = 6;
                else continue;
            }
            s += Math.min(get(freq, w), 50) * 4;
            if (base.contains(w0)) s += 3;
            if (!pv.isEmpty()) s += Math.min(get(bi, pv + " " + w), 20) * 15;
            s -= Math.max(0, w.length() - p.length() - 6);
            score.put(w, s);
        }
    }
}
