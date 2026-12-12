package app.professor.board;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.inputmethodservice.InputMethodService;
import android.media.AudioManager;
import android.os.PersistableBundle;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

public class ProfessorIME extends InputMethodService implements KeyboardView.Listener {

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private LinearLayout root;
    private LinearLayout strip;
    private FrameLayout area;
    private KeyboardView kv;
    private View panel;

    private Theme theme;
    private Typeface font = Typeface.DEFAULT;
    private Dict dict;
    private ClipStore clips;
    private ClipboardManager cm;
    private ClipboardManager.OnPrimaryClipChangedListener clipListener;
    private Vibrator vib;
    private AudioManager am;

    private final List<String> langs = new ArrayList<>();
    private String lang = "so";
    private Layouts.KbLayout base, cur;
    private int shift = 0;
    private long lastShiftTime = 0;
    private long lastSpaceTime = 0;
    private boolean numberMode, incognito, latinField, translit, autoSpaced, forceTools, selMode;
    private final StringBuilder latinBuf = new StringBuilder();
    private final List<String> suggestions = new ArrayList<>();
    private String curWord = "";
    private final Map<String, String> shortcuts = new HashMap<>();

    // prefs
    private boolean pSuggest, pLearn, pAutoR, pAutoCap, pDouble, pKuDigits, pShortcuts, pClip,
            pVibrate, pSound, pPreview, pNumRow, pHints, pSmartLang;
    private int pVibMs, pKeyH, pOneHand;

    // ───────────────────────── lifecycle ─────────────────────────

    @Override
    public void onCreate() {
        super.onCreate();
        dict = new Dict(this);
        clips = new ClipStore(this);
        vib = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        try {
            font = Typeface.createFromAsset(getAssets(), "fonts/Vazirmatn.ttf");
        } catch (Exception e) {
            font = Typeface.DEFAULT;
        }
        cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        clipListener = () -> {
            if (!pClip || cm == null) return;
            try {
                ClipData cd = cm.getPrimaryClip();
                if (cd == null || cd.getItemCount() == 0) return;
                if (cd.getDescription() != null) {
                    PersistableBundle ex = cd.getDescription().getExtras();
                    if (ex != null && ex.getBoolean("android.content.extra.IS_SENSITIVE", false)) return;
                }
                CharSequence t = cd.getItemAt(0).coerceToText(this);
                if (t != null && t.length() > 0) clips.add(t.toString());
            } catch (Exception ignored) {
            }
        };
        if (cm != null) cm.addPrimaryClipChangedListener(clipListener);
        loadPrefs();
    }

    @Override
    public void onDestroy() {
        if (cm != null && clipListener != null) cm.removePrimaryClipChangedListener(clipListener);
        if (dict != null) dict.save();
        super.onDestroy();
    }

    private void loadPrefs() {
        theme = Theme.get(Prefs.s(this, Prefs.THEME, "dark"));
        pSuggest = Prefs.b(this, Prefs.SUGGEST, true);
        pLearn = Prefs.b(this, Prefs.LEARN, true);
        pAutoR = Prefs.b(this, Prefs.AUTO_R, true);
        pAutoCap = Prefs.b(this, Prefs.AUTO_CAP, true);
        pDouble = Prefs.b(this, Prefs.DOUBLE_SPACE, true);
        pKuDigits = Prefs.b(this, Prefs.KU_DIGITS, false);
        pShortcuts = Prefs.b(this, Prefs.SHORTCUTS_ON, true);
        pClip = Prefs.b(this, Prefs.CLIP_ON, true);
        pVibrate = Prefs.b(this, Prefs.VIBRATE, true);
        pSound = Prefs.b(this, Prefs.SOUND, false);
        pPreview = Prefs.b(this, Prefs.PREVIEW, true);
        pNumRow = Prefs.b(this, Prefs.NUM_ROW, false);
        pHints = Prefs.b(this, Prefs.HINTS, true);
        pSmartLang = Prefs.b(this, Prefs.SMART_LANG, true);
        pVibMs = Prefs.i(this, Prefs.VIB_MS, 18);
        pKeyH = Prefs.i(this, Prefs.KEY_H, 54);
        pOneHand = Prefs.i(this, Prefs.ONE_HAND, 0);
        translit = Prefs.b(this, Prefs.TRANSLIT, false);

        langs.clear();
        if (Prefs.b(this, Prefs.LANG_SO, true)) langs.add("so");
        if (Prefs.b(this, Prefs.LANG_KU, true)) langs.add("ku");
        if (Prefs.b(this, Prefs.LANG_EN, true)) langs.add("en");
        if (Prefs.b(this, Prefs.LANG_AR, false)) langs.add("ar");
        if (langs.isEmpty()) langs.add("so");
        String last = Prefs.s(this, Prefs.LAST_LANG, langs.get(0));
        lang = langs.contains(last) ? last : langs.get(0);
        if (translit && !Layouts.isLatin(lang)) translit = false;

        shortcuts.clear();
        String sc = Prefs.s(this, Prefs.SHORTCUTS, Prefs.DEFAULT_SHORTCUTS);
        for (String line : sc.split("\n")) {
            int t = line.indexOf('\t');
            if (t > 0 && t < line.length() - 1) shortcuts.put(line.substring(0, t), line.substring(t + 1));
        }
        if (dict != null) dict.syncGeneration();
    }

    @Override
    public boolean onEvaluateFullscreenMode() {
        return false;
    }

    @Override
    public View onCreateInputView() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);

        strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(strip, new LinearLayout.LayoutParams(MATCH, dp(46)));

        area = new FrameLayout(this);
        root.addView(area, new LinearLayout.LayoutParams(MATCH, WRAP));

        kv = new KeyboardView(this);
        kv.setListener(this);
        area.addView(kv, new FrameLayout.LayoutParams(MATCH, WRAP));

        applyLook();
        buildBase();
        return root;
    }

    private void applyLook() {
        if (kv == null) return;
        root.setBackgroundColor(theme.bg);
        kv.setTheme(theme);
        kv.setFont(font);
        kv.setKeyHeightDp(pKeyH);
        kv.setPreview(pPreview);
        kv.setHints(pHints);
        applyOneHand();
    }

    private void applyOneHand() {
        if (area == null) return;
        int side = (int) (getResources().getDisplayMetrics().widthPixels * 0.17f);
        if (pOneHand == 1) area.setPadding(side, 0, 0, 0);        // keys on the right
        else if (pOneHand == 2) area.setPadding(0, 0, side, 0);   // keys on the left
        else area.setPadding(0, 0, 0, 0);
        area.setBackgroundColor(theme.bg);
        area.requestLayout();
    }

    @Override
    public void onStartInputView(EditorInfo ei, boolean restarting) {
        super.onStartInputView(ei, restarting);
        loadPrefs();
        if (kv == null) return;
        closePanelSilently();
        latinBuf.setLength(0);
        shift = 0;
        forceTools = false;
        selMode = false;

        int cls = ei.inputType & InputType.TYPE_MASK_CLASS;
        int var = ei.inputType & InputType.TYPE_MASK_VARIATION;
        numberMode = cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE
                || cls == InputType.TYPE_CLASS_DATETIME;
        boolean pwd = (cls == InputType.TYPE_CLASS_TEXT && (var == InputType.TYPE_TEXT_VARIATION_PASSWORD
                || var == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                || var == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD))
                || (cls == InputType.TYPE_CLASS_NUMBER && var == InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        boolean noLearn = (ei.imeOptions & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0;
        incognito = pwd || noLearn;
        latinField = cls == InputType.TYPE_CLASS_TEXT && (pwd
                || var == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                || var == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
                || var == InputType.TYPE_TEXT_VARIATION_URI);

        applyLook();
        buildBase();
        kv.setEnterLabel(enterLabel(ei));
        updateShiftAuto();
        refreshSuggestions();
    }

    @Override
    public void onFinishInputView(boolean finishingInput) {
        super.onFinishInputView(finishingInput);
        InputConnection ic = getCurrentInputConnection();
        if (latinBuf.length() > 0 && ic != null) ic.finishComposingText();
        latinBuf.setLength(0);
        if (dict != null) dict.save();
    }

    @Override
    public void onUpdateSelection(int oldSelStart, int oldSelEnd, int newSelStart, int newSelEnd,
                                  int candStart, int candEnd) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candStart, candEnd);
        if (latinBuf.length() > 0 && (candStart < 0 || newSelStart != candEnd || newSelStart != newSelEnd)) {
            InputConnection ic = getCurrentInputConnection();
            if (ic != null) ic.finishComposingText();
            latinBuf.setLength(0);
        }
        refreshSuggestions();
        updateShiftAuto();
    }

    // ───────────────────────── layouts ─────────────────────────

    private void buildBase() {
        if (kv == null) return;
        String l = lang;
        if (latinField && pSmartLang && !Layouts.isLatin(l)) {
            l = "en";
            for (String x : langs) if (Layouts.isLatin(x)) { l = x; break; }
        }
        base = Layouts.forLang(l, pNumRow, pKuDigits);
        if (translit && base.latin && !latinField) base.spaceName = "Latin ← کوردی";
        if (numberMode) setLayout(Layouts.numpad(base));
        else setLayout(base);
    }

    private void setLayout(Layouts.KbLayout l) {
        cur = l;
        kv.setLayout(l);
        kv.setShift(l.latin ? shift : 0);
        kv.setSpaceLabel(l.spaceName);
        if (panel != null) {
            ViewGroup.LayoutParams lp = panel.getLayoutParams();
            lp.height = kv.desiredHeight();
            panel.setLayoutParams(lp);
        }
    }

    private boolean kurdishScript() {
        return base != null && !base.latin;
    }

    private String enterLabel(EditorInfo ei) {
        if ((ei.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0) return "↵";
        switch (ei.imeOptions & EditorInfo.IME_MASK_ACTION) {
            case EditorInfo.IME_ACTION_GO: return "➜";
            case EditorInfo.IME_ACTION_NEXT: return "⇥";
            case EditorInfo.IME_ACTION_PREVIOUS: return "⇤";
            case EditorInfo.IME_ACTION_SEARCH: return "🔍";
            case EditorInfo.IME_ACTION_SEND: return "➤";
            case EditorInfo.IME_ACTION_DONE: return "✓";
            default: return "↵";
        }
    }

    // ───────────────────────── key handling ─────────────────────────

    @Override
    public void onFeedback() {
        if (pVibrate && vib != null && pVibMs > 0) {
            try {
                vib.vibrate(VibrationEffect.createOneShot(pVibMs, VibrationEffect.DEFAULT_AMPLITUDE));
            } catch (Exception ignored) {
            }
        }
        if (pSound && am != null) am.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, -1f);
    }

    private static boolean isLetterText(String t) {
        return t != null && !t.isEmpty() && Character.isLetter(t.codePointAt(0));
    }

    private static boolean isClosingPunct(String t) {
        return t.length() == 1 && ".,!?;:)،؛؟»".indexOf(t.charAt(0)) >= 0;
    }

    private boolean atWordStart(InputConnection ic) {
        CharSequence b = ic.getTextBeforeCursor(1, 0);
        if (b == null || b.length() == 0) return true;
        return !Kurdish.isWordChar(b.charAt(b.length() - 1));
    }

    @Override
    public void onText(String t) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        forceTools = false;

        // live Latin → Sorani typing
        if (translit && cur == base && base.latin && !latinField && isLetterText(t)) {
            latinBuf.append(t.toLowerCase(Locale.ROOT));
            ic.setComposingText(Kurdish.latinToSorani(latinBuf.toString()), 1);
            return;
        }
        if (latinBuf.length() > 0) {
            ic.finishComposingText();
            latinBuf.setLength(0);
            if (t.length() == 1 && ",?;".indexOf(t.charAt(0)) >= 0) {
                t = Kurdish.latinToSorani(t);
            }
        }

        String out = t;
        if (shift > 0 && cur != null && cur.latin) out = t.toUpperCase(Locale.ROOT);
        if (pAutoR && base != null && "so".equals(base.lang) && "ر".equals(t) && atWordStart(ic)) out = "ڕ";

        if (autoSpaced && isClosingPunct(out)) {
            CharSequence b = ic.getTextBeforeCursor(1, 0);
            if (b != null && b.length() == 1 && b.charAt(0) == ' ') ic.deleteSurroundingText(1, 0);
        }
        autoSpaced = false;

        if (!isLetterText(out) && !Kurdish.isMark(out)) learnCurrentWord(ic);
        ic.commitText(out, 1);

        if (shift == 1 && cur != null && cur.latin) {
            shift = 0;
            kv.setShift(0);
        }
    }

    @Override
    public void onSpecial(int code) {
        InputConnection ic = getCurrentInputConnection();
        switch (code) {
            case Layouts.SHIFT:
                if (cur.latin) {
                    long now = SystemClock.uptimeMillis();
                    if (shift == 0) shift = 1;
                    else if (shift == 1) shift = (now - lastShiftTime < 400) ? 2 : 0;
                    else shift = 0;
                    lastShiftTime = now;
                    kv.setShift(shift);
                } else if ("marks".equals(cur.id)) {
                    setLayout(base);
                } else if (cur == base) {
                    setLayout(Layouts.marks(base, pKuDigits));
                }
                break;
            case Layouts.DEL:
                handleDelete();
                break;
            case Layouts.ENTER:
                handleEnter();
                break;
            case Layouts.SPACE:
                handleSpace();
                break;
            case Layouts.SYM:
                commitComposing();
                setLayout(Layouts.symbols(base, pKuDigits, 1));
                break;
            case Layouts.SYM2:
                setLayout(Layouts.symbols(base, pKuDigits, 2));
                break;
            case Layouts.ABC:
                numberMode = false;
                setLayout(base);
                break;
            case Layouts.LANG:
                commitComposing();
                if (langs.size() > 1 || !langs.contains(lang)) {
                    int idx = langs.indexOf(lang);
                    lang = langs.get((idx + 1) % langs.size());
                    Prefs.put(this, Prefs.LAST_LANG, lang);
                    if (!Layouts.isLatin(lang)) translit = false;
                    shift = 0;
                    buildBase();
                    updateShiftAuto();
                    refreshSuggestions();
                } else {
                    toast("لە ڕێکخستنەکان زمانی تر چالاک بکە");
                }
                break;
            case Layouts.EMOJI:
                commitComposing();
                showEmoji(Prefs.s(this, Prefs.RECENT_EMOJI, "").isEmpty() ? 1 : 0);
                break;
            case KeyboardView.SPACE_LONG: {
                InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) imm.showInputMethodPicker();
                break;
            }
            case KeyboardView.LANG_LONG:
                openSettings();
                break;
            default:
                break;
        }
        if (ic == null) return;
    }

    private void commitComposing() {
        InputConnection ic = getCurrentInputConnection();
        if (latinBuf.length() > 0 && ic != null) ic.finishComposingText();
        latinBuf.setLength(0);
    }

    private void handleDelete() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        autoSpaced = false;
        if (latinBuf.length() > 0) {
            latinBuf.setLength(latinBuf.length() - 1);
            if (latinBuf.length() == 0) ic.commitText("", 1);
            else ic.setComposingText(Kurdish.latinToSorani(latinBuf.toString()), 1);
            return;
        }
        CharSequence sel = ic.getSelectedText(0);
        if (sel != null && sel.length() > 0) {
            ic.commitText("", 1);
            return;
        }
        CharSequence b = ic.getTextBeforeCursor(1, 0);
        if (b == null || b.length() == 0) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
            return;
        }
        ic.deleteSurroundingTextInCodePoints(1, 0);
    }

    @Override
    public void onDeleteWord() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        commitComposing();
        CharSequence sel = ic.getSelectedText(0);
        if (sel != null && sel.length() > 0) {
            ic.commitText("", 1);
            return;
        }
        CharSequence cs = ic.getTextBeforeCursor(80, 0);
        if (cs == null || cs.length() == 0) return;
        String b = cs.toString();
        int i = b.length();
        while (i > 0 && Character.isWhitespace(b.charAt(i - 1))) i--;
        if (i > 0 && !Kurdish.isWordChar(b.charAt(i - 1)) && !Character.isDigit(b.charAt(i - 1))) {
            i--;
        } else {
            while (i > 0 && (Kurdish.isWordChar(b.charAt(i - 1)) || Character.isDigit(b.charAt(i - 1)))) i--;
        }
        int n = b.length() - i;
        if (n <= 0) n = 1;
        ic.deleteSurroundingText(n, 0);
    }

    @Override
    public void onCursor(int dir) {
        commitComposing();
        sendDownUpKeyEvents(dir > 0 ? KeyEvent.KEYCODE_DPAD_RIGHT : KeyEvent.KEYCODE_DPAD_LEFT);
    }

    private void handleSpace() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        forceTools = false;
        if (latinBuf.length() > 0) {
            ic.finishComposingText();
            latinBuf.setLength(0);
        }
        long now = SystemClock.uptimeMillis();
        if (pDouble && now - lastSpaceTime < 450 && !numberMode) {
            CharSequence b = ic.getTextBeforeCursor(2, 0);
            if (b != null && b.length() == 2 && b.charAt(1) == ' ' && Character.isLetterOrDigit(b.charAt(0))) {
                ic.deleteSurroundingText(1, 0);
                ic.commitText(". ", 1);
                lastSpaceTime = 0;
                return;
            }
        }
        lastSpaceTime = now;

        String before = str(ic.getTextBeforeCursor(64, 0));
        String w = wordAtEnd(before);
        if (pShortcuts && !w.isEmpty()) {
            String exp = shortcuts.get(w);
            if (exp != null) {
                ic.deleteSurroundingText(w.length(), 0);
                ic.commitText(exp, 1);
                w = "";
            }
        }
        if (!w.isEmpty()) learn(w, prevWord(before, w));
        ic.commitText(" ", 1);
        autoSpaced = false;
        if (cur != base && cur != null && cur.id.startsWith("sym")) setLayout(base);
    }

    private void handleEnter() {
        InputConnection ic = getCurrentInputConnection();
        EditorInfo ei = getCurrentInputEditorInfo();
        if (ic == null || ei == null) return;
        commitComposing();
        learnCurrentWord(ic);
        autoSpaced = false;
        int action = ei.imeOptions & EditorInfo.IME_MASK_ACTION;
        boolean noEnter = (ei.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0;
        if (!noEnter && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(action);
        } else if ((ei.inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0) {
            ic.commitText("\n", 1);
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER);
        }
    }

    private void updateShiftAuto() {
        if (kv == null || cur == null || !cur.latin || cur != base || shift == 2) return;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        int s;
        if (!pAutoCap || latinField) s = 0;
        else s = ic.getCursorCapsMode(TextUtils.CAP_MODE_SENTENCES) != 0 ? 1 : 0;
        if (s != shift) {
            shift = s;
            kv.setShift(shift);
        }
    }

    // ───────────────────────── words & suggestions ─────────────────────────

    private static String str(CharSequence cs) {
        return cs == null ? "" : cs.toString();
    }

    private static String wordAtEnd(String s) {
        int i = s.length();
        while (i > 0 && Kurdish.isWordChar(s.charAt(i - 1))) i--;
        return s.substring(i);
    }

    private static String prevWord(String before, String cur) {
        String s = before.substring(0, before.length() - cur.length());
        int i = s.length();
        while (i > 0 && s.charAt(i - 1) == ' ') i--;
        if (i == 0 || !Kurdish.isWordChar(s.charAt(i - 1))) return "";
        return wordAtEnd(s.substring(0, i));
    }

    private void learn(String w, String prev) {
        if (!incognito && pLearn && dict != null) dict.learn(w, prev);
    }

    private void learnCurrentWord(InputConnection ic) {
        String before = str(ic.getTextBeforeCursor(64, 0));
        String w = wordAtEnd(before);
        if (!w.isEmpty()) learn(w, prevWord(before, w));
    }

    private void refreshSuggestions() {
        if (strip == null) return;
        suggestions.clear();
        curWord = "";
        InputConnection ic = getCurrentInputConnection();
        if (!numberMode && !incognito && pSuggest && ic != null && latinBuf.length() == 0 && panel == null) {
            CharSequence sel = ic.getSelectedText(0);
            if (sel == null || sel.length() == 0) {
                String before = str(ic.getTextBeforeCursor(64, 0));
                curWord = wordAtEnd(before);
                String prev = prevWord(before, curWord);
                if (!curWord.isEmpty() || !prev.isEmpty()) suggestions.addAll(dict.suggest(curWord, prev, 3));
                if (pShortcuts && !curWord.isEmpty()) {
                    String exp = shortcuts.get(curWord);
                    if (exp != null) {
                        suggestions.remove(exp);
                        suggestions.add(0, exp);
                        while (suggestions.size() > 3) suggestions.remove(suggestions.size() - 1);
                    }
                }
            }
        }
        renderStrip();
    }

    private void pickSuggestion(String s) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        String out = s;
        if (!curWord.isEmpty() && Character.isUpperCase(curWord.charAt(0)) && s.length() > 0) {
            out = s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
        }
        String before = str(ic.getTextBeforeCursor(64, 0));
        String prev = prevWord(before, curWord);
        ic.beginBatchEdit();
        if (!curWord.isEmpty()) ic.deleteSurroundingText(curWord.length(), 0);
        ic.commitText(out + " ", 1);
        ic.endBatchEdit();
        if (!out.contains(" ")) learn(out, prev);
        autoSpaced = true;
    }

    // ───────────────────────── top strip ─────────────────────────

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable rounded(int color, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(r));
        return g;
    }

    private TextView stripItem(String label, float textSp, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(textSp);
        t.setTextColor(theme.stripText);
        t.setTypeface(font);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setOnClickListener(v -> {
            onFeedback();
            l.onClick(v);
        });
        return t;
    }

    private void renderStrip() {
        if (strip == null) return;
        strip.removeAllViews();
        strip.setBackgroundColor(theme.stripBg);
        if (!suggestions.isEmpty() && !forceTools && panel == null) {
            TextView more = stripItem("⋯", 20, v -> {
                forceTools = true;
                renderStrip();
            });
            strip.addView(more, new LinearLayout.LayoutParams(dp(40), MATCH));
            for (int i = 0; i < suggestions.size(); i++) {
                final String s = suggestions.get(i);
                TextView t = stripItem(s, 17, v -> pickSuggestion(s));
                if (i == 0) t.setTextColor(theme.accent);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, MATCH, 1);
                strip.addView(t, lp);
                if (i < suggestions.size() - 1) {
                    View div = new View(this);
                    div.setBackgroundColor(theme.subText);
                    div.setAlpha(0.35f);
                    strip.addView(div, new LinearLayout.LayoutParams(dp(1), dp(22)));
                }
            }
            return;
        }
        addTool("📋", v -> showClipboard());
        addTool("😊", v -> showEmoji(Prefs.s(this, Prefs.RECENT_EMOJI, "").isEmpty() ? 1 : 0));
        addTool("✂️", v -> showEditPanel());
        addTool("✨", v -> showToolsPanel());
        TextView tr = addTool("Aa→ئا", v -> toggleTranslit());
        tr.setTextSize(13);
        if (translit) {
            tr.setTextColor(theme.bg);
            tr.setBackground(rounded(theme.accent, 14));
        }
        addTool(pOneHand == 0 ? "🤚" : "↔", v -> cycleOneHand());
        addTool("⚙️", v -> openSettings());
        if (panel != null) addTool("⌨", v -> closePanel());
    }

    private TextView addTool(String label, View.OnClickListener l) {
        TextView t = stripItem(label, 19, l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(38), 1);
        lp.setMargins(dp(2), 0, dp(2), 0);
        strip.addView(t, lp);
        return t;
    }

    private void toggleTranslit() {
        commitComposing();
        translit = !translit;
        Prefs.put(this, Prefs.TRANSLIT, translit);
        if (translit && !Layouts.isLatin(lang)) {
            String l = null;
            for (String x : langs) if (Layouts.isLatin(x)) { l = x; break; }
            lang = l != null ? l : "ku";
        }
        closePanelSilently();
        buildBase();
        renderStrip();
        toast(translit ? "بە پیتی لاتینی بنووسە، بە کوردی دەردەچێت" : "نووسینی لاتینی ← کوردی کوژایەوە");
    }

    private void cycleOneHand() {
        pOneHand = (pOneHand + 1) % 3;
        Prefs.put(this, Prefs.ONE_HAND, pOneHand);
        applyOneHand();
        renderStrip();
    }

    private void openSettings() {
        Intent i = new Intent(this, SettingsActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    // ───────────────────────── panels ─────────────────────────

    private void showPanel(View v) {
        if (panel != null) area.removeView(panel);
        panel = v;
        v.setBackgroundColor(theme.bg);
        area.addView(v, new FrameLayout.LayoutParams(MATCH, kv.desiredHeight()));
        kv.setVisibility(View.INVISIBLE);
        renderStrip();
    }

    private void closePanelSilently() {
        if (panel != null && area != null) area.removeView(panel);
        panel = null;
        if (kv != null) kv.setVisibility(View.VISIBLE);
    }

    private void closePanel() {
        closePanelSilently();
        refreshSuggestions();
    }

    private LinearLayout vbox() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout hbox() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private TextView label(String s, float sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(font);
        return t;
    }

    private TextView button(String s, int bg, int fg, View.OnClickListener l) {
        TextView t = label(s, 15, fg);
        t.setGravity(Gravity.CENTER);
        t.setBackground(rounded(bg, 9));
        t.setPadding(dp(6), dp(4), dp(6), dp(4));
        t.setOnClickListener(v -> {
            onFeedback();
            l.onClick(v);
        });
        return t;
    }

    private LinearLayout panelHeader(String title) {
        LinearLayout head = hbox();
        head.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        head.setPadding(dp(10), dp(4), dp(10), dp(4));
        TextView t = label(title, 16, theme.text);
        t.setTypeface(font, Typeface.BOLD);
        head.addView(t, new LinearLayout.LayoutParams(0, WRAP, 1));
        return head;
    }

    private void commit(String s) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        commitComposing();
        ic.commitText(s, 1);
    }

    // clipboard
    private void showClipboard() {
        LinearLayout box = vbox();
        LinearLayout head = panelHeader("📋 کلیپبۆرد");
        head.addView(button("سڕینەوەی هەموو", theme.special, theme.specialText, v -> {
            clips.clearUnpinned();
            showClipboard();
        }), new LinearLayout.LayoutParams(WRAP, dp(34)));
        box.addView(head);

        ScrollView sv = new ScrollView(this);
        LinearLayout list = vbox();
        list.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        sv.addView(list);
        box.addView(sv, new LinearLayout.LayoutParams(MATCH, 0, 1));

        if (!pClip) {
            list.addView(note("مێژووی کلیپبۆرد لە ڕێکخستنەکان کوژاوەتەوە."));
        } else if (clips.items.isEmpty()) {
            list.addView(note("هێشتا هیچ شتێک کۆپی نەکراوە.\nهەر شتێک کۆپی بکەیت لێرە دەمێنێتەوە.\n📍 بۆ جێگیرکردن · ✕ بۆ سڕینەوە"));
        }
        for (int i = 0; i < clips.items.size(); i++) {
            final int idx = i;
            final ClipStore.Item it = clips.items.get(i);
            LinearLayout row = hbox();
            row.setBackground(rounded(theme.key, 10));
            row.setPadding(dp(10), dp(6), dp(4), dp(6));
            TextView t = label(it.text, 15, theme.text);
            t.setMaxLines(2);
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setOnClickListener(v -> {
                onFeedback();
                commit(it.text);
            });
            row.addView(t, new LinearLayout.LayoutParams(0, WRAP, 1));
            TextView pin = label(it.pin ? "📌" : "📍", 17, theme.text);
            pin.setPadding(dp(8), dp(4), dp(8), dp(4));
            pin.setAlpha(it.pin ? 1f : 0.45f);
            pin.setOnClickListener(v -> {
                clips.togglePin(idx);
                showClipboard();
            });
            row.addView(pin);
            TextView del = label("✕", 17, theme.subText);
            del.setPadding(dp(8), dp(4), dp(8), dp(4));
            del.setOnClickListener(v -> {
                clips.remove(idx);
                showClipboard();
            });
            row.addView(del);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
            lp.setMargins(dp(8), dp(3), dp(8), dp(3));
            list.addView(row, lp);
        }
        showPanel(box);
    }

    private TextView note(String s) {
        TextView t = label(s, 15, theme.subText);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(24), dp(16), dp(16));
        return t;
    }

    // emoji
    private void addRecentEmoji(String e) {
        String r = Prefs.s(this, Prefs.RECENT_EMOJI, "");
        List<String> l = new ArrayList<>();
        l.add(e);
        for (String x : r.split(" ")) if (!x.isEmpty() && !x.equals(e) && l.size() < 40) l.add(x);
        Prefs.put(this, Prefs.RECENT_EMOJI, TextUtils.join(" ", l));
    }

    private void showEmoji(int cat) {
        LinearLayout box = vbox();
        String data = cat == 0 ? Prefs.s(this, Prefs.RECENT_EMOJI, "") : Emoji.DATA[cat];
        final List<String> list = new ArrayList<>();
        for (String e : data.split(" ")) if (!e.isEmpty()) list.add(e);

        GridView g = new GridView(this);
        g.setNumColumns(8);
        g.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        g.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return list.size(); }
            @Override public Object getItem(int p) { return list.get(p); }
            @Override public long getItemId(int p) { return p; }
            @Override public View getView(int p, View convert, ViewGroup parent) {
                TextView tv = convert instanceof TextView ? (TextView) convert : new TextView(ProfessorIME.this);
                tv.setText(list.get(p));
                tv.setTextSize(26);
                tv.setGravity(Gravity.CENTER);
                tv.setPadding(0, dp(5), 0, dp(5));
                return tv;
            }
        });
        g.setOnItemClickListener((parent, view, pos, id) -> {
            String e = list.get(pos);
            onFeedback();
            commit(e);
            addRecentEmoji(e);
        });
        if (list.isEmpty()) box.addView(note("هێشتا ئیمۆجیت بەکارنەهێناوە"));
        box.addView(g, new LinearLayout.LayoutParams(MATCH, 0, 1));

        LinearLayout tabs = hbox();
        tabs.setBackgroundColor(theme.stripBg);
        TextView abc = stripItem(base != null ? base.abcLabel : "ABC", 14, v -> closePanel());
        tabs.addView(abc, new LinearLayout.LayoutParams(0, MATCH, 1.4f));
        for (int i = 0; i < Emoji.ICONS.length; i++) {
            final int c = i;
            TextView t = stripItem(Emoji.ICONS[i], 18, v -> showEmoji(c));
            if (i == cat) t.setBackground(rounded(theme.keyPressed, 8));
            tabs.addView(t, new LinearLayout.LayoutParams(0, MATCH, 1));
        }
        TextView del = stripItem("⌫", 18, v -> handleDelete());
        tabs.addView(del, new LinearLayout.LayoutParams(0, MATCH, 1.2f));
        box.addView(tabs, new LinearLayout.LayoutParams(MATCH, dp(42)));
        showPanel(box);
    }

    // edit / cursor panel
    private void sendKey(int code, int meta) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        commitComposing();
        long t = SystemClock.uptimeMillis();
        ic.sendKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0, meta));
        ic.sendKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, code, 0, meta));
    }

    private int selMeta() {
        return selMode ? (KeyEvent.META_SHIFT_ON | KeyEvent.META_SHIFT_LEFT_ON) : 0;
    }

    private static final int CTRL = KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON;

    private void menuAction(int id) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.performContextMenuAction(id);
    }

    private void showEditPanel() {
        LinearLayout box = vbox();
        box.setPadding(dp(6), dp(4), dp(6), dp(4));
        String[][] labels = {
                {"⇤ سەرەتا", "▲", "کۆتایی ⇥", "هەمووی"},
                {"◀", selMode ? "● هەڵبژاردن" : "○ هەڵبژاردن", "▶", "کۆپی"},
                {"↶ گەڕانەوە", "▼", "↷ دووبارە", "بڕین"},
                {"لکاندن", "⌫", "↵", "⌨ کیبۆرد"}
        };
        Runnable[][] acts = {
                {() -> sendKey(KeyEvent.KEYCODE_MOVE_HOME, CTRL | selMeta()),
                        () -> sendKey(KeyEvent.KEYCODE_DPAD_UP, selMeta()),
                        () -> sendKey(KeyEvent.KEYCODE_MOVE_END, CTRL | selMeta()),
                        () -> menuAction(android.R.id.selectAll)},
                {() -> sendKey(KeyEvent.KEYCODE_DPAD_LEFT, selMeta()),
                        () -> { selMode = !selMode; showEditPanel(); },
                        () -> sendKey(KeyEvent.KEYCODE_DPAD_RIGHT, selMeta()),
                        () -> menuAction(android.R.id.copy)},
                {() -> sendKey(KeyEvent.KEYCODE_Z, CTRL),
                        () -> sendKey(KeyEvent.KEYCODE_DPAD_DOWN, selMeta()),
                        () -> sendKey(KeyEvent.KEYCODE_Z, CTRL | KeyEvent.META_SHIFT_ON | KeyEvent.META_SHIFT_LEFT_ON),
                        () -> menuAction(android.R.id.cut)},
                {() -> menuAction(android.R.id.paste),
                        this::handleDelete,
                        this::handleEnter,
                        this::closePanel}
        };
        for (int r = 0; r < labels.length; r++) {
            LinearLayout row = hbox();
            for (int c = 0; c < labels[r].length; c++) {
                final Runnable a = acts[r][c];
                boolean hl = r == 1 && c == 1 && selMode;
                TextView b = button(labels[r][c], hl ? theme.accent : theme.key, hl ? theme.bg : theme.text, v -> a.run());
                b.setTextSize(labels[r][c].length() <= 2 ? 20 : 14);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, MATCH, 1);
                lp.setMargins(dp(3), dp(3), dp(3), dp(3));
                row.addView(b, lp);
            }
            box.addView(row, new LinearLayout.LayoutParams(MATCH, 0, 1));
        }
        showPanel(box);
    }

    // text tools panel
    private String fieldText() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return "";
        CharSequence sel = ic.getSelectedText(0);
        if (sel != null && sel.length() > 0) return sel.toString();
        ExtractedText et = ic.getExtractedText(new ExtractedTextRequest(), 0);
        if (et != null && et.text != null) return et.text.toString();
        return str(ic.getTextBeforeCursor(5000, 0)) + str(ic.getTextAfterCursor(5000, 0));
    }

    /** Applies f to the selection, or to the whole field when nothing is selected. */
    private void transform(Function<String, String> f) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        commitComposing();
        CharSequence sel = ic.getSelectedText(0);
        if (sel != null && sel.length() > 0) {
            ic.commitText(f.apply(sel.toString()), 1);
            return;
        }
        ExtractedText et = ic.getExtractedText(new ExtractedTextRequest(), 0);
        ic.beginBatchEdit();
        if (et != null && et.text != null) {
            String all = et.text.toString();
            if (all.isEmpty()) {
                ic.endBatchEdit();
                toast("هیچ دەقێک نییە");
                return;
            }
            ic.setSelection(et.startOffset, et.startOffset + all.length());
            ic.commitText(f.apply(all), 1);
        } else {
            String b = str(ic.getTextBeforeCursor(5000, 0));
            String a = str(ic.getTextAfterCursor(5000, 0));
            if ((b + a).isEmpty()) {
                ic.endBatchEdit();
                toast("هیچ دەقێک نییە");
                return;
            }
            ic.deleteSurroundingText(b.length(), a.length());
            ic.commitText(f.apply(b + a), 1);
        }
        ic.endBatchEdit();
    }

    private void showToolsPanel() {
        LinearLayout box = vbox();
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(dp(6), dp(2), dp(6), dp(4));
        TextView st = label(Kurdish.stats(fieldText()), 13, theme.subText);
        st.setGravity(Gravity.CENTER);
        st.setPadding(0, dp(4), 0, dp(4));
        box.addView(st);

        String[] names = {
                "لاتین ← کوردی", "کوردی ← لاتین", "چاککردنی پیتی عەرەبی",
                "١٢٣ ⇄ 123", "بەرواری کوردی", "بەرواری زایینی",
                "کاتژمێر", "Aa گەورە/بچووک", "لابردنی بۆشایی زیادە"
        };
        Runnable[] acts = {
                () -> transform(Kurdish::latinToSorani),
                () -> transform(Kurdish::soraniToLatin),
                () -> transform(s -> Kurdish.fixArabic(s, pAutoR)),
                () -> transform(s -> Kurdish.hasKuDigits(s) ? Kurdish.toLatinDigits(s) : Kurdish.toKuDigits(s)),
                () -> commit(Kurdish.kurdishSolarDate(Calendar.getInstance(), pKuDigits || kurdishScript())),
                () -> commit(Kurdish.gregorianKurdish(Calendar.getInstance(), pKuDigits || kurdishScript())),
                () -> commit(Kurdish.timeNow(Calendar.getInstance(), pKuDigits)),
                () -> transform(Kurdish::cycleCase),
                () -> transform(Kurdish::collapseSpaces)
        };
        LinearLayout row = null;
        for (int i = 0; i < names.length; i++) {
            if (i % 3 == 0) {
                row = hbox();
                box.addView(row, new LinearLayout.LayoutParams(MATCH, 0, 1));
            }
            final Runnable a = acts[i];
            TextView b = button(names[i], theme.key, theme.text, v -> {
                a.run();
                showToolsPanel();
            });
            b.setTextSize(13.5f);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, MATCH, 1);
            lp.setMargins(dp(3), dp(3), dp(3), dp(3));
            row.addView(b, lp);
        }
        TextView hint = label("ئەگەر شتێک هەڵبژێریت تەنها ئەو دەگۆڕێت، ئەگەرنا هەموو دەقەکە", 11.5f, theme.subText);
        hint.setGravity(Gravity.CENTER);
        box.addView(hint);
        showPanel(box);
    }
}
