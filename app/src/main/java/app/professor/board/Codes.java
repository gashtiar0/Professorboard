package app.professor.board;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.util.EnumMap;
import java.util.Map;

/** Makes QR codes and barcodes of many kinds as pictures (offline, with ZXing). */
public final class Codes {
    private Codes() {}

    public static final String[] IDS = {"qr", "code128", "ean13", "ean8", "upca", "code39", "code93", "itf",
            "codabar", "datamatrix", "pdf417", "aztec"};
    public static final String[] NAMES = {"QR", "Code 128", "EAN-13", "EAN-8", "UPC-A", "Code 39", "Code 93", "ITF",
            "Codabar", "Data Matrix", "PDF417", "Aztec"};
    public static final String[] HINTS = {"هەر دەق و لینکێک", "پیت و ژمارەی ئینگلیزی", "١٢ یان ١٣ ژمارە", "٧ یان ٨ ژمارە",
            "١١ یان ١٢ ژمارە", "پیتی گەورەی ئینگلیزی و ژمارە", "پیت و ژمارەی ئینگلیزی", "ژمارەی جووت",
            "ژمارە و - $ : / . +", "دەق (ئینگلیزی باشترە)", "هەر دەقێک", "هەر دەقێک"};

    private static BarcodeFormat format(String id) {
        switch (id) {
            case "code128": return BarcodeFormat.CODE_128;
            case "ean13": return BarcodeFormat.EAN_13;
            case "ean8": return BarcodeFormat.EAN_8;
            case "upca": return BarcodeFormat.UPC_A;
            case "code39": return BarcodeFormat.CODE_39;
            case "code93": return BarcodeFormat.CODE_93;
            case "itf": return BarcodeFormat.ITF;
            case "codabar": return BarcodeFormat.CODABAR;
            case "datamatrix": return BarcodeFormat.DATA_MATRIX;
            case "pdf417": return BarcodeFormat.PDF_417;
            case "aztec": return BarcodeFormat.AZTEC;
            default: return BarcodeFormat.QR_CODE;
        }
    }

    private static boolean is2D(BarcodeFormat f) {
        return f == BarcodeFormat.QR_CODE || f == BarcodeFormat.DATA_MATRIX || f == BarcodeFormat.AZTEC;
    }

    /** Returns null when the text can't be put into this kind of barcode. */
    public static Bitmap make(String text, String type) {
        BarcodeFormat f = format(type);
        String t = text;
        if (f == BarcodeFormat.CODE_39) t = text.toUpperCase(java.util.Locale.ROOT);
        if (f == BarcodeFormat.EAN_13 || f == BarcodeFormat.EAN_8 || f == BarcodeFormat.UPC_A || f == BarcodeFormat.ITF) {
            t = Kurdish.toLatinDigits(text).replaceAll("[^0-9]", "");
        }
        boolean oneD = !is2D(f) && f != BarcodeFormat.PDF_417;
        if (oneD) {
            for (int i = 0; i < t.length(); i++) if (t.charAt(i) > 126) return null;
        }
        Map<EncodeHintType, Object> h = new EnumMap<>(EncodeHintType.class);
        h.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        h.put(EncodeHintType.MARGIN, 1);
        if (f == BarcodeFormat.QR_CODE) h.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
        BitMatrix m;
        try {
            int w = is2D(f) ? 720 : 960;
            int hh = is2D(f) ? 720 : (f == BarcodeFormat.PDF_417 ? 360 : 260);
            m = new MultiFormatWriter().encode(t, f, w, hh, h);
        } catch (Exception e) {
            return null;
        }
        int w = m.getWidth(), hgt = m.getHeight();
        int pad = 40;
        int textH = oneD ? 70 : 0;
        Bitmap b = Bitmap.createBitmap(w + pad * 2, hgt + pad * 2 + textH, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(Color.WHITE);
        Paint p = new Paint();
        p.setColor(0xFF111111);
        for (int y = 0; y < hgt; y++) {
            int x = 0;
            while (x < w) {
                if (m.get(x, y)) {
                    int s = x;
                    while (x < w && m.get(x, y)) x++;
                    c.drawRect(pad + s, pad + y, pad + x, pad + y + 1, p);
                } else {
                    x++;
                }
            }
        }
        if (oneD) {
            Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
            tp.setColor(0xFF111111);
            tp.setTextSize(44);
            tp.setTypeface(Typeface.MONOSPACE);
            tp.setTextAlign(Paint.Align.CENTER);
            c.drawText(t, b.getWidth() / 2f, pad + hgt + 54, tp);
        }
        return b;
    }

    // ── ready-made QR contents ──
    public static String wifi(String text) {
        String[] parts = text.trim().split("\\s*[\\n,،]\\s*|\\s+", 2);
        String ssid = parts[0].trim();
        String pass = parts.length > 1 ? parts[1].trim() : "";
        if (ssid.isEmpty()) return null;
        return "WIFI:T:" + (pass.isEmpty() ? "nopass" : "WPA") + ";S:" + esc(ssid) + ";P:" + esc(pass) + ";;";
    }

    private static String esc(String s) {
        StringBuilder b = new StringBuilder();
        for (int k = 0; k < s.length(); k++) {
            char c = s.charAt(k);
            if (c == '\\' || c == ';' || c == ',' || c == ':' || c == '"') b.append('\\');
            b.append(c);
        }
        return b.toString();
    }

    public static String digits(String s) {
        return Kurdish.toLatinDigits(s).replaceAll("[^0-9+]", "");
    }

    public static String whatsapp(String phone) {
        String d = digits(phone).replace("+", "");
        if (d.startsWith("0")) d = "964" + d.substring(1);
        return d.isEmpty() ? null : "https://wa.me/" + d;
    }
}
