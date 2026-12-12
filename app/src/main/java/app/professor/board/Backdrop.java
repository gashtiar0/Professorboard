package app.professor.board;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

import java.io.File;

/** Keyboard background: solid colour, vertical gradient, or the user's photo (centre-cropped and dimmed). */
public class Backdrop extends Drawable {
    private final Theme theme;
    private final Bitmap bitmap;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Matrix m = new Matrix();

    public Backdrop(Theme t, Bitmap b) {
        theme = t;
        bitmap = b;
    }

    public static Bitmap loadPhoto(File f, int maxSide) {
        if (f == null || !f.exists()) return null;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            int s = 1;
            while (Math.max(o.outWidth, o.outHeight) / s > maxSide * 2) s *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = s;
            return BitmapFactory.decodeFile(f.getAbsolutePath(), o2);
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        if (b.width() <= 0 || b.height() <= 0) return;
        if (theme.photo && bitmap != null) {
            float scale = Math.max(b.width() / (float) bitmap.getWidth(), b.height() / (float) bitmap.getHeight());
            float dx = (b.width() - bitmap.getWidth() * scale) / 2f;
            float dy = (b.height() - bitmap.getHeight() * scale) / 2f;
            m.reset();
            m.setScale(scale, scale);
            m.postTranslate(b.left + dx, b.top + dy);
            paint.setShader(null);
            c.drawBitmap(bitmap, m, paint);
            c.drawColor(0x59000000);
            return;
        }
        if (theme.bgTop != theme.bgBottom) {
            paint.setShader(new LinearGradient(0, b.top, 0, b.bottom, theme.bgTop, theme.bgBottom, Shader.TileMode.CLAMP));
            c.drawRect(b, paint);
            paint.setShader(null);
        } else {
            c.drawColor(theme.bg);
        }
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter cf) {}
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
