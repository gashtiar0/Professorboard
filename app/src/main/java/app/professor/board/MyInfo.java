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

    /** Contact card (vCard) for a QR code, or null when nothing is filled in. */
    public static String vcard(Context c) {
        if (isEmpty(c)) return null;
        StringBuilder b = new StringBuilder("BEGIN:VCARD\nVERSION:3.0\n");
        String name = Prefs.s(c, "me_name", "").trim();
        b.append("FN:").append(name.isEmpty() ? "-" : name).append("\n");
        String[][] f = {{"me_phone", "TEL;TYPE=CELL:"}, {"me_phone2", "TEL:"}, {"me_email", "EMAIL:"},
                {"me_address", "ADR:;;"}, {"me_web", "URL:"}, {"me_insta", "X-SOCIALPROFILE;TYPE=instagram:"},
                {"me_telegram", "X-SOCIALPROFILE;TYPE=telegram:"}, {"me_facebook", "X-SOCIALPROFILE;TYPE=facebook:"},
                {"me_note", "NOTE:"}};
        for (String[] x : f) {
            String v = Prefs.s(c, x[0], "").trim().replace("\n", " ");
            if (!v.isEmpty()) b.append(x[1]).append(v).append("\n");
        }
        return b.append("END:VCARD").toString();
    }

    public static boolean isEmpty(Context c) {
        for (String k : KEYS) if (!Prefs.s(c, k, "").trim().isEmpty()) return false;
        return true;
    }
}
