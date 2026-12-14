package app.professor.board;

import android.content.Context;

/** The user's own details, saved once and inserted with one tap. Stored only on the phone. */
public final class MyInfo {
    private MyInfo() {}

    public static final String[] KEYS = {"me_name", "me_phone", "me_phone2", "me_email", "me_address", "me_insta",
            "me_telegram", "me_facebook", "me_web", "me_note"};
    public static final String[] NAMES = {"ناوم", "ژمارەی مۆبایل", "ژمارەی دووەم", "ئیمەیڵ", "ناونیشان", "ئینستاگرام",
            "تەلەگرام", "فەیسبووک", "ماڵپەڕ", "تێبینیی خۆم"};
    public static final String[] ICONS = {"edit", "chat", "chat", "send", "globe", "palette", "send", "chat", "globe", "edit"};

    public static boolean isEmpty(Context c) {
        for (String k : KEYS) if (!Prefs.s(c, k, "").trim().isEmpty()) return false;
        return true;
    }
}
