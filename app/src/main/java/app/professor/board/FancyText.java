package app.professor.board;

/** Stylish Unicode "fonts" that work in any app (Instagram, WhatsApp, TikTok ...). */
public final class FancyText {
    private FancyText() {}

    public static final String[] IDS = {"bold", "italic", "bolditalic", "script", "fraktur", "double",
            "sans", "mono", "circle", "square", "wide", "small", "under", "strike", "kashida"};
    public static final String[] SAMPLES = {"𝐁𝐨𝐥𝐝", "𝘐𝘵𝘢𝘭𝘪𝘤", "𝘽𝙤𝙡𝙙 𝙄𝙩", "𝓢𝓬𝓻𝓲𝓹𝓽", "𝕱𝖗𝖆𝖐𝖙𝖚𝖗", "𝔻𝕠𝕦𝕓𝕝𝕖",
            "𝗦𝗮𝗻𝘀", "𝙼𝚘𝚗𝚘", "Ⓒⓘⓡⓒⓛⓔ", "🅂🅀🅄🄰🅁🄴", "Ｗｉｄｅ", "sᴍᴀʟʟ", "U̲n̲d̲e̲r̲", "S̶t̶r̶i̶k̶e̶", "کـــوردی"};

    private static final String SMALL = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀsᴛᴜᴠᴡxʏᴢ";

    private static String cp(int c) {
        return new String(Character.toChars(c));
    }

    /** Converts one typed character. Returns null when the style does not change it. */
    public static String map(String style, char ch) {
        boolean up = ch >= 'A' && ch <= 'Z';
        boolean low = ch >= 'a' && ch <= 'z';
        boolean dig = ch >= '0' && ch <= '9';
        int i = up ? ch - 'A' : (low ? ch - 'a' : (dig ? ch - '0' : -1));
        switch (style) {
            case "bold":
                if (up) return cp(0x1D400 + i);
                if (low) return cp(0x1D41A + i);
                if (dig) return cp(0x1D7CE + i);
                return null;
            case "italic":
                if (up) return cp(0x1D608 + i);
                if (low) return cp(0x1D622 + i);
                return null;
            case "bolditalic":
                if (up) return cp(0x1D63C + i);
                if (low) return cp(0x1D656 + i);
                return null;
            case "script":
                if (up) return cp(0x1D4D0 + i);
                if (low) return cp(0x1D4EA + i);
                return null;
            case "fraktur":
                if (up) return cp(0x1D56C + i);
                if (low) return cp(0x1D586 + i);
                return null;
            case "double": {
                if (up) {
                    switch (ch) {
                        case 'C': return "ℂ";
                        case 'H': return "ℍ";
                        case 'N': return "ℕ";
                        case 'P': return "ℙ";
                        case 'Q': return "ℚ";
                        case 'R': return "ℝ";
                        case 'Z': return "ℤ";
                        default: return cp(0x1D538 + i);
                    }
                }
                if (low) return cp(0x1D552 + i);
                if (dig) return cp(0x1D7D8 + i);
                return null;
            }
            case "sans":
                if (up) return cp(0x1D5D4 + i);
                if (low) return cp(0x1D5EE + i);
                if (dig) return cp(0x1D7EC + i);
                return null;
            case "mono":
                if (up) return cp(0x1D670 + i);
                if (low) return cp(0x1D68A + i);
                if (dig) return cp(0x1D7F6 + i);
                return null;
            case "circle":
                if (up) return cp(0x24B6 + i);
                if (low) return cp(0x24D0 + i);
                if (dig) return i == 0 ? "⓪" : cp(0x2460 + i - 1);
                return null;
            case "square":
                if (up || low) return cp(0x1F130 + i);
                return null;
            case "wide":
                if (up) return cp(0xFF21 + i);
                if (low) return cp(0xFF41 + i);
                if (dig) return cp(0xFF10 + i);
                if (ch == ' ') return "　";
                return null;
            case "small":
                if (low || up) return String.valueOf(SMALL.charAt(i));
                return null;
            case "under":
                if (ch != ' ' && ch != '\n') return ch + "̲";
                return null;
            case "strike":
                if (ch != ' ' && ch != '\n') return ch + "̶";
                return null;
            default:
                return null;
        }
    }

    /** Arabic-script letters that join to the following letter. */
    public static boolean joinsNext(char c) {
        if (!Kurdish.isArabicScript(c) || !Character.isLetter(c)) return false;
        return "اآأإدذرڕزژوۆەؤةءۋ".indexOf(c) < 0;
    }
}
