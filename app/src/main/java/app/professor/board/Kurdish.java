package app.professor.board;

import java.util.Calendar;
import java.util.Locale;

/** Kurdish text tools: script conversion, Arabic-letter fixing, digits, Kurdish calendar. */
public final class Kurdish {
    private Kurdish() {}

    public static final String[] KU_SOLAR = {"خاکەلێوە", "گوڵان", "جۆزەردان", "پووشپەڕ", "گەلاوێژ", "خەرمانان",
            "ڕەزبەر", "گەڵاڕێزان", "سەرماوەز", "بەفرانبار", "ڕێبەندان", "ڕەشەمە"};
    public static final String[] KU_GREG = {"کانوونی دووەم", "شوبات", "ئازار", "نیسان", "ئایار", "حوزەیران",
            "تەممووز", "ئاب", "ئەیلوول", "تشرینی یەکەم", "تشرینی دووەم", "کانوونی یەکەم"};
    public static final String[] KU_DAYS = {"یەکشەممە", "دووشەممە", "سێشەممە", "چوارشەممە", "پێنجشەممە", "هەینی", "شەممە"};

    public static boolean isMark(String s) {
        if (s == null || s.isEmpty()) return false;
        int t = Character.getType(s.codePointAt(0));
        return t == Character.NON_SPACING_MARK || t == Character.ENCLOSING_MARK;
    }

    public static boolean isWordChar(char c) {
        return Character.isLetter(c) || c == '‌' || c == 'ـ'
                || Character.getType(c) == Character.NON_SPACING_MARK;
    }

    public static boolean isArabicScript(char c) {
        return c >= 0x0600 && c <= 0x06FF;
    }

    private static boolean isLatinLetter(char c) {
        if (!Character.isLetter(c)) return false;
        return c < 0x0250 || (c >= 0x1E00 && c <= 0x1EFF);
    }

    /** Fix text typed on an Arabic/Persian keyboard into correct Kurdish letters. */
    public static String fixArabic(String s, boolean initialR) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            char prev = b.length() > 0 ? b.charAt(b.length() - 1) : ' ';
            switch (c) {
                case 'ك': b.append('ک'); break;
                case 'ي':
                case 'ى': b.append('ی'); break;
                case 'ة': b.append('ە'); break;
                case 'ھ': b.append('ه'); break;
                case 'ؤ': b.append('ۆ'); break;
                case '‌':
                    if (prev == 'ه') b.setCharAt(b.length() - 1, 'ە');
                    else b.append(c);
                    break;
                case 'ر':
                    if (initialR && !isWordChar(prev)) b.append('ڕ');
                    else b.append(c);
                    break;
                default: b.append(c);
            }
        }
        // a final ه in Arabic-style typing is almost always ە
        for (int i = 0; i < b.length(); i++) {
            if (b.charAt(i) != 'ه') continue;
            boolean end = i == b.length() - 1 || !isWordChar(b.charAt(i + 1));
            boolean hasBefore = i > 0 && isWordChar(b.charAt(i - 1));
            if (end && hasBefore) b.setCharAt(i, 'ە');
        }
        return b.toString();
    }

    /** Loose form used to match common spelling mistakes (ل/ڵ, ر/ڕ, ی/ێ, و/ۆ, ه/ە, ê/e ...). */
    public static String normalizeLoose(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = Character.toLowerCase(s.charAt(i));
            switch (c) {
                case 'ڵ': c = 'ل'; break;
                case 'ڕ': c = 'ر'; break;
                case 'ێ':
                case 'ي':
                case 'ى': c = 'ی'; break;
                case 'ۆ':
                case 'ؤ': c = 'و'; break;
                case 'ە':
                case 'ة':
                case 'ھ': c = 'ه'; break;
                case 'ك': c = 'ک'; break;
                case 'ê': c = 'e'; break;
                case 'î': c = 'i'; break;
                case 'û': c = 'u'; break;
                case 'ç': c = 'c'; break;
                case 'ş': c = 's'; break;
                case '‌': continue;
                default: break;
            }
            b.append(c);
        }
        return b.toString();
    }

    private static char punctToKu(char c) {
        switch (c) {
            case '?': return '؟';
            case ',': return '،';
            case ';': return '؛';
            default: return c;
        }
    }

    /** Kurdish Latin (Hawar / common chat spelling) to Sorani Arabic script. */
    public static String latinToSorani(String in) {
        String s = in.toLowerCase(Locale.ROOT);
        StringBuilder out = new StringBuilder();
        int i = 0;
        int n = s.length();
        boolean start = true;
        boolean prevVowel = false;
        while (i < n) {
            char c = s.charAt(i);
            char nx = i + 1 < n ? s.charAt(i + 1) : 0;
            if (!isLatinLetter(c) && c != '\'' && c != '’') {
                out.append(punctToKu(c));
                start = true;
                prevVowel = false;
                i++;
                continue;
            }
            String rep = null;
            boolean vowel = false;
            int adv = 1;
            if (nx != 0) {
                String two = "" + c + nx;
                switch (two) {
                    case "sh": rep = "ش"; adv = 2; break;
                    case "ch": rep = "چ"; adv = 2; break;
                    case "zh": rep = "ژ"; adv = 2; break;
                    case "kh": rep = "خ"; adv = 2; break;
                    case "gh":
                    case "xh": rep = "غ"; adv = 2; break;
                    case "ll": rep = "ڵ"; adv = 2; break;
                    case "rr": rep = "ڕ"; adv = 2; break;
                    case "uu":
                    case "oo": rep = "وو"; adv = 2; vowel = true; break;
                    case "ee": rep = "ێ"; adv = 2; vowel = true; break;
                    case "ii": rep = "ی"; adv = 2; vowel = true; break;
                    default: break;
                }
            }
            if (rep == null) {
                switch (c) {
                    case 'a': case 'â': case 'á': rep = "ا"; vowel = true; break;
                    case 'b': rep = "ب"; break;
                    case 'c': rep = "ج"; break;
                    case 'ç': rep = "چ"; break;
                    case 'd': rep = "د"; break;
                    case 'e': rep = "ە"; vowel = true; break;
                    case 'ê': case 'é': rep = "ێ"; vowel = true; break;
                    case 'f': rep = "ف"; break;
                    case 'g': rep = "گ"; break;
                    case 'h': rep = "ه"; break;
                    case 'ḧ': rep = "ح"; break;
                    case 'i':
                        if (start) rep = "ئ";
                        else if (i == n - 1 || !isLatinLetter(nx)) rep = "ی";
                        else rep = "";
                        break;
                    case 'î': case 'í': rep = "ی"; vowel = true; break;
                    case 'j': rep = "ژ"; break;
                    case 'k': rep = "ک"; break;
                    case 'l': rep = "ل"; break;
                    case 'ł': rep = "ڵ"; break;
                    case 'm': rep = "م"; break;
                    case 'n': rep = "ن"; break;
                    case 'o': case 'ö': case 'ó': rep = "ۆ"; vowel = true; break;
                    case 'p': rep = "پ"; break;
                    case 'q': rep = "ق"; break;
                    case 'r': rep = start ? "ڕ" : "ر"; break;
                    case 'ř': rep = "ڕ"; break;
                    case 's': rep = "س"; break;
                    case 'ş': rep = "ش"; break;
                    case 't': rep = "ت"; break;
                    case 'u': case 'ú': case 'ü': rep = "و"; vowel = true; break;
                    case 'û': rep = "وو"; vowel = true; break;
                    case 'v': rep = "ڤ"; break;
                    case 'w': rep = "و"; break;
                    case 'x': rep = "خ"; break;
                    case 'ẍ': case 'ğ': rep = "غ"; break;
                    case 'y': rep = "ی"; break;
                    case 'z': rep = "ز"; break;
                    case '\'':
                    case '’': rep = "ع"; break;
                    default: rep = String.valueOf(c); break;
                }
            }
            if (vowel && (start || prevVowel)) out.append('ئ');
            out.append(rep);
            prevVowel = vowel;
            start = false;
            i += adv;
        }
        return out.toString();
    }

    private static boolean isKuVowelChar(char c) {
        return "اەێۆوی".indexOf(c) >= 0;
    }

    private static boolean isKuConsonant(char c) {
        return isArabicScript(c) && Character.isLetter(c) && "اەێۆئ".indexOf(c) < 0;
    }

    /** Sorani Arabic script to Kurdish Latin (Hawar style). */
    public static String soraniToLatin(String s) {
        StringBuilder out = new StringBuilder();
        int n = s.length();
        for (int i = 0; i < n; i++) {
            char c = s.charAt(i);
            char p = i > 0 ? s.charAt(i - 1) : ' ';
            char nx = i + 1 < n ? s.charAt(i + 1) : ' ';
            switch (c) {
                case 'ا': case 'آ': case 'أ': case 'إ': out.append('a'); break;
                case 'ب': out.append('b'); break;
                case 'پ': out.append('p'); break;
                case 'ت': case 'ط': out.append('t'); break;
                case 'ث': case 'س': case 'ص': out.append('s'); break;
                case 'ج': out.append('c'); break;
                case 'چ': out.append('ç'); break;
                case 'ح': out.append('ḧ'); break;
                case 'خ': out.append('x'); break;
                case 'د': out.append('d'); break;
                case 'ذ': case 'ز': case 'ض': case 'ظ': out.append('z'); break;
                case 'ر': out.append('r'); break;
                case 'ڕ': out.append('ř'); break;
                case 'ژ': out.append('j'); break;
                case 'ش': out.append('ş'); break;
                case 'ع': out.append('\''); break;
                case 'غ': out.append('ẍ'); break;
                case 'ف': out.append('f'); break;
                case 'ڤ': out.append('v'); break;
                case 'ق': out.append('q'); break;
                case 'ک': case 'ك': out.append('k'); break;
                case 'گ': out.append('g'); break;
                case 'ل': out.append('l'); break;
                case 'ڵ': out.append('ł'); break;
                case 'م': out.append('m'); break;
                case 'ن': out.append('n'); break;
                case 'ه': case 'ھ': out.append('h'); break;
                case 'ە': case 'ة': out.append('e'); break;
                case 'ۆ': case 'ؤ': out.append('o'); break;
                case 'ێ': out.append('ê'); break;
                case 'و':
                    if (nx == 'و') { out.append('û'); i++; }
                    else if (p == 'ئ' || (isKuConsonant(p) && !isKuVowelChar(nx))) out.append('u');
                    else out.append('w');
                    break;
                case 'ی': case 'ي': case 'ى':
                    if (p == 'ئ' || (isKuConsonant(p) && !isKuVowelChar(nx))) out.append('î');
                    else out.append('y');
                    break;
                case 'ئ': case 'ء': case '‌': case 'ـ': break;
                case '؟': out.append('?'); break;
                case '،': out.append(','); break;
                case '؛': out.append(';'); break;
                case '٪': out.append('%'); break;
                default:
                    if (c >= '٠' && c <= '٩') out.append((char) ('0' + (c - '٠')));
                    else if (Character.getType(c) != Character.NON_SPACING_MARK) out.append(c);
                    break;
            }
        }
        return out.toString();
    }

    public static boolean looksLatin(String s) {
        int lat = 0, ar = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (isArabicScript(c) && Character.isLetter(c)) ar++;
            else if (isLatinLetter(c)) lat++;
        }
        return lat > ar;
    }

    public static String toKuDigits(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(c >= '0' && c <= '9' ? (char) ('٠' + (c - '0')) : c);
        }
        return b.toString();
    }

    public static String toLatinDigits(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '٠' && c <= '٩') b.append((char) ('0' + (c - '٠')));
            else if (c >= '۰' && c <= '۹') b.append((char) ('0' + (c - '۰')));
            else b.append(c);
        }
        return b.toString();
    }

    public static boolean hasKuDigits(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= '٠' && c <= '٩') || (c >= '۰' && c <= '۹')) return true;
        }
        return false;
    }

    /** Kurdish solar calendar (year starts at Newroz, 21 March; Kurdish year = Gregorian + 700). */
    public static String kurdishSolarDate(Calendar c, boolean kuDigits) {
        int y = c.get(Calendar.YEAR);
        Calendar d = Calendar.getInstance();
        d.clear();
        d.set(y, c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH), 12, 0, 0);
        Calendar newroz = Calendar.getInstance();
        newroz.clear();
        newroz.set(y, Calendar.MARCH, 21, 12, 0, 0);
        int kyear = y + 700;
        if (d.before(newroz)) {
            newroz.set(y - 1, Calendar.MARCH, 21, 12, 0, 0);
            kyear = y - 1 + 700;
        }
        long days = Math.round((d.getTimeInMillis() - newroz.getTimeInMillis()) / 86400000.0);
        int month;
        int day;
        if (days < 186) {
            month = (int) (days / 31);
            day = (int) (days % 31) + 1;
        } else {
            long r = days - 186;
            month = 6 + (int) (r / 30);
            day = (int) (r % 30) + 1;
            if (month > 11) {
                month = 11;
                day = (int) (r - 150) + 1;
            }
        }
        String out = KU_DAYS[c.get(Calendar.DAY_OF_WEEK) - 1] + " " + day + "ی " + KU_SOLAR[month] + "ی " + kyear;
        return kuDigits ? toKuDigits(out) : out;
    }

    public static String gregorianKurdish(Calendar c, boolean kuDigits) {
        String out = KU_DAYS[c.get(Calendar.DAY_OF_WEEK) - 1] + " " + c.get(Calendar.DAY_OF_MONTH) + "ی "
                + KU_GREG[c.get(Calendar.MONTH)] + "ی " + c.get(Calendar.YEAR);
        return kuDigits ? toKuDigits(out) : out;
    }

    public static String timeNow(Calendar c, boolean kuDigits) {
        String out = String.format(Locale.ROOT, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
        return kuDigits ? toKuDigits(out) : out;
    }

    private static final String[] ONES = {"سفر", "یەک", "دوو", "سێ", "چوار", "پێنج", "شەش", "حەوت", "هەشت", "نۆ",
            "دە", "یازدە", "دوازدە", "سێزدە", "چواردە", "پازدە", "شازدە", "حەڤدە", "هەژدە", "نۆزدە"};
    private static final String[] TENS = {"", "", "بیست", "سی", "چل", "پەنجا", "شەست", "حەفتا", "هەشتا", "نەوەد"};

    private static String below1000(int n) {
        StringBuilder b = new StringBuilder();
        int h = n / 100, r = n % 100;
        if (h > 0) b.append(h == 1 ? "سەد" : ONES[h] + " سەد");
        if (r > 0) {
            if (b.length() > 0) b.append(" و ");
            if (r < 20) b.append(ONES[r]);
            else {
                b.append(TENS[r / 10]);
                if (r % 10 > 0) b.append(" و ").append(ONES[r % 10]);
            }
        }
        return b.toString();
    }

    /** 2500 → دوو هەزار و پێنج سەد */
    public static String numberToWords(long n) {
        if (n == 0) return ONES[0];
        String[] scale = {"", "هەزار", "ملیۆن", "ملیار", "تریلیۆن"};
        java.util.List<String> parts = new java.util.ArrayList<>();
        int i = 0;
        while (n > 0 && i < scale.length) {
            int chunk = (int) (n % 1000);
            if (chunk > 0) {
                String w = below1000(chunk);
                if (i > 0) w = (chunk == 1 && i == 1) ? scale[i] : w + " " + scale[i];
                parts.add(0, w);
            }
            n /= 1000;
            i++;
        }
        return String.join(" و ", parts);
    }

    // ── number formatting ──
    /** 2500 → 2,500 (Kurdish digits get the Arabic separator ٬). Decimals are kept. */
    public static String group(String n) {
        boolean ku = hasKuDigits(n);
        String s = toLatinDigits(n).replace(",", "").replace("٬", "").replace('٫', '.').replace(" ", "");
        String sign = "";
        if (s.startsWith("-") || s.startsWith("+")) {
            sign = s.substring(0, 1);
            s = s.substring(1);
        }
        String intPart = s, dec = "";
        int dot = s.indexOf('.');
        if (dot >= 0) {
            intPart = s.substring(0, dot);
            dec = s.substring(dot);
        }
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < intPart.length(); i++) {
            if (i > 0 && (intPart.length() - i) % 3 == 0) b.append(ku ? '٬' : ',');
            b.append(intPart.charAt(i));
        }
        String out = sign + b + (ku ? dec.replace('.', '٫') : dec);
        return ku ? toKuDigits(out) : out;
    }

    public static String toggleGrouping(String n) {
        if (n.indexOf(',') >= 0 || n.indexOf('٬') >= 0) return n.replace(",", "").replace("٬", "");
        return group(n);
    }

    /** 07501234567 → 0750 123 4567 · 9647501234567 → +964 750 123 4567 */
    public static String formatPhone(String n) {
        boolean ku = hasKuDigits(n);
        String d = toLatinDigits(n).replaceAll("[^0-9]", "");
        String out;
        if (d.startsWith("964") && d.length() == 13) out = "+964 " + d.substring(3, 6) + " " + d.substring(6, 9) + " " + d.substring(9);
        else if (d.length() == 11 && d.startsWith("0")) out = d.substring(0, 4) + " " + d.substring(4, 7) + " " + d.substring(7);
        else if (d.length() == 10) out = d.substring(0, 3) + " " + d.substring(3, 6) + " " + d.substring(6);
        else out = d;
        return ku ? toKuDigits(out) : out;
    }

    // ── time ──
    public static String time12(Calendar c, boolean kuDigits) {
        int h = c.get(Calendar.HOUR);
        if (h == 0) h = 12;
        String out = String.format(Locale.ROOT, "%d:%02d", h, c.get(Calendar.MINUTE))
                + (c.get(Calendar.AM_PM) == Calendar.AM ? " پ.ن" : " د.ن");
        return kuDigits ? toKuDigits(out) : out;
    }

    public static String numericDate(Calendar c, boolean kuDigits) {
        String out = String.format(Locale.ROOT, "%d/%02d/%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
        return kuDigits ? toKuDigits(out) : out;
    }

    private static final String[] HIJRI = {"موحەڕەم", "سەفەر", "ڕەبیعولئەوەڵ", "ڕەبیعولئاخیر", "جەمادیولئەوەڵ",
            "جەمادیولئاخیر", "ڕەجەب", "شەعبان", "ڕەمەزان", "شەووال", "زولقەعدە", "زولحیججە"};

    public static String hijriDate(boolean kuDigits) {
        try {
            android.icu.util.IslamicCalendar ic = new android.icu.util.IslamicCalendar();
            ic.setCalculationType(android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);
            ic.setTimeInMillis(System.currentTimeMillis());
            String out = ic.get(android.icu.util.Calendar.DAY_OF_MONTH) + "ی " + HIJRI[ic.get(android.icu.util.Calendar.MONTH)]
                    + "ی " + ic.get(android.icu.util.Calendar.YEAR) + "ی کۆچی";
            return kuDigits ? toKuDigits(out) : out;
        } catch (Throwable t) {
            return "";
        }
    }

    public static String daysToNewroz(boolean kuDigits) {
        Calendar now = Calendar.getInstance();
        Calendar today = Calendar.getInstance();
        today.clear();
        today.set(now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH), 12, 0, 0);
        Calendar n = Calendar.getInstance();
        n.clear();
        n.set(now.get(Calendar.YEAR), Calendar.MARCH, 21, 12, 0, 0);
        if (n.before(today)) n.set(now.get(Calendar.YEAR) + 1, Calendar.MARCH, 21, 12, 0, 0);
        long days = Math.round((n.getTimeInMillis() - today.getTimeInMillis()) / 86400000.0);
        String out = days == 0 ? "ئەمڕۆ نەورۆزە! 🔥☀️ نەورۆزتان پیرۆز بێت" : days + " ڕۆژ ماوە بۆ نەورۆز 🔥";
        return kuDigits ? toKuDigits(out) : out;
    }

    // ── lines ──
    public static String sortLines(String s) {
        String[] l = s.split("\n");
        java.util.Arrays.sort(l, java.text.Collator.getInstance(new Locale("ckb")));
        return String.join("\n", l);
    }

    public static String uniqueLines(String s) {
        java.util.LinkedHashSet<String> set = new java.util.LinkedHashSet<>(java.util.Arrays.asList(s.split("\n")));
        return String.join("\n", set);
    }

    public static String sentenceCase(String s) {
        StringBuilder b = new StringBuilder(s.length());
        boolean cap = true;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (cap && Character.isLetter(c)) {
                b.append(Character.toUpperCase(c));
                cap = false;
            } else {
                b.append(c);
            }
            if (c == '.' || c == '!' || c == '?' || c == '\n') cap = true;
        }
        return b.toString();
    }

    public static String collapseSpaces(String s) {
        return s.replaceAll("[ \\t]{2,}", " ").replaceAll(" +([.,!?،؛؟:])", "$1").trim();
    }

    public static String cycleCase(String s) {
        String up = s.toUpperCase(Locale.ROOT);
        String low = s.toLowerCase(Locale.ROOT);
        if (s.equals(up) && !s.equals(low)) return low;
        if (s.equals(low)) {
            StringBuilder b = new StringBuilder(low.length());
            boolean cap = true;
            for (int i = 0; i < low.length(); i++) {
                char ch = low.charAt(i);
                b.append(cap ? Character.toUpperCase(ch) : ch);
                cap = Character.isWhitespace(ch);
            }
            String title = b.toString();
            return title.equals(s) ? up : title;
        }
        return up;
    }

    public static String stats(String s) {
        int chars = s.codePointCount(0, s.length());
        int words = 0;
        boolean in = false;
        int sentences = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            boolean w = isWordChar(c) || Character.isDigit(c);
            if (w && !in) words++;
            in = w;
            if (c == '.' || c == '!' || c == '?' || c == '؟') sentences++;
        }
        if (sentences == 0 && words > 0) sentences = 1;
        return toKuDigits("پیت: " + chars + "   ·   وشە: " + words + "   ·   ڕستە: " + sentences);
    }
}
