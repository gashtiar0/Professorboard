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
    private static final int REQ_IMAGE = 51;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String mode = getIntent() != null ? getIntent().getStringExtra("mode") : "camera";
        if ("image".equals(mode)) pickImage();
        else scanCamera();
    }

    private void scanCamera() {
        try {
            GmsBarcodeScanner s = GmsBarcodeScanning.getClient(this);
            s.startScan()
                    .addOnSuccessListener(code -> done(code.getRawValue()))
                    .addOnCanceledListener(this::finish)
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
            done(r.getText());
        } catch (Exception e) {
            Toast.makeText(this, "هیچ بارکۆد یان QR ـێک لەم وێنەیەدا نەدۆزرایەوە", Toast.LENGTH_LONG).show();
            finish();
        }
    }

    private void done(String text) {
        if (text == null || text.isEmpty()) {
            finish();
            return;
        }
        Prefs.put(this, PENDING, text);
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("scan", text));
        Toast.makeText(this, "سکان کرا ✓ لە خانەی نووسین دادەنرێت و کۆپیش کرا", Toast.LENGTH_LONG).show();
        finish();
    }
}
