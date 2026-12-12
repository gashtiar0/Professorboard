package app.professor.board;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

/** A small view that shows one {@link Icons} icon, optionally on a rounded "selected" chip. */
public class IconView extends View {
    private String icon;
    private int color;
    private boolean filled;
    private float scale = 0.6f;

    public IconView(Context c, String icon, int color) {
        super(c);
        this.icon = icon;
        this.color = color;
        setClickable(true);
    }

    public void setIcon(String icon, int color, boolean filled) {
        this.icon = icon;
        this.color = color;
        this.filled = filled;
        invalidate();
    }

    public void setScale(float s) {
        scale = s;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float s = Math.min(getWidth(), getHeight()) * scale;
        float x = (getWidth() - s) / 2f;
        float y = (getHeight() - s) / 2f;
        Icons.draw(c, icon, x, y, s, color, filled);
    }
}
