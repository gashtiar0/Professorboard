package app.professor.board;

import android.content.Context;
import android.graphics.Typeface;

import java.util.HashMap;
import java.util.Map;

/** Fonts for the key labels. All of them include every Kurdish letter. */
public final class Fonts {
    private Fonts() {}

    public static final String[] IDS = {"vazir", "naskh", "kufi", "sans", "amiri", "reem", "sheh", "nastaliq", "system"};
    public static final String[] NAMES = {"وەزیرمەتن", "نەسخ", "کوفی", "نۆتۆ سانس", "ئەمیری", "ڕیم کوفی", "شەهرەزاد", "نەستەعلیق", "فۆنتی مۆبایل"};
    private static final String[] FILES = {"Vazirmatn.ttf", "NotoNaskh.ttf", "NotoKufi.ttf", "NotoSans.ttf",
            "Amiri.ttf", "ReemKufi.ttf", "Scheherazade.ttf", "NotoNastaliq.ttf", null};

    private static final Map<String, Typeface> CACHE = new HashMap<>();

    public static Typeface get(Context c, String id) {
        if (id == null) id = "vazir";
        Typeface t = CACHE.get(id);
        if (t != null) return t;
        String file = null;
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) file = FILES[i];
        if (file == null) {
            t = Typeface.DEFAULT;
        } else {
            try {
                t = Typeface.createFromAsset(c.getAssets(), "fonts/" + file);
            } catch (Exception e) {
                t = Typeface.DEFAULT;
            }
        }
        CACHE.put(id, t);
        return t;
    }
}
