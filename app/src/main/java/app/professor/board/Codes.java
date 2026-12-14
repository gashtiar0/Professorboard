package app.professor.board;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.oned.Code128Writer;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.util.EnumMap;
import java.util.Map;

/** Makes QR codes and Code-128 barcodes as pictures (offline, with ZXing). */
public final class Codes {
    private Codes() {}

    public static Bitmap make(String text, String type) throws Exception {
        BitMatrix m;
        if ("code128".equals(type)) {
            for (int i = 0; i < text.length(); i++) if (text.charAt(i) > 126) return null;
            m = new Code128Writer().encode(text, BarcodeFormat.CODE_128, 900, 260);
        } else {
            Map<EncodeHintType, Object> h = new EnumMap<>(EncodeHintType.class);
            h.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            h.put(EncodeHintType.MARGIN, 1);
            h.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            m = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 720, 720, h);
        }
        int w = m.getWidth(), hgt = m.getHeight();
        int pad = 40;
        Bitmap b = Bitmap.createBitmap(w + pad * 2, hgt + pad * 2, Bitmap.Config.ARGB_8888);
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
                    c.drawRect(new RectF(pad + s, pad + y, pad + x, pad + y + 1), p);
                } else {
                    x++;
                }
            }
        }
        return b;
    }
}
