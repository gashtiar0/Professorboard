package app.professor.board;

public final class Theme {
    public static final String[] IDS = {"light", "dark", "kurdistan", "amoled", "ocean", "rose", "purple", "sunset", "mint"};
    public static final String[] NAMES = {"ڕووناک", "تاریک", "کوردستان", "ڕەشی تەواو", "شینی دەریا", "پەمەیی",
            "مۆری شەو", "خۆرئاوابوون", "نەعنا"};

    public final int bg, key, keyPressed, special, text, specialText, subText,
            enterBg, enterText, stripBg, stripText, accent, popupBg, pill, shadow;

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
    }

    public static Theme get(String id) {
        if (id == null) id = "light";
        switch (id) {
            case "dark":
                return new Theme(0xFF1E1F22, 0xFF3A3B3F, 0xFF55575C, 0xFF2B2C30, 0xFFF1F3F4, 0xFFE3E3E3, 0xFF9AA0A6,
                        0xFF2B2C30, 0xFFF1F3F4, 0xFFE3E3E3, 0xFF8AB4F8, 0xFF4A4C51, 0xFF2B2C30, 0xFF111214);
            case "kurdistan":
                return new Theme(0xFF1E6B35, 0xFFFFFFFF, 0xFFDDEFE2, 0xFFFEBD11, 0xFF1B1B1B, 0xFF1B1B1B, 0xFF6E7A70,
                        0xFFED2024, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFEBD11, 0xFFFFFFFF, 0xFF17552A, 0xFF124422);
            case "amoled":
                return new Theme(0xFF000000, 0xFF1A1A1A, 0xFF333333, 0xFF0F0F0F, 0xFFF2F2F2, 0xFFBDBDBD, 0xFF8A8A8A,
                        0xFF0F0F0F, 0xFFF2F2F2, 0xFFEDEDED, 0xFF4CAF50, 0xFF2A2A2A, 0xFF121212, 0xFF000000);
            case "ocean":
                return new Theme(0xFF0D2538, 0xFF17405E, 0xFF22587F, 0xFF0F3048, 0xFFEAF4FB, 0xFFB7D3E6, 0xFF7FA6C2,
                        0xFF00A6D6, 0xFFFFFFFF, 0xFFEAF4FB, 0xFF4FC3F7, 0xFF1E5277, 0xFF0F3048, 0xFF07151F);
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
            default: // light
                return new Theme(0xFFE8EAED, 0xFFFFFFFF, 0xFFD6D9DE, 0xFFCDD1D6, 0xFF1F1F1F, 0xFF2B2B2B, 0xFF70757A,
                        0xFFCDD1D6, 0xFF1F1F1F, 0xFF3C4043, 0xFF1E8E3E, 0xFFFFFFFF, 0xFFD9DCE0, 0xFFB9BDC2);
        }
    }
}
