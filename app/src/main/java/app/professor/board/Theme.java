package app.professor.board;

public final class Theme {
    public static final String[] IDS = {"light", "dark", "kurdistan", "professor", "amoled", "ocean", "aurora",
            "sunsetglow", "gold", "yellow", "rose", "purple", "sunset", "mint", "lavender", "coffee", "photo"};
    public static final String[] NAMES = {"ڕووناک", "تاریک", "کوردستان", "پرۆفیسۆر", "ڕەشی تەواو", "شینی دەریا",
            "ئاسۆ", "ئاگر", "زێڕین", "زەرد و ڕەش", "پەمەیی", "مۆری شەو", "خۆرئاوابوون", "نەعنا", "گوڵاڵە", "قاوەیی", "وێنەی خۆت"};

    public final int bg, key, keyPressed, special, text, specialText, subText,
            enterBg, enterText, stripBg, stripText, accent, popupBg, pill, shadow;
    /** Background gradient (top → bottom). Equal to bg when the theme has no gradient. */
    public int bgTop, bgBottom;
    /** Theme draws the user's own photo behind the keys. */
    public boolean photo;
    /** Colour of number-row keys (0 = same as other keys). */
    public int numKey;
    /** The design that comes with the theme: key shape, key font, label weight and key spacing. */
    public String dShape = "round", dFont = "vazir";
    public int dWeight = 400, dGap = 100;

    private Theme design(String shape, String fontId, int weight, int gap) {
        dShape = shape;
        dFont = fontId;
        dWeight = weight;
        dGap = gap;
        return this;
    }

    /** Saves the theme together with its own design. */
    public static void choose(android.content.Context c, String id) {
        Theme t = get(id);
        Prefs.put(c, Prefs.THEME, id);
        Prefs.put(c, Prefs.KEY_SHAPE, t.dShape);
        Prefs.put(c, Prefs.KEY_FONT, t.dFont);
        Prefs.put(c, Prefs.LABEL_WEIGHT, t.dWeight);
        Prefs.put(c, Prefs.KEY_GAP, t.dGap);
        Prefs.put(c, Prefs.STYLE_NORMAL, false);
    }

    public static Theme get(String id) {
        Theme t = base(id);
        switch (id == null ? "light" : id) {
            case "dark": return t.design("pill", "sans", 500, 100);
            case "kurdistan": return t.design("round", "kufi", 700, 100);
            case "professor": return t.design("square", "vazir", 700, 60);
            case "amoled": return t.design("flat", "sans", 400, 100);
            case "ocean": return t.design("pill", "naskh", 500, 130);
            case "aurora": return t.design("bubble", "reem", 600, 160);
            case "sunsetglow": return t.design("pill", "kufi", 600, 130);
            case "gold": return t.design("outline", "amiri", 400, 100);
            case "yellow": return t.design("round", "vazir", 600, 100);
            case "rose": return t.design("pill", "naskh", 400, 130);
            case "purple": return t.design("round", "reem", 500, 100);
            case "sunset": return t.design("square", "kufi", 500, 100);
            case "mint": return t.design("square", "sans", 500, 160);
            case "lavender": return t.design("bubble", "naskh", 400, 130);
            case "coffee": return t.design("outline", "sheh", 500, 100);
            case "photo": return t.design("round", "vazir", 600, 100);
            default: return t.design("round", "vazir", 400, 100);
        }
    }

    private Theme(int bg, int key, int keyPressed, int special, int text, int specialText, int subText,
                  int enterBg, int enterText, int stripText, int accent, int popupBg, int pill, int shadow) {
        this.bg = bg;
        this.key = key;
        this.keyPressed = keyPressed;
        this.special = special;
        this.text = text;
        this.specialText = specialText;
        this.subText = subText;
        this.enterBg = enterBg;
        this.enterText = enterText;
        this.stripBg = bg;
        this.stripText = stripText;
        this.accent = accent;
        this.popupBg = popupBg;
        this.pill = pill;
        this.shadow = shadow;
        this.bgTop = bg;
        this.bgBottom = bg;
    }

    private Theme grad(int top, int bottom) {
        bgTop = top;
        bgBottom = bottom;
        return this;
    }

    private static Theme base(String id) {
        if (id == null) id = "light";
        switch (id) {
            case "dark":
                return new Theme(0xFF1E1F22, 0xFF3A3B3F, 0xFF55575C, 0xFF2B2C30, 0xFFF1F3F4, 0xFFE3E3E3, 0xFF9AA0A6,
                        0xFF2B2C30, 0xFFF1F3F4, 0xFFE3E3E3, 0xFF8AB4F8, 0xFF4A4C51, 0xFF2B2C30, 0xFF111214);
            case "kurdistan":
                return new Theme(0xFF1E6B35, 0xFFFFFFFF, 0xFFDDEFE2, 0xFFFEBD11, 0xFF1B1B1B, 0xFF1B1B1B, 0xFF6E7A70,
                        0xFFED2024, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFEBD11, 0xFFFFFFFF, 0x33FFFFFF, 0xFF124422)
                        .grad(0xFFC8202A, 0xFF1E6B35);
            case "professor":
                return new Theme(0xFF0E0E10, 0xFF26262A, 0xFF3A3A40, 0xFF18181B, 0xFFF5F5F5, 0xFFE0E0E0, 0xFF9E9E9E,
                        0xFFC8102E, 0xFFFFFFFF, 0xFFEDEDED, 0xFFE53950, 0xFF2E2E33, 0xFF1C1C20, 0xFF000000)
                        .grad(0xFF1A0E10, 0xFF0B0B0D);
            case "amoled":
                return new Theme(0xFF000000, 0xFF1A1A1A, 0xFF333333, 0xFF0F0F0F, 0xFFF2F2F2, 0xFFBDBDBD, 0xFF8A8A8A,
                        0xFF0F0F0F, 0xFFF2F2F2, 0xFFEDEDED, 0xFF4CAF50, 0xFF2A2A2A, 0xFF121212, 0xFF000000);
            case "ocean":
                return new Theme(0xFF0D2538, 0xFF17405E, 0xFF22587F, 0xFF0F3048, 0xFFEAF4FB, 0xFFB7D3E6, 0xFF7FA6C2,
                        0xFF00A6D6, 0xFFFFFFFF, 0xFFEAF4FB, 0xFF4FC3F7, 0xFF1E5277, 0x33FFFFFF, 0xFF07151F)
                        .grad(0xFF0F3A57, 0xFF081A28);
            case "aurora":
                return new Theme(0xFF2B1B5A, 0x33FFFFFF, 0x55FFFFFF, 0x22FFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xCCFFFFFF,
                        0xFF00D2A8, 0xFF08241F, 0xFFFFFFFF, 0xFF00E5B4, 0xFF3D2C78, 0x26FFFFFF, 0x22000000)
                        .grad(0xFF5B2A86, 0xFF1D4E89);
            case "sunsetglow":
                return new Theme(0xFFB0372B, 0x33FFFFFF, 0x55FFFFFF, 0x22000000, 0xFFFFFFFF, 0xFFFFFFFF, 0xCCFFFFFF,
                        0xFFFFD166, 0xFF3A1A00, 0xFFFFFFFF, 0xFFFFD166, 0xFF8E2B22, 0x26FFFFFF, 0x22000000)
                        .grad(0xFFF2994A, 0xFF8E2DE2);
            case "gold":
                return new Theme(0xFF15120C, 0xFF2A241A, 0xFF3D3424, 0xFF1D1912, 0xFFF3E5C0, 0xFFE0CC98, 0xFFA8955F,
                        0xFFD4AF37, 0xFF1A1405, 0xFFE9D9A6, 0xFFD4AF37, 0xFF332B1E, 0xFF221D14, 0xFF000000)
                        .grad(0xFF221C12, 0xFF0F0D09);
            case "yellow": {
                Theme t = new Theme(0xFF000000, 0xFFF3E44E, 0xFFD9C93A, 0xFFFFFFFF, 0xFF111111, 0xFF111111, 0xFF6B5F10,
                        0xFFFFFFFF, 0xFF111111, 0xFFF2F2F2, 0xFFF3E44E, 0xFFFFF8C4, 0xFF1E1E20, 0x00000000);
                t.numKey = 0xFFE6A000;
                return t;
            }
            case "rose":
                return new Theme(0xFFFCE4EC, 0xFFFFFFFF, 0xFFF8D2DF, 0xFFF8BBD0, 0xFF3E2731, 0xFF3E2731, 0xFF9C6B7E,
                        0xFFD81B60, 0xFFFFFFFF, 0xFF6D3A4F, 0xFFD81B60, 0xFFFFFFFF, 0xFFF8D0DD, 0xFFE3B3C4);
            case "purple":
                return new Theme(0xFF221634, 0xFF3E2B63, 0xFF56408A, 0xFF2D1F48, 0xFFF3ECFF, 0xFFD9CCF2, 0xFFA493C7,
                        0xFFE98074, 0xFFFFFFFF, 0xFFE9DEFF, 0xFFE98074, 0xFF4A3577, 0xFF2D1F48, 0xFF140C20);
            case "sunset":
                return new Theme(0xFFFFF3E0, 0xFFFFFFFF, 0xFFFFE3BF, 0xFFFFD08A, 0xFF3D2B1A, 0xFF3D2B1A, 0xFF9A7653,
                        0xFFEF6C00, 0xFFFFFFFF, 0xFF6B4423, 0xFFEF6C00, 0xFFFFFFFF, 0xFFFFE0B2, 0xFFE8CFAE);
            case "mint":
                return new Theme(0xFFE6F5EF, 0xFFFFFFFF, 0xFFD3EDE3, 0xFFBFE5D6, 0xFF173B2E, 0xFF173B2E, 0xFF5E8A79,
                        0xFF1E8E64, 0xFFFFFFFF, 0xFF24513F, 0xFF1E8E64, 0xFFFFFFFF, 0xFFCDEADF, 0xFFB5D6C9);
            case "lavender":
                return new Theme(0xFFEDE7F6, 0xFFFFFFFF, 0xFFE1D7F1, 0xFFD1C4E9, 0xFF2E2240, 0xFF2E2240, 0xFF7E6C99,
                        0xFF7E57C2, 0xFFFFFFFF, 0xFF4A3A63, 0xFF7E57C2, 0xFFFFFFFF, 0xFFDDD2EE, 0xFFC9BCDD)
                        .grad(0xFFF3EEFA, 0xFFE3D9F2);
            case "coffee":
                return new Theme(0xFF2B211C, 0xFF473830, 0xFF5E4A40, 0xFF362A24, 0xFFF4E9E1, 0xFFDCC9BC, 0xFFA8917F,
                        0xFFC08552, 0xFFFFFFFF, 0xFFEBDDD2, 0xFFE0A86E, 0xFF55443B, 0xFF362A24, 0xFF1A1310);
            case "photo": {
                Theme t = new Theme(0xFF111111, 0x40000000, 0x66FFFFFF, 0x66000000, 0xFFFFFFFF, 0xFFFFFFFF, 0xDDFFFFFF,
                        0xCC1E8E3E, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF7CFFB2, 0xEE222222, 0x55000000, 0x00000000);
                t.photo = true;
                return t;
            }
            default: // light
                return new Theme(0xFFE8EAED, 0xFFFFFFFF, 0xFFD6D9DE, 0xFFCDD1D6, 0xFF1F1F1F, 0xFF2B2B2B, 0xFF70757A,
                        0xFFCDD1D6, 0xFF1F1F1F, 0xFF3C4043, 0xFF1E8E3E, 0xFFFFFFFF, 0xFFD9DCE0, 0xFFB9BDC2);
        }
    }
}
