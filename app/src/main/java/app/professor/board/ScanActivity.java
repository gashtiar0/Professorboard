package app.professor.board;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.widget.Toast;

import com.google.mlkit.vision.codescanner.GmsBarcodeScanner;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;

import java.io.InputStream;
import java.util.EnumMap;
import java.util.Map;

/** Scans a barcode / QR code with the camera (Google code scanner) or from a picture (ZXing). */
public class ScanActivity extends Activity {
    public static final String PENDING = "pending_scan";
    public static final String HISTORY = "scan_history";
    private final java.util.ArrayList<String> multi = new java.util.ArrayList<>();
    private boolean multiMode;
    private static final int REQ_IMAGE = 51;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String mode = getIntent() != null ? getIntent().getStringExtra("mode") : "camera";
        multiMode = "multi".equals(mode);
        if ("image".equals(mode)) pickImage();
        else scanCamera();
    }

    private void scanCamera() {
        try {
            GmsBarcodeScanner s = GmsBarcodeScanning.getClient(this);
            s.startScan()
                    .addOnSuccessListener(code -> {
                        String v = code.getRawValue();
                        if (multiMode) {
                            if (v != null && !v.isEmpty()) {
                                multi.add(v);
                                addHistory(this, v, fmt(code.getFormat()));
                                Toast.makeText(this, "✓ " + multi.size() + " — دانەی دواتر سکان بکە، یان بگەڕێوە بۆ تەواوکردن", Toast.LENGTH_SHORT).show();
                            }
                            scanCamera();
                        } else {
                            done(v, fmt(code.getFormat()));
                        }
                    })
                    .addOnCanceledListener(() -> {
                        if (multiMode && !multi.isEmpty()) finishMulti();
                        else finish();
                    })
                    .addOnFailureListener(e -> {
                        Toast.makeText(this, "کامێرای سکان ئامادە نییە، لە وێنەوە سکان بکە", Toast.LENGTH_LONG).show();
                        pickImage();
                    });
        } catch (Throwable t) {
            pickImage();
        }
    }

    private void pickImage() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        try {
            startActivityForResult(i, REQ_IMAGE);
        } catch (Exception e) {
            finish();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_IMAGE || res != RESULT_OK || data == null || data.getData() == null) {
            finish();
            return;
        }
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = getContentResolver().openInputStream(data.getData())) {
                BitmapFactory.decodeStream(in, null, o);
            }
            int s = 1;
            while (Math.max(o.outWidth, o.outHeight) / s > 2000) s *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = s;
            Bitmap bm;
            try (InputStream in = getContentResolver().openInputStream(data.getData())) {
                bm = BitmapFactory.decodeStream(in, null, o2);
            }
            int w = bm.getWidth(), h = bm.getHeight();
            int[] px = new int[w * h];
            bm.getPixels(px, 0, w, 0, 0, w, h);
            Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
            hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
            Result r = new MultiFormatReader().decode(new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(w, h, px))), hints);
            done(r.getText(), r.getBarcodeFormat().toString());
        } catch (Exception e) {
            Toast.makeText(this, "هیچ بارکۆد یان QR ـێک لەم وێنەیەدا نەدۆزرایەوە", Toast.LENGTH_LONG).show();
            finish();
        }
    }

    private static String fmt(int f) {
        switch (f) {
            case 256: return "QR";
            case 1: return "Code 128";
            case 2: return "Code 39";
            case 4: return "Code 93";
            case 8: return "Codabar";
            case 16: return "Data Matrix";
            case 32: return "EAN-13";
            case 64: return "EAN-8";
            case 128: return "ITF";
            case 512: return "UPC-A";
            case 1024: return "UPC-E";
            case 2048: return "PDF417";
            case 4096: return "Aztec";
            default: return "Barcode";
        }
    }

    /** Keeps the last 60 scans (newest first) as a JSON list. */
    public static void addHistory(android.content.Context c, String text, String format) {
        try {
            org.json.JSONArray old = new org.json.JSONArray(Prefs.s(c, HISTORY, "[]"));
            org.json.JSONArray n = new org.json.JSONArray();
            org.json.JSONObject o = new org.json.JSONObject();
            o.put("t", text);
            o.put("f", format);
            o.put("d", System.currentTimeMillis());
            n.put(o);
            for (int i = 0; i < old.length() && n.length() < 60; i++) {
                if (!text.equals(old.getJSONObject(i).optString("t"))) n.put(old.getJSONObject(i));
            }
            Prefs.put(c, HISTORY, n.toString());
        } catch (Exception ignored) {
        }
    }

    private void finishMulti() {
        String all = android.text.TextUtils.join("\n", multi);
        Prefs.put(this, PENDING, all);
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("scan", all));
        Toast.makeText(this, multi.size() + " دانە سکان کران ✓ و کۆپی کران", Toast.LENGTH_LONG).show();
        finish();
    }

    private void done(String text, String format) {
        if (text == null || text.isEmpty()) {
            finish();
            return;
        }
        addHistory(this, text, format);
        if (Prefs.b(this, "scan_auto_open", false) && text.matches("(?i)^https?://\\S+$")) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(text)));
            } catch (Exception ignored) {
            }
        }
        Prefs.put(this, PENDING, text);
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("scan", text));
        Toast.makeText(this, "سکان کرا ✓ لە خانەی نووسین دادەنرێت و کۆپیش کرا", Toast.LENGTH_LONG).show();
        finish();
    }
}
