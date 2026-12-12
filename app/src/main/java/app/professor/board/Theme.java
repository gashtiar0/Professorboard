package app.professor.board;

public final class Theme {
    public static final String[] IDS = {"dark", "light", "kurdistan", "amoled", "ocean"};
    public static final String[] NAMES = {"تاریک", "ڕووناک", "کوردستان", "ڕەشی تەواو (AMOLED)", "شینی دەریا"};

    public final int bg, key, keyPressed, special, text, specialText, subText,
            enterBg, enterText, stripBg, stripText, accent, popupBg;

    private Theme(int bg, int key, int keyPressed, int special, int text, int specialText, int subText,
                  int enterBg, int enterText, int stripBg, int stripText, int accent, int popupBg) {
        this.bg = bg;
        this.key = key;
        this.keyPressed = keyPressed;
        this.special = special;
        this.text = text;
        this.specialText = specialText;
        this.subText = subText;
        this.enterBg = enterBg;
        this.enterText = enterText;
        this.stripBg = stripBg;
        this.stripText = stripText;
        this.accent = accent;
        this.popupBg = popupBg;
    }

    public static Theme get(String id) {
        if (id == null) id = "dark";
        switch (id) {
            case "light":
                return new Theme(0xFFE8EAED, 0xFFFFFFFF, 0xFFD2D5DA, 0xFFC9CDD3, 0xFF1F1F1F, 0xFF1F1F1F, 0xFF7A7F87,
                        0xFF1E6B35, 0xFFFFFFFF, 0xFFF1F3F4, 0xFF1F1F1F, 0xFF1E6B35, 0xFFFFFFFF);
            case "kurdistan":
                return new Theme(0xFF1E6B35, 0xFFFFFFFF, 0xFFDDEFE2, 0xFFFEBD11, 0xFF1B1B1B, 0xFF1B1B1B, 0xFF6E7A70,
                        0xFFED2024, 0xFFFFFFFF, 0xFF17552A, 0xFFFFFFFF, 0xFFFEBD11, 0xFFFFFFFF);
            case "amoled":
                return new Theme(0xFF000000, 0xFF161616, 0xFF2E2E2E, 0xFF0C0C0C, 0xFFF2F2F2, 0xFFBDBDBD, 0xFF8A8A8A,
                        0xFF2E7D32, 0xFFFFFFFF, 0xFF000000, 0xFFEDEDED, 0xFF4CAF50, 0xFF222222);
            case "ocean":
                return new Theme(0xFF0D2538, 0xFF17405E, 0xFF22587F, 0xFF0F3048, 0xFFEAF4FB, 0xFFB7D3E6, 0xFF7FA6C2,
                        0xFF00A6D6, 0xFFFFFFFF, 0xFF0A1D2C, 0xFFEAF4FB, 0xFF00A6D6, 0xFF1E5277);
            default:
                return new Theme(0xFF202124, 0xFF3C4043, 0xFF5F6368, 0xFF2D2F32, 0xFFF1F3F4, 0xFFC4C7C5, 0xFF9AA0A6,
                        0xFF1E8E3E, 0xFFFFFFFF, 0xFF202124, 0xFFE8EAED, 0xFF81C995, 0xFF4A4E52);
        }
    }
}
