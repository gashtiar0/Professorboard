package app.professor.board;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;

/** Round photo (the app's own picture) with a thin ring. */
public class PhotoView extends View {
    private static Bitmap cached;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix m = new Matrix();
    private float scale = 0.8f;

    public PhotoView(Context c, int ringColor) {
        super(c);
        if (cached == null) {
            try {
                cached = BitmapFactory.decodeResource(c.getResources(), R.drawable.pb_photo);
            } catch (Exception ignored) {
            }
        }
        ring.setStyle(Paint.Style.STROKE);
        ring.setColor(ringColor);
        ring.setStrokeWidth(c.getResources().getDisplayMetrics().density * 2f);
        setClickable(true);
    }

    public void setScale(float s) {
        scale = s;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float d = Math.min(getWidth(), getHeight()) * scale;
        float cx = getWidth() / 2f, cy = getHeight() / 2f, r = d / 2f;
        if (cached != null) {
            BitmapShader sh = new BitmapShader(cached, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            float s = d / Math.min(cached.getWidth(), cached.getHeight());
            m.reset();
            m.setScale(s, s);
            m.postTranslate(cx - cached.getWidth() * s / 2f, cy - cached.getHeight() * s / 2f);
            sh.setLocalMatrix(m);
            paint.setShader(sh);
            c.drawCircle(cx, cy, r, paint);
        }
        c.drawCircle(cx, cy, r, ring);
    }
}
