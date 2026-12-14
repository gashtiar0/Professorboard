package app.professor.board;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

/** Line icons drawn in code (no image files), so they stay sharp and follow the theme colour. */
public final class Icons {
    private Icons() {}

    private static final Path P = new Path();
    private static final RectF R = new RectF();

    /** Draws icon {@code name} inside the square of side {@code s} whose top-left is (x, y). */
    public static void draw(Canvas c, String name, float x, float y, float s, int color, boolean filled) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1.5f, s * 0.085f));
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        Paint f = new Paint(Paint.ANTI_ALIAS_FLAG);
        f.setColor(color);
        f.setStyle(Paint.Style.FILL);
        P.reset();
        switch (name) {
            case "shift":
            case "caps": {
                P.moveTo(x + s * .5f, y + s * .14f);
                P.lineTo(x + s * .88f, y + s * .52f);
                P.lineTo(x + s * .66f, y + s * .52f);
                P.lineTo(x + s * .66f, y + s * (name.equals("caps") ? .74f : .84f));
                P.lineTo(x + s * .34f, y + s * (name.equals("caps") ? .74f : .84f));
                P.lineTo(x + s * .34f, y + s * .52f);
                P.lineTo(x + s * .12f, y + s * .52f);
                P.close();
                c.drawPath(P, filled ? f : p);
                if (name.equals("caps")) c.drawLine(x + s * .34f, y + s * .9f, x + s * .66f, y + s * .9f, p);
                break;
            }
            case "del": {
                P.moveTo(x + s * .06f, y + s * .5f);
                P.lineTo(x + s * .3f, y + s * .2f);
                P.lineTo(x + s * .92f, y + s * .2f);
                P.lineTo(x + s * .92f, y + s * .8f);
                P.lineTo(x + s * .3f, y + s * .8f);
                P.close();
                c.drawPath(P, p);
                float cx = x + s * .6f, cy = y + s * .5f, d = s * .13f;
                c.drawLine(cx - d, cy - d, cx + d, cy + d, p);
                c.drawLine(cx - d, cy + d, cx + d, cy - d, p);
                break;
            }
            case "enter": {
                P.moveTo(x + s * .82f, y + s * .22f);
                P.lineTo(x + s * .82f, y + s * .6f);
                P.lineTo(x + s * .18f, y + s * .6f);
                c.drawPath(P, p);
                c.drawLine(x + s * .18f, y + s * .6f, x + s * .36f, y + s * .43f, p);
                c.drawLine(x + s * .18f, y + s * .6f, x + s * .36f, y + s * .77f, p);
                break;
            }
            case "go":
            case "next": {
                c.drawLine(x + s * .18f, y + s * .5f, x + s * .82f, y + s * .5f, p);
                c.drawLine(x + s * .82f, y + s * .5f, x + s * .6f, y + s * .28f, p);
                c.drawLine(x + s * .82f, y + s * .5f, x + s * .6f, y + s * .72f, p);
                break;
            }
            case "send": {
                P.moveTo(x + s * .14f, y + s * .18f);
                P.lineTo(x + s * .88f, y + s * .5f);
                P.lineTo(x + s * .14f, y + s * .82f);
                P.lineTo(x + s * .26f, y + s * .5f);
                P.close();
                c.drawPath(P, f);
                break;
            }
            case "done": {
                P.moveTo(x + s * .18f, y + s * .52f);
                P.lineTo(x + s * .4f, y + s * .74f);
                P.lineTo(x + s * .84f, y + s * .28f);
                c.drawPath(P, p);
                break;
            }
            case "search": {
                c.drawCircle(x + s * .43f, y + s * .43f, s * .24f, p);
                c.drawLine(x + s * .61f, y + s * .61f, x + s * .84f, y + s * .84f, p);
                break;
            }
            case "globe": {
                float cx = x + s * .5f, cy = y + s * .5f, r = s * .38f;
                c.drawCircle(cx, cy, r, p);
                R.set(cx - r * .45f, cy - r, cx + r * .45f, cy + r);
                c.drawOval(R, p);
                c.drawLine(cx - r, cy, cx + r, cy, p);
                c.drawLine(cx, cy - r, cx, cy + r, p);
                break;
            }
            case "gear": {
                float cx = x + s * .5f, cy = y + s * .5f;
                c.drawCircle(cx, cy, s * .13f, p);
                c.drawCircle(cx, cy, s * .27f, p);
                Paint t = new Paint(p);
                t.setStrokeWidth(s * .13f);
                t.setStrokeCap(Paint.Cap.BUTT);
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI * i / 4;
                    float x1 = cx + (float) Math.cos(a) * s * .3f, y1 = cy + (float) Math.sin(a) * s * .3f;
                    float x2 = cx + (float) Math.cos(a) * s * .41f, y2 = cy + (float) Math.sin(a) * s * .41f;
                    c.drawLine(x1, y1, x2, y2, t);
                }
                break;
            }
            case "clip": {
                R.set(x + s * .22f, y + s * .18f, x + s * .78f, y + s * .88f);
                c.drawRoundRect(R, s * .08f, s * .08f, p);
                R.set(x + s * .36f, y + s * .1f, x + s * .64f, y + s * .26f);
                c.drawRoundRect(R, s * .05f, s * .05f, f);
                c.drawLine(x + s * .35f, y + s * .45f, x + s * .65f, y + s * .45f, p);
                c.drawLine(x + s * .35f, y + s * .6f, x + s * .65f, y + s * .6f, p);
                c.drawLine(x + s * .35f, y + s * .75f, x + s * .55f, y + s * .75f, p);
                break;
            }
            case "palette": {
                float cx = x + s * .5f, cy = y + s * .5f, r = s * .38f;
                R.set(cx - r, cy - r, cx + r, cy + r);
                P.addArc(R, 60, 300);
                P.quadTo(x + s * .55f, y + s * .7f, x + s * .66f, y + s * .82f);
                c.drawPath(P, p);
                c.drawCircle(x + s * .33f, y + s * .42f, s * .055f, f);
                c.drawCircle(x + s * .5f, y + s * .3f, s * .055f, f);
                c.drawCircle(x + s * .67f, y + s * .42f, s * .055f, f);
                c.drawCircle(x + s * .36f, y + s * .62f, s * .055f, f);
                break;
            }
            case "emoji": {
                float cx = x + s * .5f, cy = y + s * .5f, r = s * .38f;
                c.drawCircle(cx, cy, r, p);
                c.drawCircle(cx - r * .38f, cy - r * .22f, s * .045f, f);
                c.drawCircle(cx + r * .38f, cy - r * .22f, s * .045f, f);
                R.set(cx - r * .5f, cy - r * .3f, cx + r * .5f, cy + r * .55f);
                c.drawArc(R, 25, 130, false, p);
                break;
            }
            case "cursor": {
                c.drawLine(x + s * .5f, y + s * .2f, x + s * .5f, y + s * .8f, p);
                c.drawLine(x + s * .4f, y + s * .2f, x + s * .6f, y + s * .2f, p);
                c.drawLine(x + s * .4f, y + s * .8f, x + s * .6f, y + s * .8f, p);
                c.drawLine(x + s * .26f, y + s * .36f, x + s * .12f, y + s * .5f, p);
                c.drawLine(x + s * .12f, y + s * .5f, x + s * .26f, y + s * .64f, p);
                c.drawLine(x + s * .74f, y + s * .36f, x + s * .88f, y + s * .5f, p);
                c.drawLine(x + s * .88f, y + s * .5f, x + s * .74f, y + s * .64f, p);
                break;
            }
            case "sparkle": {
                star(P, x + s * .42f, y + s * .56f, s * .34f);
                star(P, x + s * .78f, y + s * .22f, s * .15f);
                c.drawPath(P, filled ? f : p);
                break;
            }
            case "font": {
                Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
                t.setColor(color);
                t.setTextAlign(Paint.Align.CENTER);
                t.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC));
                t.setTextSize(s * .8f);
                c.drawText("F", x + s * .5f, y + s * .78f, t);
                c.drawLine(x + s * .22f, y + s * .5f, x + s * .62f, y + s * .5f, p);
                break;
            }
            case "translit": {
                Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
                t.setColor(color);
                t.setTextAlign(Paint.Align.CENTER);
                t.setTypeface(Typeface.DEFAULT_BOLD);
                t.setTextSize(s * .42f);
                c.drawText("A", x + s * .27f, y + s * .5f, t);
                t.setTextSize(s * .48f);
                c.drawText("ئ", x + s * .72f, y + s * .9f, t);
                c.drawLine(x + s * .2f, y + s * .82f, x + s * .5f, y + s * .62f, p);
                break;
            }
            case "hand": {
                R.set(x + s * .14f, y + s * .22f, x + s * .86f, y + s * .78f);
                c.drawRoundRect(R, s * .07f, s * .07f, p);
                R.set(x + s * .44f, y + s * .34f, x + s * .76f, y + s * .66f);
                c.drawRoundRect(R, s * .04f, s * .04f, f);
                break;
            }
            case "keyboard": {
                R.set(x + s * .1f, y + s * .26f, x + s * .9f, y + s * .74f);
                c.drawRoundRect(R, s * .07f, s * .07f, p);
                for (int i = 0; i < 4; i++) {
                    c.drawCircle(x + s * (.28f + i * .148f), y + s * .41f, s * .03f, f);
                }
                c.drawLine(x + s * .32f, y + s * .59f, x + s * .68f, y + s * .59f, p);
                break;
            }
            case "back": {
                c.drawLine(x + s * .2f, y + s * .5f, x + s * .8f, y + s * .5f, p);
                c.drawLine(x + s * .8f, y + s * .5f, x + s * .58f, y + s * .28f, p);
                c.drawLine(x + s * .8f, y + s * .5f, x + s * .58f, y + s * .72f, p);
                break;
            }
            case "left":
                chevron(c, p, x, y, s, -1, 0);
                break;
            case "right":
                chevron(c, p, x, y, s, 1, 0);
                break;
            case "up":
                chevron(c, p, x, y, s, 0, -1);
                break;
            case "down":
                chevron(c, p, x, y, s, 0, 1);
                break;
            case "start":
                chevron(c, p, x - s * .1f, y, s, -1, 0);
                chevron(c, p, x + s * .12f, y, s, -1, 0);
                break;
            case "end":
                chevron(c, p, x - s * .12f, y, s, 1, 0);
                chevron(c, p, x + s * .1f, y, s, 1, 0);
                break;
            case "space": {
                P.moveTo(x + s * .18f, y + s * .45f);
                P.lineTo(x + s * .18f, y + s * .62f);
                P.lineTo(x + s * .82f, y + s * .62f);
                P.lineTo(x + s * .82f, y + s * .45f);
                c.drawPath(P, p);
                break;
            }
            case "close": {
                c.drawLine(x + s * .28f, y + s * .28f, x + s * .72f, y + s * .72f, p);
                c.drawLine(x + s * .28f, y + s * .72f, x + s * .72f, y + s * .28f, p);
                break;
            }
            case "pin": {
                P.moveTo(x + s * .35f, y + s * .15f);
                P.lineTo(x + s * .65f, y + s * .15f);
                P.lineTo(x + s * .6f, y + s * .45f);
                P.lineTo(x + s * .74f, y + s * .6f);
                P.lineTo(x + s * .26f, y + s * .6f);
                P.lineTo(x + s * .4f, y + s * .45f);
                P.close();
                c.drawPath(P, filled ? f : p);
                c.drawLine(x + s * .5f, y + s * .6f, x + s * .5f, y + s * .88f, p);
                break;
            }
            case "trash": {
                R.set(x + s * .26f, y + s * .3f, x + s * .74f, y + s * .86f);
                c.drawRoundRect(R, s * .06f, s * .06f, p);
                c.drawLine(x + s * .16f, y + s * .24f, x + s * .84f, y + s * .24f, p);
                c.drawLine(x + s * .4f, y + s * .14f, x + s * .6f, y + s * .14f, p);
                c.drawLine(x + s * .42f, y + s * .44f, x + s * .42f, y + s * .72f, p);
                c.drawLine(x + s * .58f, y + s * .44f, x + s * .58f, y + s * .72f, p);
                break;
            }
            case "edit": {
                P.moveTo(x + s * .2f, y + s * .8f);
                P.lineTo(x + s * .24f, y + s * .62f);
                P.lineTo(x + s * .66f, y + s * .2f);
                P.lineTo(x + s * .8f, y + s * .34f);
                P.lineTo(x + s * .38f, y + s * .76f);
                P.close();
                c.drawPath(P, p);
                break;
            }
            case "undo":
            case "redo": {
                boolean u = name.equals("undo");
                float m = u ? 1 : -1;
                float cx = x + s * .5f;
                R.set(cx - s * .28f, y + s * .3f, cx + s * .3f, y + s * .82f);
                c.drawArc(R, u ? 180 : 0, u ? 200 : -200, false, p);
                float ax = cx - m * s * .28f, ay = y + s * .56f;
                c.drawLine(ax, ay, ax - m * s * .1f, ay - s * .16f, p);
                c.drawLine(ax, ay, ax + m * s * .14f, ay - s * .1f, p);
                break;
            }
            case "mic": {
                R.set(x + s * .38f, y + s * .14f, x + s * .62f, y + s * .58f);
                c.drawRoundRect(R, s * .12f, s * .12f, p);
                R.set(x + s * .26f, y + s * .34f, x + s * .74f, y + s * .72f);
                c.drawArc(R, 0, 180, false, p);
                c.drawLine(x + s * .5f, y + s * .72f, x + s * .5f, y + s * .86f, p);
                break;
            }
            case "logo": {
                float cx = x + s * .5f, cy = y + s * .5f;
                Paint g = new Paint(Paint.ANTI_ALIAS_FLAG);
                g.setColor(0xFF1E6B35);
                c.drawCircle(cx, cy, s * .46f, g);
                g.setColor(0xFFFEBD11);
                c.drawCircle(cx, cy - s * .12f, s * .13f, g);
                g.setColor(0xFFFFFFFF);
                R.set(cx - s * .26f, cy + s * .06f, cx + s * .26f, cy + s * .28f);
                c.drawRoundRect(R, s * .05f, s * .05f, g);
                break;
            }
            case "chat": {
                R.set(x + s * .12f, y + s * .18f, x + s * .88f, y + s * .7f);
                c.drawRoundRect(R, s * .14f, s * .14f, p);
                P.moveTo(x + s * .3f, y + s * .7f);
                P.lineTo(x + s * .26f, y + s * .88f);
                P.lineTo(x + s * .48f, y + s * .7f);
                c.drawPath(P, p);
                c.drawCircle(x + s * .34f, y + s * .44f, s * .045f, f);
                c.drawCircle(x + s * .5f, y + s * .44f, s * .045f, f);
                c.drawCircle(x + s * .66f, y + s * .44f, s * .045f, f);
                break;
            }
            case "qr": {
                float u = s * .1f;
                float[][] fp = {{.14f, .14f}, {.56f, .14f}, {.14f, .56f}};
                for (float[] q : fp) {
                    R.set(x + s * q[0], y + s * q[1], x + s * (q[0] + .3f), y + s * (q[1] + .3f));
                    c.drawRect(R, p);
                    R.set(x + s * (q[0] + .1f), y + s * (q[1] + .1f), x + s * (q[0] + .2f), y + s * (q[1] + .2f));
                    c.drawRect(R, f);
                }
                c.drawRect(x + s * .6f, y + s * .6f, x + s * .6f + u, y + s * .6f + u, f);
                c.drawRect(x + s * .76f, y + s * .76f, x + s * .76f + u, y + s * .76f + u, f);
                c.drawRect(x + s * .6f, y + s * .76f, x + s * .6f + u, y + s * .76f + u, f);
                break;
            }
            case "scan": {
                float a = s * .2f;
                c.drawLine(x + s * .12f, y + s * .12f, x + s * .12f + a, y + s * .12f, p);
                c.drawLine(x + s * .12f, y + s * .12f, x + s * .12f, y + s * .12f + a, p);
                c.drawLine(x + s * .88f, y + s * .12f, x + s * .88f - a, y + s * .12f, p);
                c.drawLine(x + s * .88f, y + s * .12f, x + s * .88f, y + s * .12f + a, p);
                c.drawLine(x + s * .12f, y + s * .88f, x + s * .12f + a, y + s * .88f, p);
                c.drawLine(x + s * .12f, y + s * .88f, x + s * .12f, y + s * .88f - a, p);
                c.drawLine(x + s * .88f, y + s * .88f, x + s * .88f - a, y + s * .88f, p);
                c.drawLine(x + s * .88f, y + s * .88f, x + s * .88f, y + s * .88f - a, p);
                c.drawLine(x + s * .22f, y + s * .5f, x + s * .78f, y + s * .5f, p);
                break;
            }
            case "calc": {
                R.set(x + s * .2f, y + s * .1f, x + s * .8f, y + s * .9f);
                c.drawRoundRect(R, s * .1f, s * .1f, p);
                R.set(x + s * .32f, y + s * .22f, x + s * .68f, y + s * .38f);
                c.drawRect(R, f);
                for (int r = 0; r < 3; r++) {
                    for (int q = 0; q < 3; q++) {
                        c.drawCircle(x + s * (.35f + q * .15f), y + s * (.52f + r * .12f), s * .035f, f);
                    }
                }
                break;
            }
            default:
                break;
        }
    }

    private static void chevron(Canvas c, Paint p, float x, float y, float s, int dx, int dy) {
        float cx = x + s * .5f, cy = y + s * .5f, d = s * .16f;
        if (dx != 0) {
            c.drawLine(cx + dx * d, cy, cx - dx * d, cy - d * 1.6f, p);
            c.drawLine(cx + dx * d, cy, cx - dx * d, cy + d * 1.6f, p);
        } else {
            c.drawLine(cx, cy + dy * d, cx - d * 1.6f, cy - dy * d, p);
            c.drawLine(cx, cy + dy * d, cx + d * 1.6f, cy - dy * d, p);
        }
    }

    private static void star(Path p, float cx, float cy, float r) {
        p.moveTo(cx, cy - r);
        p.quadTo(cx, cy, cx + r, cy);
        p.quadTo(cx, cy, cx, cy + r);
        p.quadTo(cx, cy, cx - r, cy);
        p.quadTo(cx, cy, cx, cy - r);
        p.close();
    }
}
