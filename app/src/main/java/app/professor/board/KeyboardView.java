package app.professor.board;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Draws the keys and handles touches: long-press alternates, space-bar cursor, swipe-delete words. */
public class KeyboardView extends View {

    public interface Listener {
        void onText(String text);
        void onSpecial(int code);
        void onCursor(int dir);
        void onDeleteWord();
        void onFeedback();
    }

    public static final int SPACE_LONG = -20, LANG_LONG = -21;

    private static final int M_NONE = 0, M_CURSOR = 1, M_DELSWIPE = 2;

    private Listener listener;
    private Layouts.KbLayout layout;
    private Theme theme = Theme.get("dark");
    private Typeface font = Typeface.DEFAULT;
    private final float density;
    private float keyH;
    private int shift;
    private String enterLabel = "↵";
    private String spaceLabel = "";
    private boolean preview = true;
    private boolean hints = true;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tmp = new RectF();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private Layouts.Key pressed;
    private int activePointer = -1;
    private float downX, lastX;
    private int mode = M_NONE;
    private int delWords = 0;
    private int repeatCount = 0;

    private List<String> popAlts;
    private final RectF popRect = new RectF();
    private int popSel = -1;
    private float popCell;

    private final Runnable longPress = new Runnable() {
        @Override public void run() { onLongPress(); }
    };

    private final Runnable repeat = new Runnable() {
        @Override public void run() {
            if (pressed != null && pressed.code == Layouts.DEL && mode == M_NONE && listener != null) {
                repeatCount++;
                if (repeatCount > 18) listener.onDeleteWord();
                else listener.onSpecial(Layouts.DEL);
                handler.postDelayed(this, repeatCount > 18 ? 160 : 55);
            }
        }
    };

    public KeyboardView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        keyH = 52 * density;
        txt.setTextAlign(Paint.Align.CENTER);
    }

    private float dp(float v) { return v * density; }

    public void setListener(Listener l) { listener = l; }

    public void setLayout(Layouts.KbLayout l) {
        cancelTouch();
        layout = l;
        requestLayout();
        layoutKeys();
        invalidate();
    }

    public Layouts.KbLayout getLayoutDef() { return layout; }

    public void setTheme(Theme t) { theme = t; invalidate(); }
    public void setFont(Typeface f) { font = f == null ? Typeface.DEFAULT : f; invalidate(); }
    public void setShift(int s) { shift = s; invalidate(); }
    public void setEnterLabel(String s) { enterLabel = s; invalidate(); }
    public void setSpaceLabel(String s) { spaceLabel = s == null ? "" : s; invalidate(); }
    public void setPreview(boolean p) { preview = p; }
    public void setHints(boolean h) { hints = h; invalidate(); }

    public void setKeyHeightDp(int h) {
        keyH = dp(h);
        requestLayout();
    }

    public int desiredHeight() {
        int rows = layout == null ? 4 : layout.rows.size();
        return (int) (rows * keyH + dp(8));
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), desiredHeight());
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        layoutKeys();
    }

    private void layoutKeys() {
        if (layout == null || getWidth() == 0) return;
        float width = getWidth();
        float top = dp(4);
        for (List<Layouts.Key> row : layout.rows) {
            float total = 0;
            for (Layouts.Key k : row) total += k.w;
            float unit = (width - dp(4)) / total;
            float x = dp(2);
            for (Layouts.Key k : row) {
                k.r.set(x, top, x + k.w * unit, top + keyH);
                x += k.w * unit;
            }
            top += keyH;
        }
    }

    private Layouts.Key keyAt(float x, float y) {
        if (layout == null) return null;
        Layouts.Key best = null;
        float bestD = Float.MAX_VALUE;
        for (List<Layouts.Key> row : layout.rows) {
            for (Layouts.Key k : row) {
                float dx = x < k.r.left ? k.r.left - x : (x > k.r.right ? x - k.r.right : 0);
                float dy = y < k.r.top ? k.r.top - y : (y > k.r.bottom ? y - k.r.bottom : 0);
                float d = dx * dx + dy * dy;
                if (d < bestD) {
                    bestD = d;
                    best = k;
                }
            }
        }
        return best;
    }

    private boolean isSpecial(Layouts.Key k) {
        return k.code != 0 && k.code != Layouts.SPACE;
    }

    private String displayText(String s) {
        if (Kurdish.isMark(s)) return "◌" + s;
        if (layout != null && layout.latin && shift > 0) return s.toUpperCase(Locale.ROOT);
        return s;
    }

    private String labelFor(Layouts.Key k) {
        switch (k.code) {
            case Layouts.SHIFT:
                if (layout != null && layout.latin) return shift == 2 ? "⇪" : "⇧";
                return k.label;
            case Layouts.ENTER:
                return enterLabel;
            case Layouts.SPACE:
                return spaceLabel;
            case Layouts.DEL:
                if (mode == M_DELSWIPE && k == pressed) return "⌫ ×" + delWords;
                return "⌫";
            case 0:
                if (layout != null && layout.latin && shift > 0) return k.label.toUpperCase(Locale.ROOT);
                return k.label;
            default:
                return k.label;
        }
    }

    private void drawCentered(Canvas c, String s, float cx, float cy) {
        float base = cy - (txt.descent() + txt.ascent()) / 2f;
        c.drawText(s, cx, base, txt);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawColor(theme.bg);
        if (layout == null) return;
        float gx = dp(2.5f), gy = dp(3.5f), rad = dp(7);
        txt.setTypeface(font);
        for (List<Layouts.Key> row : layout.rows) {
            for (Layouts.Key k : row) {
                boolean special = isSpecial(k);
                int col;
                if (k == pressed && popAlts == null) col = theme.keyPressed;
                else if (k.code == Layouts.ENTER) col = theme.enterBg;
                else if (special) col = theme.special;
                else col = theme.key;
                if (k.code == Layouts.SHIFT && shift > 0 && layout.latin) col = theme.accent;
                tmp.set(k.r.left + gx, k.r.top + gy, k.r.right - gx, k.r.bottom - gy);
                fill.setColor(col);
                canvas.drawRoundRect(tmp, rad, rad, fill);

                String label = labelFor(k);
                int tc = k.code == Layouts.ENTER ? theme.enterText : (special ? theme.specialText : theme.text);
                if (k.code == Layouts.SHIFT && shift > 0 && layout.latin) tc = theme.bg;
                txt.setColor(k.code == Layouts.SPACE ? theme.subText : tc);
                int len = label.codePointCount(0, label.length());
                float size;
                if (k.code == Layouts.SPACE) size = keyH * 0.25f;
                else if (len <= 1) size = keyH * 0.44f;
                else if (len <= 3) size = keyH * 0.31f;
                else size = keyH * 0.24f;
                txt.setTextSize(size);
                drawCentered(canvas, label, tmp.centerX(), tmp.centerY());

                if (hints && k.code == 0 && k.alts.length > 0) {
                    txt.setTextSize(keyH * 0.19f);
                    txt.setColor(theme.subText);
                    canvas.drawText(displayText(k.alts[0]), tmp.right - dp(7), tmp.top + keyH * 0.24f, txt);
                }
            }
        }

        // key preview bubble
        if (preview && pressed != null && popAlts == null && pressed.code == 0 && mode == M_NONE) {
            float bw = Math.max(pressed.r.width(), dp(42)) * 1.1f;
            float bh = keyH * 1.05f;
            float left = pressed.r.centerX() - bw / 2f;
            left = Math.max(dp(2), Math.min(left, getWidth() - bw - dp(2)));
            float top = pressed.r.top - bh;
            if (top < 0) top = 0;
            tmp.set(left, top, left + bw, top + bh);
            fill.setColor(theme.popupBg);
            canvas.drawRoundRect(tmp, rad, rad, fill);
            txt.setColor(theme.text);
            txt.setTextSize(keyH * 0.55f);
            drawCentered(canvas, labelFor(pressed), tmp.centerX(), tmp.centerY());
        }

        // long-press popup
        if (popAlts != null) {
            fill.setColor(theme.popupBg);
            tmp.set(popRect);
            canvas.drawRoundRect(tmp, rad, rad, fill);
            for (int i = 0; i < popAlts.size(); i++) {
                float l = popRect.left + i * popCell;
                tmp.set(l + dp(2), popRect.top + dp(2), l + popCell - dp(2), popRect.bottom - dp(2));
                if (i == popSel) {
                    fill.setColor(theme.accent);
                    canvas.drawRoundRect(tmp, rad, rad, fill);
                }
                txt.setColor(i == popSel ? theme.bg : theme.text);
                txt.setTextSize(keyH * 0.42f);
                drawCentered(canvas, displayText(popAlts.get(i)), tmp.centerX(), tmp.centerY());
            }
        }
    }

    // ───────────────────────── touch ─────────────────────────

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN: {
                int idx = e.getActionIndex();
                activePointer = e.getPointerId(idx);
                startTouch(e.getX(idx), e.getY(idx));
                return true;
            }
            case MotionEvent.ACTION_POINTER_DOWN: {
                // fast typing: the previous finger's key is typed immediately
                if (pressed != null && popAlts == null && mode == M_NONE && pressed.code != Layouts.DEL) {
                    Layouts.Key k = pressed;
                    clearTimers();
                    pressed = null;
                    fire(k);
                } else {
                    cancelTouch();
                }
                int idx = e.getActionIndex();
                activePointer = e.getPointerId(idx);
                startTouch(e.getX(idx), e.getY(idx));
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                int idx = e.findPointerIndex(activePointer);
                if (idx >= 0) moveTouch(e.getX(idx), e.getY(idx));
                return true;
            }
            case MotionEvent.ACTION_POINTER_UP: {
                int idx = e.getActionIndex();
                if (e.getPointerId(idx) == activePointer) {
                    endTouch(e.getX(idx));
                    activePointer = -1;
                }
                return true;
            }
            case MotionEvent.ACTION_UP: {
                int idx = e.findPointerIndex(activePointer);
                if (idx >= 0) endTouch(e.getX(idx));
                activePointer = -1;
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                cancelTouch();
                return true;
            default:
                return true;
        }
    }

    private void clearTimers() {
        handler.removeCallbacks(longPress);
        handler.removeCallbacks(repeat);
    }

    private void cancelTouch() {
        clearTimers();
        pressed = null;
        popAlts = null;
        popSel = -1;
        mode = M_NONE;
        delWords = 0;
        invalidate();
    }

    private void startTouch(float x, float y) {
        Layouts.Key k = keyAt(x, y);
        if (k == null) return;
        pressed = k;
        downX = x;
        lastX = x;
        mode = M_NONE;
        delWords = 0;
        repeatCount = 0;
        popAlts = null;
        if (listener != null) listener.onFeedback();
        if (k.code == Layouts.DEL) {
            if (listener != null) listener.onSpecial(Layouts.DEL);
            handler.postDelayed(repeat, 420);
        } else {
            handler.postDelayed(longPress, 330);
        }
        invalidate();
    }

    private void moveTouch(float x, float y) {
        if (popAlts != null) {
            int n = popAlts.size();
            int idx = (int) ((x - popRect.left) / popCell);
            if (idx < 0) idx = 0;
            if (idx >= n) idx = n - 1;
            if (pressed != null && y > pressed.r.bottom + keyH) idx = -1;
            if (idx != popSel) {
                popSel = idx;
                invalidate();
            }
            return;
        }
        if (pressed == null) return;
        if (pressed.code == Layouts.SPACE) {
            if (mode == M_NONE && Math.abs(x - downX) > dp(16)) {
                mode = M_CURSOR;
                handler.removeCallbacks(longPress);
                lastX = x;
            }
            if (mode == M_CURSOR && listener != null) {
                float step = dp(11);
                while (x - lastX > step) { listener.onCursor(1); lastX += step; }
                while (lastX - x > step) { listener.onCursor(-1); lastX -= step; }
            }
            return;
        }
        if (pressed.code == Layouts.DEL) {
            if (downX - x > dp(24)) {
                if (mode != M_DELSWIPE) {
                    mode = M_DELSWIPE;
                    handler.removeCallbacks(repeat);
                }
                int n = (int) ((downX - x) / dp(40)) + 1;
                if (n != delWords) {
                    delWords = n;
                    invalidate();
                }
            }
            return;
        }
        Layouts.Key k = keyAt(x, y);
        if (k != null && k != pressed) {
            pressed = k;
            handler.removeCallbacks(longPress);
            handler.postDelayed(longPress, 330);
            invalidate();
        }
    }

    private void endTouch(float x) {
        clearTimers();
        if (popAlts != null) {
            if (popSel >= 0 && popSel < popAlts.size() && listener != null) listener.onText(popAlts.get(popSel));
            popAlts = null;
            popSel = -1;
            pressed = null;
            invalidate();
            return;
        }
        Layouts.Key k = pressed;
        int m = mode;
        int words = delWords;
        pressed = null;
        mode = M_NONE;
        delWords = 0;
        invalidate();
        if (k == null || listener == null) return;
        if (m == M_CURSOR) return;
        if (m == M_DELSWIPE) {
            for (int i = 0; i < words; i++) listener.onDeleteWord();
            return;
        }
        if (k.code == Layouts.DEL) return; // already handled on touch-down
        fire(k);
    }

    private void fire(Layouts.Key k) {
        if (listener == null) return;
        if (k.code != 0) listener.onSpecial(k.code);
        else listener.onText(k.text);
    }

    private void onLongPress() {
        if (pressed == null || mode != M_NONE || listener == null) return;
        if (pressed.code == Layouts.SPACE) {
            cancelTouch();
            listener.onSpecial(SPACE_LONG);
            return;
        }
        if (pressed.code == Layouts.LANG || pressed.code == Layouts.EMOJI) {
            cancelTouch();
            listener.onSpecial(LANG_LONG);
            return;
        }
        if (pressed.alts == null || pressed.alts.length == 0) return;
        popAlts = new ArrayList<>();
        for (String a : pressed.alts) {
            popAlts.add(layout != null && layout.latin && shift > 0 ? a.toUpperCase(Locale.ROOT) : a);
        }
        popCell = Math.max(pressed.r.width(), dp(40));
        float w = popCell * popAlts.size();
        if (w > getWidth() - dp(4)) {
            popCell = (getWidth() - dp(4)) / popAlts.size();
            w = popCell * popAlts.size();
        }
        float left = pressed.r.centerX() - popCell / 2f;
        // keep the first alternate right above the finger when possible
        left = Math.max(dp(2), Math.min(left, getWidth() - w - dp(2)));
        float top = pressed.r.top - keyH;
        if (top < 0) top = 0;
        popRect.set(left, top, left + w, top + keyH * 0.95f);
        popSel = 0;
        listener.onFeedback();
        invalidate();
    }
}
