package app.professor.board;

import android.content.Context;
import android.content.SharedPreferences;

public final class Prefs {
    public static final String NAME = "pb_prefs";

    public static final String THEME = "theme";
    public static final String KEY_H = "key_h";
    public static final String NUM_ROW = "num_row";
    public static final String VIBRATE = "vibrate";
    public static final String VIB_MS = "vib_ms";
    public static final String SOUND = "sound";
    public static final String PREVIEW = "preview";
    public static final String HINTS = "hints";
    public static final String LANG_SO = "lang_so";
    public static final String LANG_KU = "lang_ku";
    public static final String LANG_EN = "lang_en";
    public static final String LANG_AR = "lang_ar";
    public static final String LAST_LANG = "last_lang";
    public static final String AUTO_R = "auto_r";
    public static final String AUTO_CAP = "auto_cap";
    public static final String DOUBLE_SPACE = "double_space";
    public static final String SUGGEST = "suggest";
    public static final String LEARN = "learn";
    public static final String KU_DIGITS = "ku_digits";
    public static final String SHORTCUTS_ON = "shortcuts_on";
    public static final String SHORTCUTS = "shortcuts";
    public static final String CLIP_ON = "clip_on";
    public static final String ONE_HAND = "one_hand";
    public static final String TRANSLIT = "translit";
    public static final String RECENT_EMOJI = "recent_emoji";
    public static final String DICT_GEN = "dict_gen";
    public static final String SMART_LANG = "smart_lang";
    public static final String KEY_SCALE = "key_scale";
    public static final String BG_VER = "bg_ver";
    public static final String KEY_FONT = "key_font";
    public static final String KEY_SHAPE = "key_shape";
    public static final String LABEL_SIZE = "label_size";
    public static final String STYLE_NORMAL = "style_normal";
    public static final String MY_PHRASES = "my_phrases";
    public static final String LABEL_WEIGHT = "label_weight";
    public static final String KEY_GAP = "key_gap";
    public static final String SO_CLASSIC = "so_classic";
    public static final String LAYOUT_CHOSEN = "layout_chosen";
    public static final String SO_LAYOUT = "so_layout";

    /** Sorani arrangement: pro, classic, alpha or persian. */
    public static String soLayout(Context c) {
        String v = s(c, SO_LAYOUT, null);
        if (v != null) return v;
        return b(c, SO_CLASSIC, false) ? "classic" : "pro";
    }
    public static final String SWAPS = "swaps_";
    public static final String USE_SWAPS = "use_swaps";

    public static final String DEFAULT_SHORTCUTS =
            "سچ\tسڵاو، چۆنی؟\n" +
            "سپ\tزۆر سوپاس بۆ هەمووتان\n" +
            "بخ\tبەخێربێیت\n" +
            "brb\tbe right back\n";

    private Prefs() {}

    public static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static boolean b(Context c, String k, boolean def) { return sp(c).getBoolean(k, def); }
    public static int i(Context c, String k, int def) { return sp(c).getInt(k, def); }
    public static String s(Context c, String k, String def) { return sp(c).getString(k, def); }

    public static void put(Context c, String k, boolean v) { sp(c).edit().putBoolean(k, v).apply(); }
    public static void put(Context c, String k, int v) { sp(c).edit().putInt(k, v).apply(); }
    public static void put(Context c, String k, String v) { sp(c).edit().putString(k, v).apply(); }
}
