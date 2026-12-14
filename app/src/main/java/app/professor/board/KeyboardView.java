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

/** Draws the keys and handles touches: long-press alternates, menus, space-bar cursor, swipe-delete words. */
public class KeyboardView extends View {

    public interface Listener {
        void onText(String text);
        void onSpecial(int code);
        void onCursor(int dir);
        void onDeleteWord();
        void onFeedback();
        void onEditTap(Layouts.Key k);
    }

    public interface MenuListener {
        void onPick(int index);
    }

    /** Long-press codes sent to the listener. */
    public static final int SPACE_LONG = -20, SYM_LONG = -21, LANG_LONG = -22, ENTER_LONG = -23, MIC_LONG = -24;

    private static final int M_NONE = 0, M_CURSOR = 1, M_DELSWIPE = 2;

    private Listener listener;
    private Layouts.KbLayout layout;
    private Theme theme = Theme.get("light");
    private Typeface font = Typeface.DEFAULT;
    private final float density;
    private float keyH;
    private int shift;
    private String enterIcon = "enter";
    private String spaceLabel = "";
    private boolean preview = true;
    private boolean hints = true;
    private String shape = "round";
    private float labelScale = 1f;
    private int weight = 400;
    private float gapScale = 1f;
    private boolean editMode;
    private boolean interactive = true;
    private Layouts.Key selectedKey;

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

    // long-press alternates
    private List<String> popAlts;
    private final RectF popRect = new RectF();
    private int popSel = -1;
    private float popCell;

    // vertical menu (languages)
    private List<String> menuItems;
    private MenuListener menuListener;
    private final RectF menuRect = new RectF();
    private float menuRowH;
    private int menuSel = -1;
    private boolean menuFromLongPress;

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
        keyH = 54 * density;
        txt.setTextAlign(Paint.Align.CENTER);
    }

    private float dp(float v) { return v * density; }

    public void setListener(Listener l) { listener = l; }

    public void setLayout(Layouts.KbLayout l) {
        cancelTouch();
        closeMenu();
        layout = l;
        requestLayout();
        layoutKeys();
        invalidate();
    }

    public void setTheme(Theme t) { theme = t; invalidate(); }
    public void setFont(Typeface f) { font = f == null ? Typeface.DEFAULT : f; invalidate(); }
    public void setShift(int s) { shift = s; invalidate(); }
    public void setEnterIcon(String s) { enterIcon = s; invalidate(); }
    public void setSpaceLabel(String s) { spaceLabel = s == null ? "" : s; invalidate(); }
    public void setPreview(boolean p) { preview = p; }
    public void setHints(boolean h) { hints = h; invalidate(); }
    /** A non-interactive copy is used as a small preview picture. */
    public void setInteractive(boolean on) {
        interactive = on;
    }

    public void setEditMode(boolean on, Layouts.Key sel) {
        editMode = on;
        selectedKey = sel;
        invalidate();
    }

    public void setShape(String s) { shape = s == null ? "round" : s; invalidate(); }
    public void setLabelScale(float f) { labelScale = f; invalidate(); }
    public void setWeight(int w) { weight = w; invalidate(); }
    public void setGapScale(float g) { gapScale = g; invalidate(); }

    public void setKeyHeightDp(float h) {
        keyH = dp(h);
        requestLayout();
    }

    public int desiredHeight() {
        int rows = layout == null ? 4 : layout.rows.size();
        return (int) (rows * keyH + dp(10));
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
        float top = dp(5);
        for (List<Layouts.Key> row : layout.rows) {
            float total = 0;
            for (Layouts.Key k : row) total += k.w;
            float unit = (width - dp(6)) / total;
            float x = dp(3);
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
                if (k.code == Layouts.PAD) continue;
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
        if (layout != null && layout.latin && shift > 0) return Layouts.upper(layout.lang, s);
        return s;
    }

    private String letterLabel(Layouts.Key k) {
        if (k.code == Layouts.DEL && mode == M_DELSWIPE && k == pressed) {
            return Kurdish.toKuDigits("×" + delWords);
        }
        if (k.code == 0 && layout != null && layout.latin && shift > 0) return Layouts.upper(layout.lang, k.label);
        return k.label;
    }

    private void drawText(Canvas c, String s, float cx, float cy, float size, int color) {
        txt.setTextSize(size);
        txt.setColor(color);
        float w = txt.measureText(s);
        float max = size * 4.2f;
        if (w > max && s.length() > 2) txt.setTextSize(size * max / w);
        float base = cy - (txt.descent() + txt.ascent()) / 2f;
        c.drawText(s, cx, base, txt);
    }

    /** Draws a key in the chosen key style. */
    private void styledKey(Canvas c, RectF r, int color, boolean pressedKey) {
        switch (shape) {
            case "flat":
                if (pressedKey) {
                    fill.setColor(color);
                    c.drawRoundRect(r, dp(8), dp(8), fill);
                }
                return;
            case "outline": {
                if (pressedKey) {
                    fill.setColor(color);
                    c.drawRoundRect(r, dp(8), dp(8), fill);
                }
                Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
                st.setStyle(Paint.Style.STROKE);
                st.setStrokeWidth(dp(1.3f));
                st.setColor(theme.subText);
                c.drawRoundRect(r, dp(8), dp(8), st);
                return;
            }
            case "square":
                keyShape(c, r, color, dp(2));
                return;
            case "pill":
                keyShape(c, r, color, Math.min(r.height(), r.width()) / 2f);
                return;
            case "bubble": {
                float d = Math.min(r.width(), r.height());
                RectF b = new RectF(r.centerX() - r.width() / 2f, r.centerY() - d / 2f, r.centerX() + r.width() / 2f, r.centerY() + d / 2f);
                keyShape(c, b, color, d / 2f);
                return;
            }
            default:
                keyShape(c, r, color, dp(8));
        }
    }

    private void keyShape(Canvas c, RectF r, int color, float rad) {
        if ((theme.shadow >>> 24) != 0) {
            fill.setColor(theme.shadow);
            tmp.set(r.left, r.top + dp(1.3f), r.right, r.bottom + dp(1.3f));
            c.drawRoundRect(tmp, rad, rad, fill);
        }
        fill.setColor(color);
        c.drawRoundRect(r, rad, rad, fill);
    }

    private final RectF keyR = new RectF();

    @Override
    protected void onDraw(Canvas canvas) {
        if (layout == null) return;
        float gx = dp(3f) * gapScale, gy = dp(4.5f) * gapScale, rad = dp(8);
        txt.setTypeface(font);
        boolean variable = false;
        try {
            variable = txt.setFontVariationSettings("'wght' " + weight);
        } catch (Exception ignored) {
        }
        txt.setFakeBoldText(!variable && weight >= 600);
        for (List<Layouts.Key> row : layout.rows) {
            for (Layouts.Key k : row) {
                if (k.code == Layouts.PAD) continue;
                boolean special = isSpecial(k);
                int col;
                if (k == pressed && popAlts == null && menuItems == null) col = special ? theme.keyPressed : theme.keyPressed;
                else if (k.code == Layouts.ENTER) col = theme.enterBg;
                else if (special) col = theme.special;
                else col = theme.key;
                if (k.code == Layouts.SHIFT && shift > 0 && layout.latin) col = theme.key;
                if (k.num && theme.numKey != 0 && k != pressed) col = theme.numKey;
                if (editMode && k == selectedKey) col = theme.accent;
                keyR.set(k.r.left + gx, k.r.top + gy, k.r.right - gx, k.r.bottom - gy);
                styledKey(canvas, keyR, col, k == pressed && popAlts == null && menuItems == null);

                int tc = k.code == Layouts.ENTER ? theme.enterText : (special ? theme.specialText : theme.text);
                float cx = keyR.centerX();
                float cy = keyR.centerY();
                float isz = Math.min(keyR.height(), keyR.width()) * 0.5f;

                switch (k.code) {
                    case Layouts.SHIFT:
                        if (layout.latin) {
                            String ic = shift == 2 ? "caps" : "shift";
                            Icons.draw(canvas, ic, cx - isz / 2, cy - isz / 2, isz,
                                    shift > 0 ? theme.accent : tc, shift > 0);
                        } else {
                            drawText(canvas, k.label, cx, cy, keyH * 0.3f, tc);
                        }
                        break;
                    case Layouts.DEL:
                        if (mode == M_DELSWIPE && k == pressed) drawText(canvas, letterLabel(k), cx, cy, keyH * 0.32f, tc);
                        else Icons.draw(canvas, "del", cx - isz / 2, cy - isz / 2, isz, tc, false);
                        break;
                    case Layouts.ENTER:
                        Icons.draw(canvas, enterIcon, cx - isz / 2, cy - isz / 2, isz, tc, false);
                        break;
                    case Layouts.LANG:
                        Icons.draw(canvas, "globe", cx - isz / 2, cy - isz / 2 + dp(2), isz, tc, false);
                        break;
                    case Layouts.SPACE: {
                        txt.setTextSize(keyH * 0.27f);
                        float sw = txt.measureText(spaceLabel);
                        float maxW = keyR.width() * 0.85f;
                        if (sw > maxW) txt.setTextSize(keyH * 0.27f * maxW / sw);
                        txt.setColor(theme.subText);
                        canvas.drawText(spaceLabel, cx, cy + dp(1) - (txt.descent() + txt.ascent()) / 2f, txt);
                        break;
                    }
                    case Layouts.SYM:
                    case Layouts.ABC:
                    case Layouts.SYM2:
                        drawText(canvas, k.label, cx, cy + dp(3), keyH * 0.3f, tc);
                        break;
                    default: {
                        String label = letterLabel(k);
                        int len = label.codePointCount(0, label.length());
                        float size = (len <= 1 ? keyH * 0.46f : (len <= 3 ? keyH * 0.32f : keyH * 0.24f)) * labelScale;
                        boolean hasHint = hints && k.alts.length > 0;
                        drawText(canvas, label, cx, cy + (hasHint ? dp(3.5f) : 0), size, tc);
                        if (hasHint) {
                            drawText(canvas, displayText(k.alts[0]), cx, keyR.top + keyH * 0.17f, keyH * 0.2f, theme.subText);
                        }
                        break;
                    }
                }
                if (hints && k.hintIcon != null) {
                    float hs = keyH * 0.24f;
                    Icons.draw(canvas, k.hintIcon, keyR.left + dp(4), keyR.top + dp(3), hs, theme.subText, false);
                }
            }
        }

        // key preview bubble
        if (preview && pressed != null && popAlts == null && menuItems == null && pressed.code == 0 && mode == M_NONE) {
            float bw = Math.max(pressed.r.width(), dp(44)) * 1.08f;
            float bh = keyH * 1.08f;
            float left = pressed.r.centerX() - bw / 2f;
            left = Math.max(dp(2), Math.min(left, getWidth() - bw - dp(2)));
            float top = pressed.r.top - bh + dp(4);
            if (top < 0) top = 0;
            tmp.set(left, top, left + bw, top + bh);
            RectF b = new RectF(tmp);
            keyShape(canvas, b, theme.popupBg, rad);
            drawText(canvas, displayText(pressed.text.isEmpty() ? pressed.label : pressed.text),
                    b.centerX(), b.centerY(), keyH * 0.56f, theme.text);
        }

        // long-press alternates
        if (popAlts != null) {
            RectF b = new RectF(popRect);
            keyShape(canvas, b, theme.popupBg, rad);
            for (int i = 0; i < popAlts.size(); i++) {
                float l = popRect.left + i * popCell;
                tmp.set(l + dp(3), popRect.top + dp(3), l + popCell - dp(3), popRect.bottom - dp(3));
                if (i == popSel) {
                    fill.setColor(theme.accent);
                    canvas.drawRoundRect(tmp, rad, rad, fill);
                }
                drawText(canvas, displayText(popAlts.get(i)), tmp.centerX(), tmp.centerY(), keyH * 0.42f,
                        i == popSel ? 0xFFFFFFFF : theme.text);
            }
        }

        // vertical menu
        if (menuItems != null) {
            fill.setColor(0x33000000);
            canvas.drawRect(0, 0, getWidth(), getHeight(), fill);
            RectF b = new RectF(menuRect);
            keyShape(canvas, b, theme.popupBg, dp(14));
            for (int i = 0; i < menuItems.size(); i++) {
                float t = menuRect.top + dp(6) + i * menuRowH;
                tmp.set(menuRect.left + dp(6), t, menuRect.right - dp(6), t + menuRowH);
                if (i == menuSel) {
                    fill.setColor(theme.keyPressed);
                    canvas.drawRoundRect(tmp, dp(10), dp(10), fill);
                }
                String s = menuItems.get(i);
                boolean action = s.startsWith("+") || s.startsWith("⌨");
                drawText(canvas, s, tmp.centerX(), tmp.centerY(), keyH * (action ? 0.3f : 0.36f),
                        action ? theme.subText : theme.text);
            }
        }
    }

    // ───────────────────────── menu ─────────────────────────

    public void showMenu(List<String> items, MenuListener l, boolean fromLongPress) {
        menuItems = new ArrayList<>(items);
        menuListener = l;
        menuFromLongPress = fromLongPress;
        menuSel = -1;
        menuRowH = Math.min(keyH * 0.95f, (getHeight() - dp(16)) / Math.max(1, items.size()));
        float w = Math.min(getWidth() * 0.62f, dp(300));
        float h = menuRowH * items.size() + dp(12);
        float left = (getWidth() - w) / 2f;
        float top = Math.max(dp(4), (getHeight() - h) / 2f);
        menuRect.set(left, top, left + w, top + h);
        invalidate();
    }

    public boolean menuOpen() {
        return menuItems != null;
    }

    private void closeMenu() {
        menuItems = null;
        menuListener = null;
        menuSel = -1;
        invalidate();
    }

    private int menuIndexAt(float x, float y) {
        if (menuItems == null || !menuRect.contains(x, y)) return -1;
        int i = (int) ((y - menuRect.top - dp(6)) / menuRowH);
        return i >= 0 && i < menuItems.size() ? i : -1;
    }

    private void pickMenu(int i) {
        MenuListener l = menuListener;
        closeMenu();
        if (l != null && i >= 0) l.onPick(i);
    }

    // ───────────────────────── touch ─────────────────────────

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!interactive) return false;
        int action = e.getActionMasked();
        if (menuItems != null) {
            int idx = e.getActionIndex();
            float x = e.getX(idx), y = e.getY(idx);
            switch (action) {
                case MotionEvent.ACTION_DOWN:
                    menuFromLongPress = false;
                    menuSel = menuIndexAt(x, y);
                    if (menuSel < 0) closeMenu();
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    int i = menuIndexAt(e.getX(), e.getY());
                    if (i != menuSel) {
                        menuSel = i;
                        invalidate();
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP: {
                    int i = menuIndexAt(e.getX(), e.getY());
                    if (i >= 0) pickMenu(i);
                    else if (!menuFromLongPress) closeMenu();
                    menuFromLongPress = false;
                    return true;
                }
                case MotionEvent.ACTION_CANCEL:
                    closeMenu();
                    return true;
                default:
                    return true;
            }
        }
        switch (action) {
            case MotionEvent.ACTION_DOWN: {
                int idx = e.getActionIndex();
                activePointer = e.getPointerId(idx);
                startTouch(e.getX(idx), e.getY(idx));
                return true;
            }
            case MotionEvent.ACTION_POINTER_DOWN: {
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
                    endTouch();
                    activePointer = -1;
                }
                return true;
            }
            case MotionEvent.ACTION_UP: {
                int idx = e.findPointerIndex(activePointer);
                if (idx >= 0) endTouch();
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
        if (editMode) {
            invalidate();
            return;
        }
        if (k.code == Layouts.DEL) {
            if (listener != null) listener.onSpecial(Layouts.DEL);
            handler.postDelayed(repeat, 420);
        } else {
            handler.postDelayed(longPress, 330);
        }
        invalidate();
    }

    private void moveTouch(float x, float y) {
        if (editMode) {
            Layouts.Key k = keyAt(x, y);
            if (k != null && k != pressed) {
                pressed = k;
                invalidate();
            }
            return;
        }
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
                invalidate();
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

    private void endTouch() {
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
        if (editMode) {
            listener.onEditTap(k);
            return;
        }
        if (m == M_CURSOR) return;
        if (m == M_DELSWIPE) {
            for (int i = 0; i < words; i++) listener.onDeleteWord();
            return;
        }
        if (k.code == Layouts.DEL) return;
        fire(k);
    }

    private void fire(Layouts.Key k) {
        if (listener == null) return;
        if (k.code != 0) listener.onSpecial(k.code);
        else listener.onText(k.text);
    }

    private void longAction(int code) {
        clearTimers();
        pressed = null;
        mode = M_NONE;
        invalidate();
        listener.onFeedback();
        listener.onSpecial(code);
    }

    private void onLongPress() {
        if (editMode || pressed == null || mode != M_NONE || listener == null) return;
        switch (pressed.code) {
            case Layouts.SPACE: longAction(SPACE_LONG); return;
            case Layouts.SYM: longAction(SYM_LONG); return;
            case Layouts.LANG: longAction(LANG_LONG); return;
            case Layouts.ENTER: longAction(ENTER_LONG); return;
            default: break;
        }
        if ("mic".equals(pressed.hintIcon)) {
            longAction(MIC_LONG);
            return;
        }
        if (pressed.alts == null || pressed.alts.length == 0) return;
        popAlts = new ArrayList<>();
        for (String a : pressed.alts) {
            popAlts.add(layout != null && layout.latin && shift > 0 ? Layouts.upper(layout.lang, a) : a);
        }
        popCell = Math.max(pressed.r.width(), dp(40));
        float w = popCell * popAlts.size();
        if (w > getWidth() - dp(4)) {
            popCell = (getWidth() - dp(4)) / popAlts.size();
            w = popCell * popAlts.size();
        }
        float left = pressed.r.centerX() - popCell / 2f;
        left = Math.max(dp(2), Math.min(left, getWidth() - w - dp(2)));
        float top = pressed.r.top - keyH + dp(2);
        if (top < 0) top = 0;
        popRect.set(left, top, left + w, top + keyH * 0.95f);
        popSel = 0;
        listener.onFeedback();
        invalidate();
    }
}
