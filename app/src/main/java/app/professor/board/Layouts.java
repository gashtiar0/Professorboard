package app.professor.board;

import android.graphics.RectF;

import java.util.ArrayList;
import java.util.List;

/**
 * Keyboard layouts. Each row is a space separated list of keys.
 * A key is: main[¦alternates][§width]   e.g.  "ر¦ڕ"  or  "{space}§4"
 * Every code point after ¦ is one long-press alternate.
 */
public final class Layouts {
    public static final int SHIFT = -1, DEL = -2, ENTER = -3, SPACE = -4, SYM = -5, ABC = -6,
            LANG = -7, EMOJI = -8, SYM2 = -9, PAD = -10;

    public static final class Key {
        public String label = "";
        public String text = "";
        public int code = 0;
        public String[] alts = new String[0];
        public float w = 1f;
        public String hintIcon = null;
        /** Key belongs to a number row (some themes colour it differently). */
        public boolean num;
        public final RectF r = new RectF();
    }

    public static final class KbLayout {
        public final String id;
        public final List<List<Key>> rows = new ArrayList<>();
        public boolean latin;
        public String spaceName = "";
        public String symLabel = "?123";
        public String abcLabel = "ABC";
        public String lang = "";
        public String bottom = "";

        KbLayout(String id) { this.id = id; }
    }

    // ───────────── Sorani (Kurdish phonetic arrangement) ─────────────
    private static final String[] SO = {
            "ق و¦ۆؤ ە¦هةھ ر¦ڕ ت¦ط ی¦يى ێ¦ي ئ¦ءأإع ۆ¦ؤ پ¦ث ع¦غ",
            "ا¦آأإ س¦صث ش¦# د¦ذ ف¦ڤ گ¦غ ه¦ھحە ژ¦= ک¦ك ل¦ڵ ڵ¦ل",
            "{shift}§1.2 ز¦ضظذ خ¦غ ج¦& چ¦* ڤ¦! ب¦( ن¦) م¦/ ح¦ه ڕ¦ر {del}§1.2",
            "{sym}§1.5 ،¦,؛:«»\"- {lang} {space}§4.2 .¦؟!…:- {enter}§1.5"
    };

    // Sorani, classic arrangement: number row + 10 / 9 / 8 letters, missing letters on long-press
    private static final String[] SO_CLASSIC = {
            "1 2 3 4 5 6 7 8 9 0",
            "ق و¦ۆؤ ە¦ه ر¦ڕ ت¦ط ی¦ێي ێ¦ی ئ¦ءع ۆ¦ؤ پ¦ث",
            "{pad}§0.5 ا¦عآأ س¦شص د¦ذ ف¦ڤ گ¦غ ه¦حە ژ ک¦ك ل¦ڵ {pad}§0.5",
            "{pad}§0.7 ز¦ضظ خ¦غ ج چ ڤ¦ف ب¦پ ن¦ڕ م¦ڵ {del}§1.3",
            "{sym}§1.3 {lang} ،¦,؛:«»\"- {space}§4.4 .¦؟!…:- {enter}§1.3"
    };

    // Sorani, standard phone arrangement: 10 / 9 / 7 letters, the rest on long-press
    private static final String[] SO_STANDARD = {
            "ق و¦ۆ ە¦ة ر¦ڕ ت¦ط ی¦ێي ئ¦ءێ ح¦ع ۆ¦ؤ پ¦ث",
            "{pad}§0.5 ا¦أآإ س¦شص د¦ذ ف¦ڤ گ¦غ ه¦ھە ژ ک¦ك ل¦ڵ {pad}§0.5",
            "{shift}§1.5 ز¦ذضظ خ¦غ ج¦چ ڤ¦ف ب¦پ ن¦ڕ م¦ڵ {del}§1.5",
            "{sym}§1.5 {comma} {lang} {space}§4.2 .¦؟!…:- {enter}§1.5"
    };

    // Sorani in alphabetical order
    private static final String[] SO_ALPHA = {
            "ئ¦ءأ ا¦آ ب پ ت¦ط ج چ ح خ د¦ذ ر¦ڕ ڕ",
            "ز¦ضظ ژ س¦صث ش ع غ ف ڤ ق ک¦ك گ ل¦ڵ",
            "{shift}§1.2 ڵ م ن و¦ؤ ۆ ه¦ھ ە¦ة ی¦يى ێ {del}§1.2",
            "{sym}§1.5 ،¦,؛:«»\"- {lang} {space}§4.2 .¦؟!…:- {enter}§1.5"
    };

    // Sorani on Persian/Arabic key positions
    private static final String[] SO_PERSIAN = {
            "ق ف¦ڤ غ ع ه¦ھ خ ح ج چ ێ ۆ¦ؤ",
            "ش س¦صث ی¦يى ب ل¦ڵ ا¦آأ ت¦ط ن م ک¦ك گ",
            "{shift}§1.2 ڤ ز¦ضظذ ڕ ر ژ د پ و ە¦ة ڵ ئ¦ء {del}§1.2",
            "{sym}§1.5 ،¦,؛:«»\"- {lang} {space}§4.2 .¦؟!…:- {enter}§1.5"
    };

    // Arabic diacritics and extra letters (Sorani / Arabic shift layer)
    private static final String[] MARKS = {
            "ً ٌ ٍ َ ُ ِ ّ ْ ٰ « »",
            "ص ض ط ظ ث ذ ء أ إ آ ة",
            "{shift}§1.2 ؤ ي ك ى ھ غ ـ {zwnj}§1.3 {del}§1.2"
    };

    // ───────────── Kurmanji / Kurdish Latin ─────────────
    private static final String[] KU = {
            "q w e¦êéèë r¦ř t y u¦ûüú i¦îíï o¦öóô p û",
            "a¦@âáàä s¦#şß d¦& f¦* g¦-ğ h¦+ḧ j¦= k¦( l¦)ł ş¦\" ê¦'",
            "{shift}§1.2 z¦_ x¦$ẍ c¦ç ç¦: v¦; b¦! n¦? m¦/ î¦' {del}§1.2",
            "{sym}§1.5 ,¦;:'\"- {lang} {space}§4.2 .¦?!…:- {enter}§1.5"
    };

    // ───────────── English ─────────────
    private static final String[] EN = {
            "q w e¦éèêë r t y u¦úüûù i¦íïîì o¦óöôò p",
            "a¦@áàâäã s¦#ß d¦& f¦* g¦- h¦+ j¦= k¦( l¦)",
            "{shift}§1.5 z¦_ x¦$ c¦\"çć v¦' b¦: n¦;ñ m¦/ {del}§1.5",
            "{sym}§1.5 ,¦;:'\"- {lang} {space}§4.2 .¦?!…:- {enter}§1.5"
    };

    // ───────────── Arabic ─────────────
    private static final String[] AR = {
            "ض ص ث ق ف غ ع ه¦ة خ ح ج",
            "ش س ي¦ى ب ل ا¦أإآ ت ن م ك¦گ ط",
            "{shift}§1.2 ذ ء¦ئ ؤ ر ى ة و ز ظ د {del}§1.2",
            "{sym}§1.5 ،¦,؛:«» {lang} {space}§4.2 .¦؟!…: {enter}§1.5"
    };

    private static final String LATIN_BOTTOM = "{sym}§1.5 ,¦;:'\"- {lang} {space}§4.2 .¦?!…:- {enter}§1.5";

    // ───────────── Persian ─────────────
    private static final String[] FA = {
            "ض ص ث ق ف غ ع ه¦ةۀ خ ح ج",
            "ش س ی¦يئ ب ل ا¦آأ ت ن م ک¦ك گ",
            "{shift}§1.1 ظ ط ز ژ ر ذ د پ و¦ؤ چ {del}§1.1",
            "{sym}§1.5 ،¦,؛:«» {lang} {space}§4.2 .¦؟!…: {enter}§1.5"
    };

    // ───────────── Turkish (Q) ─────────────
    private static final String[] TR = {
            "q w e r t y u i¦ı o p ğ ü",
            "a¦@â s¦# d¦& f¦* g¦- h¦+ j¦= k¦( l¦) ş i",
            "{shift}§1.2 z¦_ x¦$ c¦\" v¦' b¦: n¦; m¦/ ö ç {del}§1.2",
            LATIN_BOTTOM
    };

    // ───────────── German (QWERTZ) ─────────────
    private static final String[] DE = {
            "q w e¦é r t z u¦ü i o¦ö p ü",
            "a¦@ä s¦#ß d¦& f¦* g¦- h¦+ j¦= k¦( l¦) ö ä",
            "{shift}§1.3 y¦_ x¦$ c¦\" v¦' b¦: n¦; m¦/ ß {del}§1.3",
            LATIN_BOTTOM
    };

    // ───────────── French (AZERTY) ─────────────
    private static final String[] FR = {
            "a¦àâæ z e¦éèêë r t y u¦ùûü i¦îï o¦ôœ p",
            "q¦@ s¦# d¦& f¦* g¦- h¦+ j¦= k¦( l¦) m",
            "{shift}§1.5 w¦_ x¦$ c¦ç v¦' b¦: n¦; '¦\"«» {del}§1.5",
            LATIN_BOTTOM
    };

    // ───────────── Spanish ─────────────
    private static final String[] ES = {
            "q w e¦é r t y u¦úü i¦í o¦ó p",
            "a¦@á s¦# d¦& f¦* g¦- h¦+ j¦= k¦( l¦) ñ",
            "{shift}§1.5 z¦_ x¦$ c¦\"ç v¦' b¦: n¦; m¦/ {del}§1.5",
            "{sym}§1.5 ,¦;:¿¡'\"- {lang} {space}§4.2 .¦?!¿¡…:- {enter}§1.5"
    };

    // ───────────── Swedish ─────────────
    private static final String[] SV = {
            "q w e¦é r t y u i o p å",
            "a¦@ s¦# d¦& f¦* g¦- h¦+ j¦= k¦( l¦) ö ä",
            "{shift}§1.5 z¦_ x¦$ c¦\" v¦' b¦: n¦; m¦/ {del}§1.5",
            LATIN_BOTTOM
    };

    // ───────────── Russian ─────────────
    private static final String[] RU = {
            "й ц у к е¦ё н г ш щ з х",
            "ф ы в а п р о л д ж э",
            "{shift}§1.2 я ч с м и т ь¦ъ б ю {del}§1.2",
            LATIN_BOTTOM
    };

    // ───────────── Chinese (pinyin on QWERTY) ─────────────
    private static final String[] ZH = {
            "q w e r t y u i o p",
            "a¦@ s¦# d¦& f¦* g¦- h¦+ j¦= k¦( l¦)",
            "{shift}§1.5 z¦_ x¦$ c¦\" v¦ü b¦: n¦; m¦/ {del}§1.5",
            "{sym}§1.5 ，¦,、；：“” {lang} {space}§4.2 。¦.？！…：“” {enter}§1.5"
    };

    private static final String[] IT = {
            "q w e¦èé r t y u¦ùú i¦ìí o¦òó p",
            "a¦@à s¦# d¦& f¦* g¦- h¦+ j¦= k¦( l¦)",
            "{shift}§1.5 z¦_ x¦$ c¦\" v¦' b¦: n¦; m¦/ {del}§1.5",
            LATIN_BOTTOM
    };

    private static final String[] PT = {
            "q w e¦éê r t y u¦úü i¦í o¦óôõ p",
            "a¦@áàâã s¦# d¦& f¦* g¦- h¦+ j¦= k¦( l¦) ç",
            "{shift}§1.5 z¦_ x¦$ c¦\"ç v¦' b¦: n¦; m¦/ {del}§1.5",
            LATIN_BOTTOM
    };

    private static final String[] NL = {
            "q w e¦éëè r t y¦ĳ u¦üú i¦ïí o¦öó p",
            "a¦@áä s¦# d¦& f¦* g¦- h¦+ j¦= k¦( l¦)",
            "{shift}§1.5 z¦_ x¦$ c¦\" v¦' b¦: n¦; m¦/ {del}§1.5",
            LATIN_BOTTOM
    };

    private static final String[] EL = {
            "; ς ε¦έ ρ τ υ¦ύϋ θ ι¦ίϊ ο¦ό π",
            "α¦ά σ δ φ γ η¦ή ξ κ λ",
            "{shift}§1.5 ζ χ ψ ω¦ώ β ν μ {del}§1.5",
            LATIN_BOTTOM
    };

    private static final String[] UR = {
            "ق و¦ؤ ع ر¦ڑ ت¦ٹ ے¦ۓ ء¦ئ ی ہ¦ۃھ پ",
            "ا¦آأ س¦صث د¦ڈذ ف گ¦غ ح¦ھ ج¦چ ک ل",
            "{shift}§1.2 ز¦ذضظژ ش چ ط ب ن¦ں م ٹ ڈ ڑ {del}§1.2",
            "{sym}§1.5 ،¦,؛: {lang} {space}§4.2 ۔¦.؟!… {enter}§1.5"
    };

    private static final String[] SYM_LATIN = {
            "1 2 3 4 5 6 7 8 9 0",
            "@ # $¦€£¥¢₹ _ &¦¶ -¦–— +¦± (¦<[{ )¦>]} /¦\\",
            "{sym2}§1.4 *¦★†‡ \"¦“”«» '¦‘’‹› :¦؛ ;¦؛ !¦¡ ?¦¿؟ {del}§1.4",
            "{abc}§1.5 ,¦، {lang} {space}§4.2 .¦… {enter}§1.5"
    };

    private static final String[] SYM_KU = {
            "1 2 3 4 5 6 7 8 9 0",
            "@ # $¦€£¥¢₹ ٪¦%‰ & -¦–—_ +¦± (¦<[{ )¦>]} /¦\\÷",
            "{sym2}§1.4 *¦★†‡ «¦\"“” »¦'‘’ :¦: ؛¦; !¦¡ ؟¦?¿ {del}§1.4",
            "{abc}§1.5 ،¦, {lang} {space}§4.2 .¦… {enter}§1.5"
    };

    private static final String[] SYM_PAGE2 = {
            "~ ` | • √ π ÷ × ¶ ∆",
            "£ ¢ € ¥ ^ °¦′″ = { } \\",
            "« » ٪¦%‰ … – — ∞ ≠ ≈ ☀",
            "{sym}§1.4 © ® ™ ✓¦✔✗ [ ] < > {del}§1.4",
            "{abc}§1.5 ،¦, {lang} {space}§4.2 .¦… {enter}§1.5"
    };

    private static final String[] NUMPAD = {
            "1 2 3 -¦+*#",
            "4 5 6 ,¦.",
            "7 8 9 {del}",
            "{abc} 0 .¦,+*/#() {enter}"
    };

    private Layouts() {}

    /** Every language, in settings order. */
    public static final String[] ALL = {"so", "ku", "en", "ar", "fa", "tr", "zh", "de", "fr", "es", "it", "pt", "nl", "sv", "ru", "el", "ur"};

    public static boolean isLatin(String lang) {
        return "ku".equals(lang) || "en".equals(lang) || "tr".equals(lang) || "de".equals(lang)
                || "fr".equals(lang) || "es".equals(lang) || "sv".equals(lang)
                || "it".equals(lang) || "pt".equals(lang) || "nl".equals(lang);
    }

    public static boolean defaultOn(String lang) {
        return "so".equals(lang) || "ku".equals(lang) || "en".equals(lang);
    }

    public static String langShort(String lang) {
        switch (lang) {
            case "so": return "کوردی · سۆرانی";
            case "ku": return "Kurdî · Kurmancî";
            case "ar": return "العربية";
            case "fa": return "فارسی";
            case "tr": return "Türkçe";
            case "de": return "Deutsch";
            case "fr": return "Français";
            case "es": return "Español";
            case "sv": return "Svenska";
            case "ru": return "Русский";
            case "zh": return "中文 · 拼音";
            case "it": return "Italiano";
            case "pt": return "Português";
            case "nl": return "Nederlands";
            case "el": return "Ελληνικά";
            case "ur": return "اردو";
            default: return "English";
        }
    }

    /** Upper-case that respects Turkish i/İ and ı/I. */
    public static String upper(String lang, String s) {
        if ("tr".equals(lang)) return s.toUpperCase(new java.util.Locale("tr"));
        return s.toUpperCase(java.util.Locale.ROOT);
    }

    public static KbLayout forLang(String lang, boolean numRow, boolean kuDigits) {
        return forLang(lang, numRow, kuDigits, false);
    }

    public static KbLayout forLang(String lang, boolean numRow, boolean kuDigits, boolean classic) {
        return forLang(lang, numRow, kuDigits, classic ? "classic" : "pro");
    }

    public static KbLayout forLang(String lang, boolean numRow, boolean kuDigits, String soLayout) {
        boolean classic = "classic".equals(soLayout);
        KbLayout L = new KbLayout(lang);
        L.lang = lang;
        String[] rows;
        switch (lang) {
            case "so":
                rows = SO; L.latin = false; L.spaceName = "کوردی · سۆرانی"; L.symLabel = "١٢٣"; L.abcLabel = "ئ ب";
                break;
            case "ku":
                rows = KU; L.latin = true; L.spaceName = "Kurdî · Kurmancî"; L.symLabel = "?123"; L.abcLabel = "ABC";
                break;
            case "ar":
                rows = AR; L.latin = false; L.spaceName = "العربية"; L.symLabel = "١٢٣"; L.abcLabel = "أ ب";
                break;
            case "fa":
                rows = FA; L.latin = false; L.spaceName = "فارسی"; L.symLabel = "۱۲۳"; L.abcLabel = "ا ب";
                break;
            case "tr": rows = TR; L.latin = true; L.spaceName = "Türkçe"; break;
            case "de": rows = DE; L.latin = true; L.spaceName = "Deutsch"; break;
            case "fr": rows = FR; L.latin = true; L.spaceName = "Français"; break;
            case "es": rows = ES; L.latin = true; L.spaceName = "Español"; break;
            case "sv": rows = SV; L.latin = true; L.spaceName = "Svenska"; break;
            case "ru": rows = RU; L.latin = true; L.spaceName = "Русский"; L.abcLabel = "АБВ"; break;
            case "zh": rows = ZH; L.latin = true; L.spaceName = "中文 · 拼音"; L.abcLabel = "拼音"; break;
            case "it": rows = IT; L.latin = true; L.spaceName = "Italiano"; break;
            case "pt": rows = PT; L.latin = true; L.spaceName = "Português"; break;
            case "nl": rows = NL; L.latin = true; L.spaceName = "Nederlands"; break;
            case "el": rows = EL; L.latin = true; L.spaceName = "Ελληνικά"; L.abcLabel = "ΑΒΓ"; break;
            case "ur": rows = UR; L.latin = false; L.spaceName = "اردو"; L.symLabel = "١٢٣"; L.abcLabel = "ا ب"; break;
            default:
                rows = EN; L.latin = true; L.spaceName = "English"; L.symLabel = "?123"; L.abcLabel = "ABC";
                break;
        }
        if (classic && "so".equals(lang)) {
            rows = SO_CLASSIC;
            numRow = false;
            L.symLabel = "!#١";
        } else if ("standard".equals(soLayout) && "so".equals(lang)) {
            rows = SO_STANDARD;
        } else if ("alpha".equals(soLayout) && "so".equals(lang)) {
            rows = SO_ALPHA;
        } else if ("persian".equals(soLayout) && "so".equals(lang)) {
            rows = SO_PERSIAN;
        }
        L.bottom = rows[rows.length - 1];
        boolean kd = kuDigits && !L.latin;
        if (numRow) L.rows.add(row("1 2 3 4 5 6 7 8 9 0", kd, false));
        boolean hasDigitRow = rows[0].startsWith("1 2 3");
        for (int i = 0; i < rows.length; i++) L.rows.add(row(rows[i], kd, !numRow && !hasDigitRow && i == 0));
        if (numRow || hasDigitRow) for (Key k : L.rows.get(0)) k.num = true;
        fixLabels(L, L);
        if (!L.latin) {
            for (List<Key> r : L.rows) for (Key k : r) if (k.code == SHIFT) k.label = "◌َ";
        }
        return L;
    }

    /** Shift layer for Arabic-script layouts: diacritics and extra Arabic letters. */
    public static KbLayout marks(KbLayout base, boolean kuDigits) {
        KbLayout L = new KbLayout("marks");
        L.lang = base.lang;
        L.latin = false;
        L.spaceName = base.spaceName;
        for (String r : MARKS) L.rows.add(row(r, kuDigits, false));
        // same bottom row as the base layout
        L.rows.add(row(base.bottom, kuDigits, false));
        fixLabels(L, base);
        for (List<Key> r : L.rows) for (Key k : r) if (k.code == SHIFT) k.label = base.abcLabel;
        return L;
    }

    public static KbLayout symbols(KbLayout base, boolean kuDigits, int page) {
        KbLayout L = new KbLayout(page == 2 ? "sym2" : "sym");
        L.lang = base.lang;
        L.latin = false;
        L.spaceName = base.spaceName;
        boolean kurdish = !base.latin;
        String[] rows = page == 2 ? SYM_PAGE2 : (kurdish ? SYM_KU : SYM_LATIN);
        for (String r : rows) L.rows.add(row(r, kuDigits && kurdish, false));
        fixLabels(L, base);
        return L;
    }

    public static KbLayout numpad(KbLayout base) {
        KbLayout L = new KbLayout("num");
        L.lang = base.lang;
        L.latin = false;
        L.spaceName = base.spaceName;
        for (String r : NUMPAD) L.rows.add(row(r, false, false));
        fixLabels(L, base);
        return L;
    }

    private static void fixLabels(KbLayout L, KbLayout base) {
        for (List<Key> r : L.rows) {
            for (Key k : r) {
                if (k.code == SYM) k.label = base.symLabel;
                else if (k.code == ABC) k.label = base.abcLabel;
            }
        }
    }

    private static boolean isDigitStr(String s) {
        return s.length() == 1 && (Character.isDigit(s.charAt(0)));
    }

    /** Applies the user's own key swaps, saved as "a>b" pairs separated by new lines. */
    public static void applySwaps(KbLayout L, String swaps) {
        if (swaps == null || swaps.isEmpty()) return;
        for (String line : swaps.split("\n")) {
            int g = line.indexOf('>');
            if (g <= 0 || g >= line.length() - 1) continue;
            Key a = find(L, line.substring(0, g));
            Key b = find(L, line.substring(g + 1));
            if (a != null && b != null && a != b) swap(a, b);
        }
    }

    private static Key find(KbLayout L, String text) {
        for (List<Key> r : L.rows) for (Key k : r) if (k.code == 0 && text.equals(k.text)) return k;
        return null;
    }

    /** Swaps two keys' letters. A leading digit hint stays with its position. */
    public static void swap(Key a, Key b) {
        String ad = a.alts.length > 0 && isDigitStr(a.alts[0]) ? a.alts[0] : null;
        String bd = b.alts.length > 0 && isDigitStr(b.alts[0]) ? b.alts[0] : null;
        List<String> aa = new ArrayList<>();
        List<String> ba = new ArrayList<>();
        for (int i = ad != null ? 1 : 0; i < a.alts.length; i++) aa.add(a.alts[i]);
        for (int i = bd != null ? 1 : 0; i < b.alts.length; i++) ba.add(b.alts[i]);
        if (ad != null) ba.add(0, ad);
        if (bd != null) aa.add(0, bd);
        String t = a.text, l = a.label;
        a.text = b.text;
        a.label = b.label;
        b.text = t;
        b.label = l;
        a.alts = ba.toArray(new String[0]);
        b.alts = aa.toArray(new String[0]);
    }

    private static String kuDigit(char latin) {
        return String.valueOf((char) ('٠' + (latin - '0')));
    }

    static List<Key> row(String spec, boolean kuDigits, boolean digitAlts) {
        List<Key> out = new ArrayList<>();
        int idx = 0;
        for (String raw : spec.split(" ")) {
            String tok = raw;
            if (tok.isEmpty()) continue;
            Key k = new Key();
            int wi = tok.indexOf('§');
            if (wi > 0) {
                k.w = Float.parseFloat(tok.substring(wi + 1));
                tok = tok.substring(0, wi);
            }
            if (tok.length() > 2 && tok.charAt(0) == '{' && tok.charAt(tok.length() - 1) == '}') {
                special(k, tok.substring(1, tok.length() - 1));
                out.add(k);
                continue;
            }
            String main = tok;
            String altStr = "";
            int ai = tok.indexOf('¦');
            if (ai > 0) {
                main = tok.substring(0, ai);
                altStr = tok.substring(ai + 1);
            }
            final List<String> al = new ArrayList<>();
            if (main.length() == 1 && main.charAt(0) >= '0' && main.charAt(0) <= '9') {
                String ku = kuDigit(main.charAt(0));
                if (kuDigits) {
                    al.add(main);
                    main = ku;
                } else {
                    al.add(ku);
                }
            } else if (digitAlts && idx < 10) {
                char d = (char) ('0' + ((idx + 1) % 10));
                al.add(kuDigits ? kuDigit(d) : String.valueOf(d));
            }
            int i = 0;
            while (i < altStr.length()) {
                int cp = altStr.codePointAt(i);
                al.add(new String(Character.toChars(cp)));
                i += Character.charCount(cp);
            }
            k.text = main;
            k.label = Kurdish.isMark(main) ? "◌" + main : main;
            k.alts = al.toArray(new String[0]);
            out.add(k);
            idx++;
        }
        return out;
    }

    private static void special(Key k, String name) {
        switch (name) {
            case "shift": k.code = SHIFT; k.label = "⇧"; break;
            case "del": k.code = DEL; k.label = "⌫"; break;
            case "enter": k.code = ENTER; k.label = ""; k.hintIcon = "emoji"; break;
            case "space": k.code = SPACE; k.label = ""; k.text = " "; k.hintIcon = "globe"; break;
            case "sym": k.code = SYM; k.label = "?123"; k.hintIcon = "gear"; break;
            case "sym2": k.code = SYM2; k.label = "=\\<"; break;
            case "abc": k.code = ABC; k.label = "ABC"; break;
            case "lang": k.code = LANG; k.label = ""; k.hintIcon = "clip"; break;
            case "emoji": k.code = EMOJI; k.label = "☺"; break;
            case "zwnj": k.code = 0; k.text = "‌"; k.label = "نیوە"; break;
            case "pad": k.code = PAD; k.label = ""; k.text = ""; break;
            case "comma": k.code = 0; k.text = "،"; k.label = "،"; k.hintIcon = "mic"; break;
            default: k.code = 0; k.text = name; k.label = name; break;
        }
    }
}
