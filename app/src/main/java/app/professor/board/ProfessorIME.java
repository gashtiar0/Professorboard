package app.professor.board;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Paint;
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

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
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
    private static final int CTRL = KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON;
    private static final int SHIFTM = KeyEvent.META_SHIFT_ON | KeyEvent.META_SHIFT_LEFT_ON;
    private static final String[] TONES = {"🏻", "🏼", "🏽", "🏾", "🏿"};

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
    private boolean numberMode, incognito, latinField, translit, autoSpaced, forceTools, selMode, clipEdit;
    private String fancy = null;     // style for Latin letters
    private String fancyAr = null;   // style for Kurdish/Arabic letters
    private boolean editingLayout;
    private boolean resizing;
    private float dragY;
    private Layouts.Key swapFirst;
    private final StringBuilder latinBuf = new StringBuilder();
    private final Pinyin pinyin = new Pinyin();
    private final StringBuilder zhBuf = new StringBuilder();
    private List<Pinyin.Cand> zhCands = new ArrayList<>();
    private android.speech.SpeechRecognizer recognizer;
    private boolean listening;
    private final List<String> suggestions = new ArrayList<>();
    private String curWord = "";
    private final Map<String, String> shortcuts = new HashMap<>();

    // emoji data (loaded once)
    private List<List<String>> emojiGroups;
    private final java.util.HashSet<String> toneable = new java.util.HashSet<>();
    private static final String[] EMOJI_TABS = {"🕘", "😀", "👋", "🐻", "🍔", "✈️", "⚽", "💡", "🔣", "🏳️"};

    // prefs
    private boolean pSuggest, pLearn, pAutoR, pAutoCap, pDouble, pKuDigits, pShortcuts, pClip,
            pVibrate, pSound, pPreview, pNumRow, pHints, pSmartLang;
    private int pVibMs, pKeyScale, pOneHand, pLabel, pWeight, pGap;
    private boolean styleNormal;
    private String pShape, pFont;
    private android.graphics.Bitmap photoBg;
    private int photoVer = -1;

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
        styleNormal = Prefs.b(this, Prefs.STYLE_NORMAL, false);
        pShape = Prefs.s(this, Prefs.KEY_SHAPE, "round");
        pFont = Prefs.s(this, Prefs.KEY_FONT, "vazir");
        pLabel = Prefs.i(this, Prefs.LABEL_SIZE, 100);
        pWeight = Prefs.i(this, Prefs.LABEL_WEIGHT, 400);
        pGap = Prefs.i(this, Prefs.KEY_GAP, 100);
        // colours never depend on the style: "normal style" only resets shape, font and sizes
        theme = Theme.get(Prefs.s(this, Prefs.THEME, "light"));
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
        pKeyScale = Prefs.i(this, Prefs.KEY_SCALE, 100);
        pOneHand = Prefs.i(this, Prefs.ONE_HAND, 0);
        translit = Prefs.b(this, Prefs.TRANSLIT, false);

        langs.clear();
        for (String code : Layouts.ALL) {
            if (Prefs.b(this, "lang_" + code, Layouts.defaultOn(code))) langs.add(code);
        }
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
        strip.setPadding(dp(6), dp(5), dp(6), dp(3));
        root.addView(strip, new LinearLayout.LayoutParams(MATCH, dp(54)));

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
        if (theme.photo) {
            int ver = Prefs.i(this, Prefs.BG_VER, 0);
            if (photoBg == null || ver != photoVer) {
                photoBg = Backdrop.loadPhoto(new java.io.File(getFilesDir(), "bg.jpg"),
                        getResources().getDisplayMetrics().widthPixels);
                photoVer = ver;
            }
            if (photoBg == null) theme = Theme.get("dark");
        }
        root.setBackground(new Backdrop(theme, photoBg));
        kv.setTheme(theme);
        font = Fonts.get(this, styleNormal ? "vazir" : pFont);
        kv.setFont(font);
        kv.setShape(styleNormal ? "round" : pShape);
        kv.setLabelScale(styleNormal ? 1f : pLabel / 100f);
        kv.setWeight(styleNormal ? 400 : pWeight);
        kv.setGapScale(styleNormal ? 1f : pGap / 100f);
        kv.setKeyHeightDp(keyHeightDp());
        kv.setPreview(pPreview);
        kv.setHints(pHints);
        applyOneHand();
    }

    /** Standard key size: follows the screen width like common phone keyboards, scaled by the user. */
    private float keyHeightDp() {
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        float wDp = dm.widthPixels / dm.density;
        float hDp = dm.heightPixels / dm.density;
        float baseH;
        if (wDp <= hDp) baseH = Math.min(Math.max(wDp * 0.158f, 50f), 70f);
        else baseH = Math.min(Math.max(hDp * 0.105f, 38f), 52f);
        return baseH * pKeyScale / 100f;
    }

    private void applyOneHand() {
        if (area == null) return;
        int side = (int) (getResources().getDisplayMetrics().widthPixels * 0.17f);
        if (pOneHand == 1) area.setPadding(side, 0, 0, 0);
        else if (pOneHand == 2) area.setPadding(0, 0, side, 0);
        else area.setPadding(0, 0, 0, 0);
        area.requestLayout();
    }

    @Override
    public void onStartInputView(EditorInfo ei, boolean restarting) {
        super.onStartInputView(ei, restarting);
        loadPrefs();
        if (kv == null) return;
        closePanelSilently();
        editingLayout = false;
        resizing = false;
        swapFirst = null;
        kv.setEditMode(false, null);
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
        if (pwd) { fancy = null; fancyAr = null; }

        applyLook();
        buildBase();
        kv.setEnterIcon(enterIcon(ei));
        updateShiftAuto();
        refreshSuggestions();
        if (!Prefs.b(this, Prefs.LAYOUT_CHOSEN, false) && !numberMode && !incognito) showLayoutChooser(true);
        String scanned = Prefs.s(this, ScanActivity.PENDING, "");
        if (!scanned.isEmpty()) {
            Prefs.put(this, ScanActivity.PENDING, "");
            InputConnection sic = getCurrentInputConnection();
            if (sic != null) sic.commitText(scanned, 1);
        }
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
        if (zhBuf.length() > 0 && candStart < 0) {
            zhBuf.setLength(0);
            zhCands.clear();
        }
        if (panel == null) refreshSuggestions();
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
        base = Layouts.forLang(l, pNumRow, pKuDigits, Prefs.soLayout(this));
        if (Prefs.b(this, Prefs.USE_SWAPS, true)) Layouts.applySwaps(base, Prefs.s(this, Prefs.SWAPS + l, ""));
        boolean hasSwaps = !Prefs.s(this, Prefs.SWAPS + l, "").isEmpty();
        if (hasSwaps) base.spaceName = base.spaceName + (Prefs.b(this, Prefs.USE_SWAPS, true) ? " · ڕیزبەندی من" : " · بنەڕەت");
        if (translit && base.latin && !latinField) base.spaceName = "Latin ← کوردی";
        if (numberMode) setLayout(Layouts.numpad(base));
        else setLayout(base);
    }

    private void setLayout(Layouts.KbLayout l) {
        cur = l;
        kv.setLayout(l);
        kv.setShift(l.latin ? shift : 0);
        kv.setSpaceLabel(anyFancy() ? "✦ " + base.spaceName : l.spaceName);
        if (panel != null) {
            ViewGroup.LayoutParams lp = panel.getLayoutParams();
            lp.height = kv.desiredHeight();
            panel.setLayoutParams(lp);
        }
    }

    private boolean kurdishScript() {
        return base != null && !base.latin;
    }

    private String enterIcon(EditorInfo ei) {
        if ((ei.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0) return "enter";
        switch (ei.imeOptions & EditorInfo.IME_MASK_ACTION) {
            case EditorInfo.IME_ACTION_GO:
            case EditorInfo.IME_ACTION_NEXT: return "go";
            case EditorInfo.IME_ACTION_SEARCH: return "search";
            case EditorInfo.IME_ACTION_SEND: return "send";
            case EditorInfo.IME_ACTION_DONE: return "done";
            default: return "enter";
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

    private boolean anyFancy() {
        return fancy != null || fancyAr != null;
    }

    private String applyFancy(InputConnection ic, String out) {
        if (!anyFancy() || out.length() != 1) return out;
        char ch = out.charAt(0);
        if (fancyAr != null && Kurdish.isArabicScript(ch) && Character.isLetter(ch)) {
            CharSequence b = ic.getTextBeforeCursor(1, 0);
            char prev = b != null && b.length() == 1 ? b.charAt(0) : ' ';
            String m = FancyText.mapAr(fancyAr, prev, ch);
            return m == null ? out : m;
        }
        if (fancy != null) {
            String m = FancyText.map(fancy, ch);
            return m == null ? out : m;
        }
        return out;
    }

    @Override
    public void onText(String t) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        forceTools = false;

        if (isZh() && shift == 0 && t.length() == 1 && t.charAt(0) >= 'a' && t.charAt(0) <= 'z') {
            pinyin.load(this);
            zhBuf.append(t);
            updateZh();
            return;
        }
        if (zhBuf.length() > 0) {
            commitZhAll();
        }
        if (isZh() && t.length() == 1 && Pinyin.punct(t.charAt(0)) != null) t = Pinyin.punct(t.charAt(0));

        if (translit && cur == base && base.latin && !latinField && isLetterText(t)) {
            latinBuf.append(t.toLowerCase(Locale.ROOT));
            ic.setComposingText(Kurdish.latinToSorani(latinBuf.toString()), 1);
            return;
        }
        if (latinBuf.length() > 0) {
            ic.finishComposingText();
            latinBuf.setLength(0);
            if (t.length() == 1 && ",?;".indexOf(t.charAt(0)) >= 0) t = Kurdish.latinToSorani(t);
        }

        String out = t;
        if (shift > 0 && cur != null && cur.latin) out = Layouts.upper(cur.lang, t);
        if (pAutoR && base != null && "so".equals(base.lang) && "ر".equals(t) && atWordStart(ic)) out = "ڕ";

        if (autoSpaced && isClosingPunct(out)) {
            CharSequence b = ic.getTextBeforeCursor(1, 0);
            if (b != null && b.length() == 1 && b.charAt(0) == ' ') ic.deleteSurroundingText(1, 0);
        }
        autoSpaced = false;

        if (!isLetterText(out) && !Kurdish.isMark(out)) learnCurrentWord(ic);
        ic.commitText(applyFancy(ic, out), 1);

        if (shift == 1 && cur != null && cur.latin) {
            shift = 0;
            kv.setShift(0);
        }
    }

    @Override
    public void onSpecial(int code) {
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
                nextLanguage();
                break;
            case Layouts.EMOJI:
            case KeyboardView.ENTER_LONG:
                commitComposing();
                openEmoji();
                break;
            case KeyboardView.SPACE_LONG:
                showLanguageMenu();
                break;
            case KeyboardView.SYM_LONG:
                openSettings();
                break;
            case KeyboardView.LANG_LONG:
                showClipboard();
                break;
            case KeyboardView.MIC_LONG:
                startVoice();
                break;
            default:
                break;
        }
    }

    // ── rearranging letters ──
    // ── resize the keyboard on screen ──
    private void startResize() {
        closePanelSilently();
        resizing = true;
        renderStrip();
    }

    private void setScale(int v) {
        pKeyScale = Math.max(70, Math.min(140, v));
        Prefs.put(this, Prefs.KEY_SCALE, pKeyScale);
        kv.setKeyHeightDp(keyHeightDp());
        renderStrip();
    }

    private void addResizeBar(LinearLayout pill) {
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(dp(44), dp(36));
        bl.setMargins(dp(3), 0, dp(3), 0);
        TextView minus = label("−", 22, theme.text);
        minus.setGravity(Gravity.CENTER);
        minus.setBackground(rounded(theme.key, 12));
        minus.setOnClickListener(v -> setScale(pKeyScale - 5));
        pill.addView(minus, bl);
        TextView handle = label("⇕  ڕایبکێشە  " + Kurdish.toKuDigits(pKeyScale + "٪"), 13.5f, theme.text);
        handle.setGravity(Gravity.CENTER);
        handle.setBackground(rounded(theme.special, 12));
        handle.setOnTouchListener((v, e) -> {
            if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                dragY = e.getRawY();
            } else if (e.getAction() == android.view.MotionEvent.ACTION_MOVE) {
                float dy = e.getRawY() - dragY;
                int step = (int) (dy / dp(4));
                if (step != 0) {
                    dragY = e.getRawY();
                    pKeyScale = Math.max(70, Math.min(140, pKeyScale - step));
                    Prefs.put(this, Prefs.KEY_SCALE, pKeyScale);
                    kv.setKeyHeightDp(keyHeightDp());
                    ((TextView) v).setText("⇕  ڕایبکێشە  " + Kurdish.toKuDigits(pKeyScale + "٪"));
                }
            }
            return true;
        });
        pill.addView(handle, new LinearLayout.LayoutParams(0, dp(36), 1));
        TextView plus = label("+", 22, theme.text);
        plus.setGravity(Gravity.CENTER);
        plus.setBackground(rounded(theme.key, 12));
        plus.setOnClickListener(v -> setScale(pKeyScale + 5));
        pill.addView(plus, bl);
        TextView reset = label("١٠٠٪", 13, theme.text);
        reset.setGravity(Gravity.CENTER);
        reset.setBackground(rounded(theme.key, 12));
        reset.setOnClickListener(v -> setScale(100));
        pill.addView(reset, bl);
        TextView done = label("✓", 18, 0xFFFFFFFF);
        done.setGravity(Gravity.CENTER);
        done.setBackground(rounded(theme.accent, 12));
        done.setOnClickListener(v -> {
            resizing = false;
            refreshSuggestions();
        });
        pill.addView(done, bl);
    }

    private void toggleMyLayout() {
        boolean on = !Prefs.b(this, Prefs.USE_SWAPS, true);
        Prefs.put(this, Prefs.USE_SWAPS, on);
        buildBase();
        renderStrip();
        toast(on ? "ڕیزبەندیی خۆت" : "ڕیزبەندیی بنەڕەت (دیفۆڵت)");
    }

    private void startLayoutEdit() {
        Prefs.put(this, Prefs.USE_SWAPS, true);
        buildBase();
        closePanelSilently();
        numberMode = false;
        setLayout(base);
        editingLayout = true;
        swapFirst = null;
        kv.setEditMode(true, null);
        renderStrip();
    }

    private void stopLayoutEdit() {
        editingLayout = false;
        swapFirst = null;
        kv.setEditMode(false, null);
        refreshSuggestions();
    }

    @Override
    public void onEditTap(Layouts.Key k) {
        if (k.code != 0 || k.text.isEmpty() || cur != base) return;
        if (swapFirst == null) {
            swapFirst = k;
            kv.setEditMode(true, k);
            return;
        }
        if (swapFirst != k) {
            String key = Prefs.SWAPS + base.lang;
            String old = Prefs.s(this, key, "");
            Prefs.put(this, key, old + swapFirst.text + ">" + k.text + "\n");
            Layouts.swap(swapFirst, k);
            onFeedback();
        }
        swapFirst = null;
        kv.setEditMode(true, null);
    }

    private void nextLanguage() {
        commitComposing();
        if (langs.size() > 1 || !langs.contains(lang)) {
            int idx = langs.indexOf(lang);
            switchLanguage(langs.get((idx + 1) % langs.size()));
        } else {
            showLanguageMenu();
        }
    }

    private void switchLanguage(String l) {
        lang = l;
        Prefs.put(this, Prefs.LAST_LANG, lang);
        if (!Layouts.isLatin(lang)) translit = false;
        shift = 0;
        buildBase();
        updateShiftAuto();
        refreshSuggestions();
    }

    private void showLanguageMenu() {
        final List<String> items = new ArrayList<>();
        final List<String> codes = new ArrayList<>();
        for (String l : langs) {
            items.add((l.equals(lang) ? "✓ " : "") + Layouts.langShort(l));
            codes.add(l);
        }
        items.add("+ زیادکردنی زمان");
        items.add("⌨ کیبۆردی تر");
        kv.showMenu(items, i -> {
            if (i < codes.size()) {
                switchLanguage(codes.get(i));
            } else if (i == codes.size()) {
                showLanguages();
            } else {
                InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) imm.showInputMethodPicker();
            }
        }, true);
    }

    private void commitComposing() {
        InputConnection ic = getCurrentInputConnection();
        if ((latinBuf.length() > 0 || zhBuf.length() > 0) && ic != null) ic.finishComposingText();
        latinBuf.setLength(0);
        zhBuf.setLength(0);
        zhCands.clear();
    }

    // ── Chinese pinyin ──
    private boolean isZh() {
        return base != null && "zh".equals(base.lang) && cur == base && !latinField;
    }

    private void updateZh() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (zhBuf.length() == 0) {
            ic.commitText("", 1);
            zhCands.clear();
        } else {
            ic.setComposingText(zhBuf.toString(), 1);
            zhCands = pinyin.candidates(zhBuf.toString(), 60);
        }
        renderStrip();
    }

    private void pickZh(Pinyin.Cand c) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        ic.commitText(c.text, 1);
        zhBuf.delete(0, Math.min(c.consume, zhBuf.length()));
        if (zhBuf.length() > 0) updateZh();
        else {
            zhCands.clear();
            refreshSuggestions();
        }
    }

    /** Before punctuation or enter: take the best words for everything typed. */
    private void commitZhAll() {
        int guard = 0;
        while (zhBuf.length() > 0 && !zhCands.isEmpty() && guard++ < 20) pickZh(zhCands.get(0));
        if (zhBuf.length() > 0) commitComposing();
    }

    private void handleDelete() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        autoSpaced = false;
        if (zhBuf.length() > 0) {
            zhBuf.setLength(zhBuf.length() - 1);
            updateZh();
            return;
        }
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
        CharSequence b = ic.getTextBeforeCursor(2, 0);
        if (b == null || b.length() == 0) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
            return;
        }
        // remove a combining mark together with what it decorates when using fancy underline/strike
        char last = b.charAt(b.length() - 1);
        if ((last == '̲' || last == '̶') && b.length() == 2) {
            ic.deleteSurroundingText(2, 0);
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
        if (zhBuf.length() > 0) {
            if (!zhCands.isEmpty()) pickZh(zhCands.get(0));
            else commitComposing();
            return;
        }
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
        ic.commitText("wide".equals(fancy) ? "　" : " ", 1);
        autoSpaced = false;
        if (cur != base && cur != null && cur.id.startsWith("sym")) setLayout(base);
    }

    private void handleEnter() {
        InputConnection ic = getCurrentInputConnection();
        EditorInfo ei = getCurrentInputEditorInfo();
        if (ic == null || ei == null) return;
        if (zhBuf.length() > 0) {
            commitComposing();   // enter keeps the typed letters as they are
            return;
        }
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
        if (!incognito && pLearn && dict != null && !anyFancy()) dict.learn(w, prev);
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
        if (!numberMode && !incognito && pSuggest && !anyFancy() && ic != null && latinBuf.length() == 0 && zhBuf.length() == 0 && panel == null) {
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

    // ───────────────────────── small UI helpers ─────────────────────────

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable rounded(int color, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(r));
        return g;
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
        t.setIncludeFontPadding(false);
        return t;
    }

    private IconView icon(String name, int color, View.OnClickListener l) {
        IconView v = new IconView(this, name, color);
        v.setOnClickListener(x -> {
            onFeedback();
            l.onClick(x);
        });
        return v;
    }

    /** A rounded tile like a key: white card with a soft bottom shadow. */
    private GradientDrawable tileBg(int color) {
        GradientDrawable g = rounded(color, 10);
        g.setStroke(dp(1), theme.shadow & 0x55FFFFFF);
        return g;
    }

    private View tile(String text, String iconName, int bg, int fg, float sp, View.OnClickListener l) {
        LinearLayout t = vbox();
        t.setGravity(Gravity.CENTER);
        t.setBackground(tileBg(bg));
        t.setPadding(dp(4), dp(4), dp(4), dp(4));
        if (iconName != null) {
            IconView iv = new IconView(this, iconName, fg);
            iv.setClickable(false);
            iv.setScale(0.85f);
            t.addView(iv, new LinearLayout.LayoutParams(dp(28), dp(28)));
        }
        if (text != null && !text.isEmpty()) {
            TextView tv = label(text, sp, fg);
            tv.setGravity(Gravity.CENTER);
            t.addView(tv);
        }
        t.setOnClickListener(v -> {
            onFeedback();
            l.onClick(v);
        });
        return t;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private void commit(String s) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        commitComposing();
        ic.commitText(s, 1);
    }

    // ───────────────────────── top strip (toolbar / suggestions) ─────────────────────────

    private void renderStrip() {
        if (strip == null) return;
        strip.removeAllViews();
        LinearLayout pill = hbox();
        pill.setBackground(rounded(theme.pill, 16));
        pill.setPadding(dp(4), 0, dp(4), 0);
        strip.addView(pill, new LinearLayout.LayoutParams(MATCH, MATCH));

        if (resizing) {
            addResizeBar(pill);
            return;
        }
        if (listening) {
            TextView l = label("🎤  گوێ دەگرم... قسە بکە", 15, theme.stripText);
            l.setGravity(Gravity.CENTER);
            pill.addView(l, new LinearLayout.LayoutParams(0, MATCH, 1));
            TextView stop = label("وەستان", 13.5f, 0xFFFFFFFF);
            stop.setGravity(Gravity.CENTER);
            stop.setPadding(dp(14), 0, dp(14), 0);
            stop.setBackground(rounded(0xFFED2024, 12));
            stop.setOnClickListener(v -> stopVoice());
            pill.addView(stop, new LinearLayout.LayoutParams(WRAP, dp(34)));
            return;
        }
        if (zhBuf.length() > 0) {
            android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout row = hbox();
            hs.addView(row);
            for (int i = 0; i < zhCands.size(); i++) {
                final Pinyin.Cand c = zhCands.get(i);
                TextView t = label(c.text, 19, i == 0 ? theme.text : theme.stripText);
                if (i == 0) t.setTypeface(Typeface.DEFAULT_BOLD);
                t.setGravity(Gravity.CENTER);
                t.setPadding(dp(12), 0, dp(12), 0);
                t.setOnClickListener(v -> {
                    onFeedback();
                    pickZh(c);
                });
                row.addView(t, new LinearLayout.LayoutParams(WRAP, dp(40)));
            }
            if (zhCands.isEmpty()) row.addView(label("  " + zhBuf, 16, theme.subText));
            pill.addView(hs, new LinearLayout.LayoutParams(MATCH, MATCH));
            return;
        }
        if (editingLayout) {
            TextView msg = label("دوو پیت هەڵبژێرە، شوێنیان دەگۆڕدرێت", 13.5f, theme.stripText);
            msg.setGravity(Gravity.CENTER);
            pill.addView(msg, new LinearLayout.LayoutParams(0, MATCH, 1));
            TextView reset = label("بنەڕەت", 13.5f, theme.text);
            reset.setGravity(Gravity.CENTER);
            reset.setPadding(dp(12), 0, dp(12), 0);
            reset.setBackground(rounded(theme.key, 12));
            reset.setOnClickListener(v -> {
                Prefs.put(this, Prefs.SWAPS + base.lang, "");
                buildBase();
                startLayoutEdit();
                toast("ڕیزبەندی بنەڕەت گەڕایەوە");
            });
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(WRAP, dp(34));
            rl.setMargins(dp(4), 0, dp(4), 0);
            pill.addView(reset, rl);
            TextView done = label("تەواو ✓", 13.5f, 0xFFFFFFFF);
            done.setGravity(Gravity.CENTER);
            done.setPadding(dp(14), 0, dp(14), 0);
            done.setBackground(rounded(theme.accent, 12));
            done.setOnClickListener(v -> stopLayoutEdit());
            pill.addView(done, rl);
            return;
        }
        if (!suggestions.isEmpty() && !forceTools && panel == null) {
            IconView more = icon("left", theme.stripText, v -> {
                forceTools = true;
                renderStrip();
            });
            pill.addView(more, new LinearLayout.LayoutParams(dp(40), MATCH));
            for (int i = 0; i < suggestions.size(); i++) {
                final String s = suggestions.get(i);
                TextView t = label(s, 17, i == 0 ? theme.text : theme.stripText);
                if (i == 0) t.setTypeface(font, Typeface.BOLD);
                t.setGravity(Gravity.CENTER);
                t.setSingleLine(true);
                t.setEllipsize(TextUtils.TruncateAt.END);
                t.setOnClickListener(v -> {
                    onFeedback();
                    pickSuggestion(s);
                });
                pill.addView(t, new LinearLayout.LayoutParams(0, MATCH, 1));
                if (i < suggestions.size() - 1) {
                    View div = new View(this);
                    div.setBackgroundColor(theme.subText);
                    div.setAlpha(0.3f);
                    pill.addView(div, new LinearLayout.LayoutParams(dp(1), dp(20)));
                }
            }
            return;
        }

        // photo → settings
        PhotoView logo = new PhotoView(this, theme.accent);
        logo.setOnClickListener(v -> {
            onFeedback();
            openSettings();
        });
        pill.addView(logo, new LinearLayout.LayoutParams(0, MATCH, 1));
        addTool(pill, "cursor", v -> showEditPanel(), false);
        addTool(pill, "palette", v -> showStyle(0), false);
        addTool(pill, "clip", v -> showClipboard(), false);
        addTool(pill, "font", v -> showFonts(), anyFancy());
        addTool(pill, "emoji", v -> openEmoji(), false);
        addTool(pill, "chat", v -> showPhrases(1), false);
        addTool(pill, "scan", v -> showBarcodePanel(0), false);
        addTool(pill, "translit", v -> toggleTranslit(), translit);
        addTool(pill, "sparkle", v -> showToolsPanel(), false);
    }

    private void addTool(LinearLayout pill, String name, View.OnClickListener l, boolean active) {
        IconView v = icon(name, active ? theme.accent : theme.stripText, l);
        if (active) {
            GradientDrawable g = rounded(theme.key, 12);
            v.setBackground(g);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(38), 1);
        lp.setMargins(dp(1), 0, dp(1), 0);
        pill.addView(v, lp);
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
    }

    private void openSettings() {
        Intent i = new Intent(this, SettingsActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
    }

    // ───────────────────────── panels ─────────────────────────

    private void showPanel(View v) {
        if (editingLayout) {
            editingLayout = false;
            swapFirst = null;
            kv.setEditMode(false, null);
        }
        resizing = false;
        if (panel != null) area.removeView(panel);
        panel = v;
        area.addView(v, new FrameLayout.LayoutParams(MATCH, kv.desiredHeight()));
        kv.setVisibility(View.INVISIBLE);
        suggestions.clear();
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

    /** Panel title bar: [→ back] title ........ [extra actions] (right-to-left). */
    private LinearLayout panelHeader(LinearLayout box, String title) {
        LinearLayout head = hbox();
        head.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        head.setPadding(dp(8), dp(2), dp(8), dp(2));
        IconView back = icon("back", theme.text, v -> closePanel());
        back.setBackground(rounded(theme.special, 20));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(40), dp(40));
        head.addView(back, blp);
        TextView t = label(title, 17, theme.text);
        t.setPadding(dp(12), 0, dp(12), 0);
        head.addView(t, new LinearLayout.LayoutParams(0, WRAP, 1));
        box.addView(head, new LinearLayout.LayoutParams(MATCH, dp(48)));
        View line = new View(this);
        line.setBackgroundColor(theme.shadow);
        line.setAlpha(0.5f);
        box.addView(line, new LinearLayout.LayoutParams(MATCH, dp(1)));
        return head;
    }

    private TextView note(String s) {
        TextView t = label(s, 14.5f, theme.subText);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(28), dp(16), dp(16));
        t.setLineSpacing(dp(4), 1f);
        return t;
    }

    // ── clipboard ──
    private void showClipboard() {
        commitComposing();
        LinearLayout box = vbox();
        LinearLayout head = panelHeader(box, "لەبەرگرتنەوەکان");
        IconView edit = icon("edit", clipEdit ? theme.accent : theme.text, v -> {
            clipEdit = !clipEdit;
            showClipboard();
        });
        head.addView(edit, new LinearLayout.LayoutParams(dp(40), dp(40)));
        IconView trash = icon("trash", theme.text, v -> {
            clips.clearUnpinned();
            showClipboard();
        });
        head.addView(trash, new LinearLayout.LayoutParams(dp(40), dp(40)));

        ScrollView sv = new ScrollView(this);
        LinearLayout list = vbox();
        list.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        list.setPadding(dp(8), dp(8), dp(8), dp(8));
        sv.addView(list);
        box.addView(sv, new LinearLayout.LayoutParams(MATCH, 0, 1));

        if (!pClip) {
            list.addView(note("مێژووی لەبەرگرتنەوە لە ڕێکخستنەکان کوژاوەتەوە."));
        } else if (clips.items.isEmpty()) {
            list.addView(note("هێشتا هیچ شتێک کۆپی نەکراوە.\nهەر شتێک کۆپی بکەیت لێرە دەمێنێتەوە."));
        }
        LinearLayout row = null;
        for (int i = 0; i < clips.items.size(); i++) {
            final int idx = i;
            final ClipStore.Item it = clips.items.get(i);
            if (i % 2 == 0) {
                row = hbox();
                row.setGravity(Gravity.TOP);
                list.addView(row, new LinearLayout.LayoutParams(MATCH, WRAP));
            }
            FrameLayout card = new FrameLayout(this);
            card.setBackground(tileBg(theme.key));
            TextView t = label(it.text, 15, theme.text);
            t.setMaxLines(4);
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setPadding(dp(12), dp(12), dp(12), dp(12));
            t.setMinHeight(dp(64));
            card.addView(t, new FrameLayout.LayoutParams(MATCH, WRAP));
            card.setOnClickListener(v -> {
                onFeedback();
                if (clipEdit) {
                    clips.togglePin(idx);
                    showClipboard();
                } else {
                    commit(it.text);
                }
            });
            if (it.pin || clipEdit) {
                IconView pin = new IconView(this, "pin", it.pin ? theme.accent : theme.subText);
                pin.setIcon("pin", it.pin ? theme.accent : theme.subText, it.pin);
                pin.setClickable(false);
                FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.TOP | Gravity.START);
                plp.setMargins(dp(4), dp(4), 0, 0);
                card.addView(pin, plp);
            }
            if (clipEdit) {
                IconView del = icon("close", theme.enterText, v -> {
                    clips.remove(idx);
                    showClipboard();
                });
                del.setBackground(rounded(0xFFED2024, 12));
                FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.TOP | Gravity.END);
                dlp.setMargins(0, dp(4), dp(4), 0);
                card.addView(del, dlp);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP, 1);
            lp.setMargins(dp(4), dp(4), dp(4), dp(4));
            row.addView(card, lp);
        }
        if (row != null && clips.items.size() % 2 == 1) {
            row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        }
        if (clipEdit && !clips.items.isEmpty()) {
            TextView hint = label("دەستلێدان: جێگیرکردن 📌   ·   ✕ سڕینەوە", 12, theme.subText);
            hint.setGravity(Gravity.CENTER);
            box.addView(hint, new LinearLayout.LayoutParams(MATCH, dp(22)));
        }
        showPanel(box);
    }

    // ── emoji ──
    private void loadEmoji() {
        if (emojiGroups != null) return;
        emojiGroups = new ArrayList<>();
        for (int i = 0; i < 9; i++) emojiGroups.add(new ArrayList<>());
        Paint p = new Paint();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(getAssets().open("emoji.txt"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                String[] f = line.split("\t");
                if (f.length < 3) continue;
                int g = Integer.parseInt(f[0]);
                if (g < 0 || g >= 9) continue;
                if (!p.hasGlyph(f[1])) continue;   // hide emoji this phone cannot draw
                emojiGroups.get(g).add(f[1]);
                if ("1".equals(f[2])) toneable.add(f[1]);
            }
        } catch (Exception ignored) {
        }
    }

    private void addRecentEmoji(String e) {
        String r = Prefs.s(this, Prefs.RECENT_EMOJI, "");
        List<String> l = new ArrayList<>();
        l.add(e);
        for (String x : r.split(" ")) if (!x.isEmpty() && !x.equals(e) && l.size() < 48) l.add(x);
        Prefs.put(this, Prefs.RECENT_EMOJI, TextUtils.join(" ", l));
    }

    private void openEmoji() {
        showEmoji(Prefs.s(this, Prefs.RECENT_EMOJI, "").isEmpty() ? 1 : 0);
    }

    private static String withTone(String e, String tone) {
        int first = e.codePointAt(0);
        int n = Character.charCount(first);
        String rest = e.substring(n);
        if (rest.startsWith("️")) rest = rest.substring(1);
        return e.substring(0, n) + tone + rest;
    }

    private void showEmoji(int cat) {
        commitComposing();
        if (cat == 10) {
            showKurdistan(EMOJI_ORDER);
            return;
        }
        loadEmoji();
        FrameLayout frame = new FrameLayout(this);
        LinearLayout box = vbox();
        frame.addView(box, new FrameLayout.LayoutParams(MATCH, MATCH));

        final List<String> list = new ArrayList<>();
        if (cat == 0) {
            for (String e : Prefs.s(this, Prefs.RECENT_EMOJI, "").split(" ")) if (!e.isEmpty()) list.add(e);
        } else {
            list.addAll(emojiGroups.get(cat - 1));
        }

        final LinearLayout toneBar = hbox();
        toneBar.setVisibility(View.GONE);
        toneBar.setBackground(tileBg(theme.popupBg));
        toneBar.setElevation(dp(6));
        toneBar.setPadding(dp(6), dp(4), dp(6), dp(4));

        GridView g = new GridView(this);
        g.setNumColumns(8);
        g.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        g.setVerticalScrollBarEnabled(false);
        g.setPadding(dp(4), dp(4), dp(4), 0);
        g.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return list.size(); }
            @Override public Object getItem(int p) { return list.get(p); }
            @Override public long getItemId(int p) { return p; }
            @Override public View getView(int p, View convert, ViewGroup parent) {
                TextView tv = convert instanceof TextView ? (TextView) convert : new TextView(ProfessorIME.this);
                tv.setText(list.get(p));
                tv.setTextSize(27);
                tv.setGravity(Gravity.CENTER);
                tv.setPadding(0, dp(6), 0, dp(6));
                return tv;
            }
        });
        g.setOnItemClickListener((parent, view, pos, id) -> {
            String e = list.get(pos);
            onFeedback();
            toneBar.setVisibility(View.GONE);
            commit(e);
            addRecentEmoji(e);
        });
        g.setOnItemLongClickListener((parent, view, pos, id) -> {
            final String e = list.get(pos);
            if (!toneable.contains(e)) return false;
            onFeedback();
            toneBar.removeAllViews();
            List<String> variants = new ArrayList<>();
            variants.add(e);
            for (String t : TONES) variants.add(withTone(e, t));
            for (final String v : variants) {
                TextView tv = label(v, 28, theme.text);
                tv.setPadding(dp(6), dp(2), dp(6), dp(2));
                tv.setOnClickListener(x -> {
                    onFeedback();
                    commit(v);
                    addRecentEmoji(v);
                    toneBar.setVisibility(View.GONE);
                });
                toneBar.addView(tv);
            }
            toneBar.setVisibility(View.VISIBLE);
            return true;
        });
        if (list.isEmpty()) box.addView(note("هێشتا ئیمۆجیت بەکارنەهێناوە"));
        box.addView(g, new LinearLayout.LayoutParams(MATCH, 0, 1));

        box.addView(emojiTabs(cat, EMOJI_ORDER), emojiTabsLp());

        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        blp.setMargins(0, dp(8), 0, 0);
        frame.addView(toneBar, blp);
        showPanel(frame);
    }

    // ── themes ──
    private void setStyleNormal(boolean normal) {
        styleNormal = normal;
        Prefs.put(this, Prefs.STYLE_NORMAL, normal);
        theme = Theme.get(Prefs.s(this, Prefs.THEME, "light"));
        applyLook();
    }

    /** Style panel: [my style | normal] switch, then tabs for theme / font / key shape. */
    private void showStyle(int tab) {
        if (tab == 0) {
            showThemes();
            return;
        }
        LinearLayout box = vbox();
        styleHeader(box, tab);
        ScrollView sv = new ScrollView(this);
        LinearLayout list = vbox();
        list.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        list.setPadding(dp(8), dp(4), dp(8), dp(8));
        sv.addView(list);
        box.addView(sv, new LinearLayout.LayoutParams(MATCH, 0, 1));
        if (tab == 1) {
            LinearLayout row = null;
            for (int i = 0; i < Fonts.IDS.length; i++) {
                final String id = Fonts.IDS[i];
                if (i % 2 == 0) {
                    row = hbox();
                    list.addView(row, new LinearLayout.LayoutParams(MATCH, dp(64)));
                }
                boolean on = !styleNormal && id.equals(pFont);
                LinearLayout card = vbox();
                card.setGravity(Gravity.CENTER);
                card.setBackground(tileBg(on ? theme.accent : theme.key));
                TextView sample = label("کوردستان Aa ١٢٣", 18, on ? 0xFFFFFFFF : theme.text);
                sample.setTypeface(Fonts.get(this, id));
                card.addView(sample);
                TextView nm = label(Fonts.NAMES[i], 11, on ? 0xFFFFFFFF : theme.subText);
                card.addView(nm);
                card.setOnClickListener(v -> {
                    onFeedback();
                    pFont = id;
                    Prefs.put(this, Prefs.KEY_FONT, id);
                    setStyleNormal(false);
                    showStyle(1);
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, MATCH, 1);
                lp.setMargins(dp(4), dp(4), dp(4), dp(4));
                row.addView(card, lp);
            }
        } else {
            String[] ids = {"round", "square", "pill", "bubble", "flat", "outline"};
            String[] names = {"گۆشەخڕ", "چوارگۆشە", "کەپسوولی", "بازنەیی", "بێ چوارچێوە", "هێڵکاری"};
            float[] radii = {8, 2, 20, 30, 8, 8};
            LinearLayout row = null;
            for (int i = 0; i < ids.length; i++) {
                final String id = ids[i];
                if (i % 3 == 0) {
                    row = hbox();
                    list.addView(row, new LinearLayout.LayoutParams(MATCH, dp(70)));
                }
                boolean on = !styleNormal && id.equals(pShape);
                LinearLayout card = vbox();
                card.setGravity(Gravity.CENTER);
                GradientDrawable cb = rounded(theme.special, 12);
                if (on) cb.setStroke(dp(3), theme.accent);
                card.setBackground(cb);
                View sample = new View(this);
                GradientDrawable kd = rounded(id.equals("flat") ? 0 : theme.key, radii[i]);
                if (id.equals("outline")) {
                    kd.setColor(0);
                    kd.setStroke(dp(1.5f), theme.subText);
                }
                sample.setBackground(kd);
                card.addView(sample, new LinearLayout.LayoutParams(dp(id.equals("bubble") ? 30 : 46), dp(30)));
                TextView nm = label(names[i], 12, theme.text);
                nm.setPadding(0, dp(4), 0, 0);
                card.addView(nm);
                card.setOnClickListener(v -> {
                    onFeedback();
                    pShape = id;
                    Prefs.put(this, Prefs.KEY_SHAPE, id);
                    setStyleNormal(false);
                    showStyle(2);
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, MATCH, 1);
                lp.setMargins(dp(4), dp(4), dp(4), dp(4));
                row.addView(card, lp);
            }
            TextView t = label("قەبارەی پیتەکان", 14, theme.text);
            t.setPadding(dp(4), dp(10), dp(4), dp(4));
            list.addView(t);
            LinearLayout sizes = hbox();
            int[] vals = {70, 85, 100, 115, 130, 150};
            String[] sn = {"زۆر بچووک", "بچووک", "ئاسایی", "گەورە", "زۆر گەورە", "گەورەترین"};
            for (int i = 0; i < vals.length; i++) {
                final int val = vals[i];
                boolean on = !styleNormal && pLabel == val;
                View b = tile(sn[i], null, on ? theme.accent : theme.key, on ? 0xFFFFFFFF : theme.text, 13, v -> {
                    pLabel = val;
                    Prefs.put(this, Prefs.LABEL_SIZE, val);
                    setStyleNormal(false);
                    showStyle(2);
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(42), 1);
                lp.setMargins(dp(2), 0, dp(2), 0);
                sizes.addView(b, lp);
            }
            list.addView(sizes);
            TextView lt = label("ڕیزبەندیی پیتەکانی سۆرانی", 14, theme.text);
            lt.setPadding(dp(4), dp(12), dp(4), dp(4));
            list.addView(lt);
            LinearLayout lrow = hbox();
            String[] ln = {"ستاندارد", "پرۆفیسۆر", "کلاسیک", "ئەلفوبێیی", "فارسی"};
            String[] lid = {"standard", "pro", "classic", "alpha", "persian"};
            for (int i = 0; i < 5; i++) {
                final String layoutId = lid[i];
                boolean on = layoutId.equals(Prefs.soLayout(this));
                View b = tile(ln[i], null, on ? theme.accent : theme.key, on ? 0xFFFFFFFF : theme.text, 12.5f, v -> {
                    Prefs.put(this, Prefs.SO_LAYOUT, layoutId);
                    buildBase();
                    showStyle(2);
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), 1);
                lp.setMargins(dp(2), 0, dp(2), 0);
                lrow.addView(b, lp);
            }
            list.addView(lrow);
            optionRow(list, "قەڵەوی پیت (بۆڵد)", new String[]{"تەنک", "ئاسایی", "نیوە قەڵەو", "قەڵەو", "زۆر قەڵەو"},
                    new int[]{300, 400, 600, 750, 900}, pWeight, Prefs.LABEL_WEIGHT);
            optionRow(list, "بۆشایی نێوان دوگمەکان", new String[]{"نزیک", "ئاسایی", "دوور", "زۆر دوور"},
                    new int[]{40, 100, 160, 220}, pGap, Prefs.KEY_GAP);
        }
        showPanel(box);
    }

    private void optionRow(LinearLayout list, String title, String[] names, int[] vals, int current, String key) {
        TextView t = label(title, 14, theme.text);
        t.setPadding(dp(4), dp(12), dp(4), dp(4));
        list.addView(t);
        LinearLayout row = hbox();
        for (int i = 0; i < vals.length; i++) {
            final int val = vals[i];
            boolean on = !styleNormal && current == val;
            View b = tile(names[i], null, on ? theme.accent : theme.key, on ? 0xFFFFFFFF : theme.text, 12.5f, v -> {
                Prefs.put(this, key, val);
                if (key.equals(Prefs.LABEL_WEIGHT)) pWeight = val;
                else pGap = val;
                setStyleNormal(false);
                showStyle(2);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(42), 1);
            lp.setMargins(dp(2), 0, dp(2), 0);
            row.addView(b, lp);
        }
        list.addView(row);
    }

    private void styleHeader(LinearLayout box, int tab) {
        panelHeader(box, "ستایلی کیبۆرد");
        // my style / normal switch
        LinearLayout seg = hbox();
        seg.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        seg.setBackground(rounded(theme.pill, 14));
        seg.setPadding(dp(3), dp(3), dp(3), dp(3));
        String[] segNames = {"✦ ستایلی من", "ستایلی ئاسایی"};
        for (int i = 0; i < 2; i++) {
            final boolean normal = i == 1;
            boolean on = normal == styleNormal;
            TextView t = label(segNames[i], 13.5f, on ? 0xFFFFFFFF : theme.text);
            t.setGravity(Gravity.CENTER);
            if (on) t.setBackground(rounded(theme.accent, 12));
            t.setOnClickListener(v -> {
                onFeedback();
                setStyleNormal(normal);
                showStyle(tab);
            });
            seg.addView(t, new LinearLayout.LayoutParams(0, dp(32), 1));
        }
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(MATCH, WRAP);
        slp.setMargins(dp(10), dp(6), dp(10), dp(2));
        box.addView(seg, slp);
        // tabs
        LinearLayout tabs = hbox();
        tabs.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        String[] tn = {"ستایل و ڕەنگ", "فۆنتی پیتەکان", "پیت و دوگمە"};
        for (int i = 0; i < 3; i++) {
            final int ti = i;
            TextView t = label(tn[i], 14, i == tab ? theme.accent : theme.subText);
            t.setGravity(Gravity.CENTER);
            if (i == tab) t.setTypeface(font, Typeface.BOLD);
            t.setOnClickListener(v -> showStyle(ti));
            tabs.addView(t, new LinearLayout.LayoutParams(0, dp(34), 1));
        }
        box.addView(tabs);
    }

    // Design presets: arrangement + theme + key shape
    private static final String[] P_NAMES = {"ستاندارد", "پرۆفیسۆر", "کلاسیک", "کوردستان", "شەو", "ئەلفوبێیی", "فارسی", "ئاسۆ", "زێڕین"};
    private static final String[] P_LAYOUT = {"standard", "pro", "classic", "pro", "classic", "alpha", "persian", "pro", "classic"};
    private static final String[] P_THEME = {"light", "light", "yellow", "kurdistan", "dark", "mint", "ocean", "aurora", "gold"};
    private static final String[] P_SHAPE = {"round", "round", "round", "round", "pill", "square", "bubble", "bubble", "outline"};
    private static final String[] P_SUB = {"وەک کیبۆردی ئاسایی مۆبایل", "٤ ڕیز + Shift", "ژمارە + ٣ ڕیز", "ئاڵای کوردستان", "تاریک و نەرم",
            "بە ڕیزی ئەلفوبێ", "شوێنی پیتی فارسی", "گرادیەنت", "ڕەش و زێڕ"};

    private View presetCard(int i, boolean firstRun) {
        Theme pt = Theme.get(P_THEME[i]);
        boolean on = !firstRun && !styleNormal && P_LAYOUT[i].equals(Prefs.soLayout(this))
                && P_THEME[i].equals(Prefs.s(this, Prefs.THEME, "light")) && P_SHAPE[i].equals(pShape);
        LinearLayout card = vbox();
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        GradientDrawable cb = rounded(theme.special, 14);
        cb.setStroke(dp(on ? 3 : 1), on ? theme.accent : theme.shadow);
        card.setBackground(cb);
        card.setPadding(dp(5), dp(5), dp(5), dp(5));
        FrameLayout pic = new FrameLayout(this);
        pic.setBackground(new Backdrop(pt, null));
        pic.setClipToOutline(true);
        KeyboardView mini = new KeyboardView(this);
        mini.setInteractive(false);
        mini.setTheme(pt);
        mini.setFont(font);
        mini.setHints(false);
        mini.setShape(P_SHAPE[i]);
        mini.setKeyHeightDp(firstRun ? 20 : 16);
        mini.setLayout(Layouts.forLang("so", false, pKuDigits, P_LAYOUT[i]));
        mini.setSpaceLabel("");
        pic.addView(mini, new FrameLayout.LayoutParams(MATCH, WRAP));
        card.addView(pic, new LinearLayout.LayoutParams(MATCH, WRAP));
        TextView nm = label((on ? "✓ " : "") + P_NAMES[i], 14, on ? theme.accent : theme.text);
        nm.setTypeface(font, Typeface.BOLD);
        nm.setPadding(0, dp(5), 0, 0);
        card.addView(nm);
        card.addView(label(P_SUB[i], 11, theme.subText));
        final int idx = i;
        card.setOnClickListener(v -> {
            onFeedback();
            Prefs.put(this, Prefs.SO_LAYOUT, P_LAYOUT[idx]);
            Prefs.put(this, Prefs.THEME, P_THEME[idx]);
            Prefs.put(this, Prefs.KEY_SHAPE, P_SHAPE[idx]);
            Prefs.put(this, Prefs.KEY_FONT, "vazir");
            Prefs.put(this, Prefs.LABEL_WEIGHT, 400);
            Prefs.put(this, Prefs.KEY_GAP, 100);
            Prefs.put(this, Prefs.LABEL_SIZE, 100);
            reloadStyle();
            Prefs.put(this, Prefs.LAYOUT_CHOSEN, true);
            pShape = P_SHAPE[idx];
            if (!"so".equals(lang) && langs.contains("so")) lang = "so";
            setStyleNormal(false);
            buildBase();
            if (firstRun) {
                closePanel();
                toast("دەتوانیت دواتر لە 🎨 بیگۆڕیت");
            } else {
                showThemes();
            }
        });
        return card;
    }

    private LinearLayout layoutCards(boolean firstRun) {
        LinearLayout box = vbox();
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout row = null;
        for (int i = 0; i < P_NAMES.length; i++) {
            if (i % 2 == 0) {
                row = hbox();
                row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                box.addView(row, new LinearLayout.LayoutParams(MATCH, WRAP));
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP, 1);
            lp.setMargins(dp(4), dp(4), dp(4), dp(4));
            row.addView(presetCard(i, firstRun), lp);
        }
        return box;
    }

    private void showLayoutChooser(boolean firstRun) {
        LinearLayout box = vbox();
        TextView t = label("بەخێربێیت بۆ پڕۆفیسۆربۆرد ☀️", 17, theme.text);
        t.setTypeface(font, Typeface.BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(10), 0, dp(2));
        box.addView(t);
        TextView s = label("دیزاینێک هەڵبژێرە (ڕیزبەندی + ڕووکار)", 13.5f, theme.subText);
        s.setGravity(Gravity.CENTER);
        s.setPadding(0, 0, 0, dp(6));
        box.addView(s);
        ScrollView sv = new ScrollView(this);
        LinearLayout inner = vbox();
        inner.setPadding(dp(6), 0, dp(6), dp(6));
        inner.addView(layoutCards(firstRun));
        sv.addView(inner);
        box.addView(sv, new LinearLayout.LayoutParams(MATCH, 0, 1));
        showPanel(box);
    }

    private void showThemes() {
        LinearLayout box = vbox();
        styleHeader(box, 0);
        ScrollView sv = new ScrollView(this);
        LinearLayout list = vbox();
        list.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        list.setPadding(dp(8), dp(6), dp(8), dp(8));
        sv.addView(list);
        box.addView(sv, new LinearLayout.LayoutParams(MATCH, 0, 1));
        TextView lh = label("ستایلەکان (ڕیزبەندی + شێوەی دوگمە + ڕەنگ)", 14, theme.text);
        lh.setTypeface(font, Typeface.BOLD);
        lh.setPadding(dp(6), dp(6), dp(6), dp(2));
        list.addView(lh);
        list.addView(layoutCards(false));
        TextView thTitle = label("ڕەنگەکان (تەنها ڕەنگ دەگۆڕن، ستایلەکەت وەک خۆی دەمێنێت)", 14, theme.text);
        thTitle.setTypeface(font, Typeface.BOLD);
        thTitle.setPadding(dp(6), dp(10), dp(6), dp(2));
        list.addView(thTitle);
        String current = Prefs.s(this, Prefs.THEME, "light");
        LinearLayout row = null;
        for (int i = 0; i < Theme.IDS.length; i++) {
            final String id = Theme.IDS[i];
            Theme th = Theme.get(id);
            if (i % 4 == 0) {
                row = hbox();
                list.addView(row, new LinearLayout.LayoutParams(MATCH, WRAP));
            }
            LinearLayout card = vbox();
            card.setGravity(Gravity.CENTER_HORIZONTAL);
            GradientDrawable bg = th.photo
                    ? new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFF6A3093, 0xFF0F9B0F})
                    : new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{th.bgTop, th.bgBottom});
            bg.setCornerRadius(dp(12));
            boolean sel = id.equals(current);
            bg.setStroke(dp(sel ? 3 : 1), sel ? theme.accent : theme.shadow);
            card.setBackground(bg);
            card.setPadding(dp(8), dp(10), dp(8), dp(8));
            for (int r = 0; r < 3; r++) {
                LinearLayout keys = hbox();
                for (int k = 0; k < 4; k++) {
                    View key = new View(this);
                    boolean sp = r == 2 && (k == 0 || k == 3);
                    key.setBackground(rounded(r == 2 && k == 3 ? th.enterBg : (sp ? th.special : th.key), 3));
                    LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(0, dp(12), 1);
                    klp.setMargins(dp(2), dp(2), dp(2), dp(2));
                    keys.addView(key, klp);
                }
                card.addView(keys, new LinearLayout.LayoutParams(MATCH, WRAP));
            }
            TextView name = label(Theme.NAMES[i], 13, th.text);
            name.setGravity(Gravity.CENTER);
            name.setPadding(0, dp(6), 0, 0);
            card.addView(name);
            card.setOnClickListener(v -> {
                onFeedback();
                if (th.photo) {
                    Intent pick = new Intent(this, SettingsActivity.class);
                    pick.putExtra("pick_bg", true);
                    pick.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(pick);
                    return;
                }
                // colours only: layout, key shape, sizes, spacing and letter style all stay as they are
                Prefs.put(this, Prefs.THEME, id);
                theme = Theme.get(id);
                applyLook();
                renderStrip();
                showThemes();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP, 1);
            lp.setMargins(dp(4), dp(4), dp(4), dp(4));
            row.addView(card, lp);
        }
        showPanel(box);
    }

    // ── fancy fonts ──
    private TextView sectionTitle(String s) {
        TextView t = label(s, 14, theme.text);
        t.setTypeface(font, Typeface.BOLD);
        t.setPadding(dp(6), dp(12), dp(6), dp(4));
        return t;
    }

    private void styleGrid(LinearLayout list, String[] ids, boolean arabic) {
        LinearLayout row = null;
        for (int i = 0; i < ids.length; i++) {
            final String id = ids[i];
            if (i % 3 == 0) {
                row = hbox();
                list.addView(row, new LinearLayout.LayoutParams(MATCH, dp(60)));
            }
            boolean on = arabic ? id.equals(fancyAr) : id.equals(fancy);
            String sample = arabic ? FancyText.apply(null, id, "کوردستان") : FancyText.apply(id, null, "Kurdistan");
            View t = tile(sample, null, on ? theme.accent : theme.key, on ? 0xFFFFFFFF : theme.text, 16, v -> {
                if (arabic) fancyAr = id.equals(fancyAr) ? null : id;
                else fancy = id.equals(fancy) ? null : id;
                setLayout(cur);
                showFonts();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, MATCH, 1);
            lp.setMargins(dp(4), dp(4), dp(4), dp(4));
            row.addView(t, lp);
        }
        if (row != null) {
            for (int k = ids.length % 3; k != 0 && k < 3; k++) row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        }
    }

    private void showFonts() {
        commitComposing();
        LinearLayout box = vbox();
        LinearLayout head = panelHeader(box, "فۆنتی جوان");
        if (anyFancy()) {
            TextView off = label("کوژاندنەوە", 14, theme.accent);
            off.setPadding(dp(10), dp(6), dp(10), dp(6));
            off.setOnClickListener(v -> {
                fancy = null;
                fancyAr = null;
                setLayout(cur);
                closePanel();
            });
            head.addView(off);
        }
        ScrollView sv = new ScrollView(this);
        LinearLayout list = vbox();
        list.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        list.setPadding(dp(8), 0, dp(8), dp(10));
        sv.addView(list);
        box.addView(sv, new LinearLayout.LayoutParams(MATCH, 0, 1));

        View nas = tile("✒  نووسینەکەت بکە بە وێنەی نەستەعلیق و بینێرە", null, theme.accent, 0xFFFFFFFF, 14,
                v -> sendNastaliqImage());
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(MATCH, dp(52));
        nlp.setMargins(dp(4), dp(10), dp(4), 0);
        list.addView(nas, nlp);

        list.addView(sectionTitle("ستایلی کوردی و عەرەبی"));
        styleGrid(list, FancyText.AR_IDS, true);
        list.addView(sectionTitle("ستایلی ئینگلیزی و لاتینی"));
        styleGrid(list, FancyText.IDS, false);

        list.addView(sectionTitle("چوارچێوە بۆ ناو و دەق"));
        LinearLayout row = null;
        for (int i = 0; i < FancyText.FRAMES.length; i++) {
            final String[] fr = FancyText.FRAMES[i];
            if (i % 4 == 0) {
                row = hbox();
                list.addView(row, new LinearLayout.LayoutParams(MATCH, dp(52)));
            }
            View t = tile(fr[0] + " ناو " + fr[1], null, theme.key, theme.text, 14,
                    v -> transform(x -> fr[0] + " " + x.trim() + " " + fr[1]));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, MATCH, 1);
            lp.setMargins(dp(4), dp(4), dp(4), dp(4));
            row.addView(t, lp);
        }
        TextView hint = label("ستایلی کوردی و ئینگلیزی دەکرێت پێکەوە چالاک بن. لە هەموو ئەپەکاندا کار دەکەن.\n"
                + "نەستەعلیق لە یونیکۆددا نییە، بۆیە وەک وێنە دەنێردرێت.", 12, theme.subText);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(dp(4), dp(10), dp(4), 0);
        list.addView(hint);
        showPanel(box);
    }

    /** Renders the selection (or the whole field) in Nastaliq and sends it as a picture. */
    private void sendNastaliqImage() {
        String text = fieldText().trim();
        if (text.isEmpty()) {
            toast("سەرەتا دەقەکە بنووسە، پاشان ئەم دوگمەیە دابگرە");
            return;
        }
        try {
            android.graphics.Typeface nas = Fonts.get(this, "nastaliq");
            android.text.TextPaint tp = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);
            tp.setTypeface(nas);
            tp.setTextSize(72);
            tp.setColor(0xFF1B1B1B);
            int maxW = 1000;
            int w = (int) Math.min(maxW, Math.ceil(android.text.Layout.getDesiredWidth(text, tp)) + 2);
            android.text.StaticLayout sl = android.text.StaticLayout.Builder
                    .obtain(text, 0, text.length(), tp, Math.max(w, 200))
                    .setAlignment(android.text.Layout.Alignment.ALIGN_CENTER)
                    .setIncludePad(true)
                    .setTextDirection(android.text.TextDirectionHeuristics.FIRSTSTRONG_RTL)
                    .build();
            int pad = 56;
            int bw = sl.getWidth() + pad * 2, bh = sl.getHeight() + pad * 2;
            android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(bw, bh, android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas c = new android.graphics.Canvas(bmp);
            Paint bgp = new Paint(Paint.ANTI_ALIAS_FLAG);
            bgp.setShader(new android.graphics.LinearGradient(0, 0, bw, bh, 0xFFFFFBF2, 0xFFF3E7CF,
                    android.graphics.Shader.TileMode.CLAMP));
            c.drawRoundRect(new android.graphics.RectF(0, 0, bw, bh), 40, 40, bgp);
            Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
            border.setStyle(Paint.Style.STROKE);
            border.setStrokeWidth(4);
            border.setColor(0xFFC9A25A);
            c.drawRoundRect(new android.graphics.RectF(14, 14, bw - 14, bh - 14), 30, 30, border);
            c.translate(pad, pad);
            sl.draw(c);

            sendBitmap(bmp, "nastaliq", "نەستەعلیق");
        } catch (Exception e) {
            toast("دروستکردنی وێنە سەرکەوتوو نەبوو");
        }
    }

    /** Sends a picture into the current app (as an image) or, if it can't take images, via the share sheet. */
    private void sendBitmap(android.graphics.Bitmap bmp, String name, String label) {
        try {
            java.io.File dir = new java.io.File(getCacheDir(), "share");
            if (!dir.exists()) dir.mkdirs();
            java.io.File[] old = dir.listFiles();
            if (old != null) for (java.io.File f : old) f.delete();
            java.io.File out = new java.io.File(dir, name + "_" + System.currentTimeMillis() + ".png");
            try (java.io.FileOutputStream fo = new java.io.FileOutputStream(out)) {
                bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, fo);
            }
            android.net.Uri uri = android.net.Uri.parse("content://" + ImageProvider.AUTHORITY + "/" + out.getName());

            EditorInfo ei = getCurrentInputEditorInfo();
            InputConnection ic = getCurrentInputConnection();
            boolean accepts = false;
            if (ei != null && ei.contentMimeTypes != null) {
                for (String m : ei.contentMimeTypes) {
                    if (android.content.ClipDescription.compareMimeTypes("image/png", m)) accepts = true;
                }
            }
            if (accepts && ic != null) {
                android.view.inputmethod.InputContentInfo info = new android.view.inputmethod.InputContentInfo(
                        uri, new android.content.ClipDescription(label, new String[]{"image/png"}), null);
                boolean ok = ic.commitContent(info, InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null);
                if (ok) {
                    toast("وێنەکە نێردرا ✓");
                    closePanel();
                    return;
                }
            }
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("image/png");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.setClipData(android.content.ClipData.newRawUri(label, uri));
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Intent chooser = Intent.createChooser(send, "ناردنی وێنە");
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(chooser);
        } catch (Exception e) {
            toast("ناردنی وێنە سەرکەوتوو نەبوو");
        }
    }

    // ── Kurdistan flag (there is no Kurdistan flag emoji in Unicode, so it is sent as a sticker) ──
    private static android.graphics.Bitmap flagBitmap(int w, boolean waving) {
        int h = w * 2 / 3;
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c = new android.graphics.Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        android.graphics.Path clip = new android.graphics.Path();
        clip.addRoundRect(new android.graphics.RectF(0, 0, w, h), w * 0.04f, w * 0.04f, android.graphics.Path.Direction.CW);
        c.clipPath(clip);
        p.setColor(0xFFED2024);
        c.drawRect(0, 0, w, h / 3f, p);
        p.setColor(0xFFFFFFFF);
        c.drawRect(0, h / 3f, w, h * 2 / 3f, p);
        p.setColor(0xFF278E43);
        c.drawRect(0, h * 2 / 3f, w, h, p);
        float cx = w / 2f, cy = h / 2f, r1 = h * 0.12f, r2 = h * 0.29f;
        p.setColor(0xFFFEBD11);
        android.graphics.Path sun = new android.graphics.Path();
        int rays = 21;
        for (int i = 0; i < rays; i++) {
            double a = -Math.PI / 2 + i * 2 * Math.PI / rays;
            double half = Math.PI / rays * 0.62;
            float bx1 = cx + (float) Math.cos(a - half) * r1 * 1.05f, by1 = cy + (float) Math.sin(a - half) * r1 * 1.05f;
            float tx = cx + (float) Math.cos(a) * r2, ty = cy + (float) Math.sin(a) * r2;
            float bx2 = cx + (float) Math.cos(a + half) * r1 * 1.05f, by2 = cy + (float) Math.sin(a + half) * r1 * 1.05f;
            sun.moveTo(bx1, by1);
            sun.lineTo(tx, ty);
            sun.lineTo(bx2, by2);
            sun.close();
        }
        c.drawPath(sun, p);
        c.drawCircle(cx, cy, r1 * 1.12f, p);
        if (waving) {
            Paint sh = new Paint(Paint.ANTI_ALIAS_FLAG);
            sh.setShader(new android.graphics.LinearGradient(0, 0, w, 0,
                    new int[]{0x22000000, 0x00000000, 0x26FFFFFF, 0x00000000, 0x22000000}, null,
                    android.graphics.Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, sh);
        }
        return b;
    }

    private static final String[] KURDISTAN_TEXT = {
            "☀️", "🟥⬜🟩", "🔴⚪🟢", "❤️🤍💚", "🟥⬜🟩☀️", "❤️🤍💚☀️", "☀️ کوردستان ☀️", "بژی کوردستان ☀️",
            "🔥 نەورۆز پیرۆز 🔥", "❤️🤍💚 Kurdistan", "🏔️ کوردستان", "☀️❤️"
    };

    private void showKurdistan(int[] order) {
        LinearLayout box = vbox();
        ScrollView sv = new ScrollView(this);
        LinearLayout list = vbox();
        list.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        list.setPadding(dp(10), dp(8), dp(10), dp(8));
        sv.addView(list);
        box.addView(sv, new LinearLayout.LayoutParams(MATCH, 0, 1));

        LinearLayout stickers = hbox();
        for (int i = 0; i < 2; i++) {
            final boolean waving = i == 1;
            android.widget.ImageView iv = new android.widget.ImageView(this);
            iv.setImageBitmap(flagBitmap(300, waving));
            iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            iv.setPadding(dp(6), dp(6), dp(6), dp(6));
            iv.setBackground(tileBg(theme.key));
            iv.setOnClickListener(v -> {
                onFeedback();
                sendBitmap(flagBitmap(512, waving), "kurdistan", "ئاڵای کوردستان");
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(78), 1);
            lp.setMargins(dp(4), 0, dp(4), 0);
            stickers.addView(iv, lp);
        }
        list.addView(stickers);
        TextView hint = label("ئاڵای کوردستان لە ئیمۆجیی یونیکۆددا نییە، بۆیە وەک ستیکەر دەنێردرێت. ئەمانەی خوارەوەش وەک دەق دەچن:",
                12, theme.subText);
        hint.setPadding(dp(4), dp(8), dp(4), dp(6));
        list.addView(hint);
        LinearLayout row = null;
        for (int i = 0; i < KURDISTAN_TEXT.length; i++) {
            final String t = KURDISTAN_TEXT[i];
            if (i % 3 == 0) {
                row = hbox();
                list.addView(row, new LinearLayout.LayoutParams(MATCH, dp(50)));
            }
            View b = tile(t, null, theme.key, theme.text, 16, v -> {
                commit(t);
                if (!t.contains(" ")) addRecentEmoji(t);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, MATCH, 1);
            lp.setMargins(dp(4), dp(3), dp(4), dp(3));
            row.addView(b, lp);
        }
        box.addView(emojiTabs(10, order), emojiTabsLp());
        showPanel(box);
    }

    private LinearLayout.LayoutParams emojiTabsLp() {
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(MATCH, dp(44));
        tlp.setMargins(dp(6), dp(2), dp(6), dp(6));
        return tlp;
    }

    private static final int[] EMOJI_ORDER = {0, 10, 1, 2, 3, 4, 5, 6, 7, 8, 9};

    private LinearLayout emojiTabs(int cat, int[] order) {
        LinearLayout tabs = hbox();
        tabs.setBackground(rounded(theme.pill, 16));
        TextView abc = label(base != null ? base.abcLabel : "ABC", 13, theme.stripText);
        abc.setGravity(Gravity.CENTER);
        abc.setOnClickListener(v -> closePanel());
        tabs.addView(abc, new LinearLayout.LayoutParams(0, MATCH, 1.4f));
        for (final int c : order) {
            String lab = c == 10 ? "☀️" : EMOJI_TABS[c];
            TextView t = label(lab, 17, theme.text);
            t.setGravity(Gravity.CENTER);
            t.setAlpha(c == cat ? 1f : 0.55f);
            if (c == cat) t.setBackground(rounded(theme.key, 12));
            t.setOnClickListener(v -> showEmoji(c));
            tabs.addView(t, new LinearLayout.LayoutParams(0, dp(36), 1));
        }
        IconView del = icon("del", theme.stripText, v -> handleDelete());
        tabs.addView(del, new LinearLayout.LayoutParams(0, MATCH, 1.3f));
        return tabs;
    }

    // ── edit / cursor panel ──
    private void sendKey(int code, int meta) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        commitComposing();
        long t = SystemClock.uptimeMillis();
        ic.sendKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0, meta));
        ic.sendKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, code, 0, meta));
    }

    private int selMeta() {
        return selMode ? SHIFTM : 0;
    }

    private void menuAction(int id) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.performContextMenuAction(id);
    }

    private View editKey(String text, String iconName, boolean light, Runnable r) {
        boolean hl = "select".equals(text) && selMode;
        String shown = "select".equals(text) ? "دیاریکردن" : text;
        int bg = hl ? theme.accent : (light ? theme.key : theme.special);
        int fg = hl ? 0xFFFFFFFF : theme.text;
        return tile(shown, iconName, bg, fg, 14, v -> r.run());
    }

    private void addCell(LinearLayout parent, View v, float weight) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, 0, weight);
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        parent.addView(v, lp);
    }

    private void showEditPanel() {
        commitComposing();
        LinearLayout box = vbox();
        panelHeader(box, "دەستکاری دەق");
        LinearLayout body = hbox();
        body.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        body.setPadding(dp(6), dp(4), dp(6), dp(6));
        box.addView(body, new LinearLayout.LayoutParams(MATCH, 0, 1));

        // left column: actions (white tiles)
        LinearLayout c0 = vbox();
        addCell(c0, editKey("هەمووی", null, true, () -> menuAction(android.R.id.selectAll)), 1);
        addCell(c0, editKey("کۆپی", null, true, () -> menuAction(android.R.id.copy)), 1);
        addCell(c0, editKey("بڕین", null, true, () -> menuAction(android.R.id.cut)), 1);
        addCell(c0, editKey("لکاندن", null, true, () -> menuAction(android.R.id.paste)), 1);
        addCell(c0, editKey("", "del", true, this::handleDelete), 1);
        body.addView(c0, new LinearLayout.LayoutParams(0, MATCH, 1.1f));

        // arrows block
        LinearLayout c1 = vbox();
        addCell(c1, editKey("", "left", false, () -> sendKey(KeyEvent.KEYCODE_DPAD_LEFT, selMeta())), 3);
        addCell(c1, editKey("", "start", false, () -> sendKey(KeyEvent.KEYCODE_MOVE_HOME, CTRL | selMeta())), 1);
        body.addView(c1, new LinearLayout.LayoutParams(0, MATCH, 1));

        LinearLayout c2 = vbox();
        addCell(c2, editKey("", "up", false, () -> sendKey(KeyEvent.KEYCODE_DPAD_UP, selMeta())), 1);
        addCell(c2, editKey("select", null, false, () -> {
            selMode = !selMode;
            showEditPanel();
        }), 1);
        addCell(c2, editKey("", "down", false, () -> sendKey(KeyEvent.KEYCODE_DPAD_DOWN, selMeta())), 1);
        LinearLayout ur = hbox();
        View undo = editKey("", "undo", false, () -> sendKey(KeyEvent.KEYCODE_Z, CTRL));
        View redo = editKey("", "redo", false, () -> sendKey(KeyEvent.KEYCODE_Z, CTRL | SHIFTM));
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(0, MATCH, 1);
        ulp.setMargins(0, 0, dp(4), 0);
        ur.addView(undo, ulp);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, MATCH, 1);
        rlp.setMargins(dp(4), 0, 0, 0);
        ur.addView(redo, rlp);
        addCell(c2, ur, 1);
        body.addView(c2, new LinearLayout.LayoutParams(0, MATCH, 1));

        LinearLayout c3 = vbox();
        addCell(c3, editKey("", "right", false, () -> sendKey(KeyEvent.KEYCODE_DPAD_RIGHT, selMeta())), 3);
        addCell(c3, editKey("", "end", false, () -> sendKey(KeyEvent.KEYCODE_MOVE_END, CTRL | selMeta())), 1);
        body.addView(c3, new LinearLayout.LayoutParams(0, MATCH, 1));

        showPanel(box);
    }

    // ── text tools ──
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

    // ───────── tools panel, in tabs ─────────
    private static final class Tool {
        final String name, icon;
        final Runnable run;
        final boolean stay;   // stay on the tools panel after running

        Tool(String name, String icon, boolean stay, Runnable run) {
            this.name = name;
            this.icon = icon;
            this.stay = stay;
            this.run = run;
        }
    }

    private int toolsTab = 0;
    private static final String[] TOOL_TABS = {"دەق", "ژمارە", "کات و بەروار", "سکان و QR", "زانیاریی من", "کیبۆرد"};

    private List<Tool> toolsFor(int tab) {
        List<Tool> t = new ArrayList<>();
        switch (tab) {
            case 0:
                t.add(new Tool("لاتین ← کوردی", "translit", true, () -> transform(Kurdish::latinToSorani)));
                t.add(new Tool("کوردی ← لاتین", "translit", true, () -> transform(Kurdish::soraniToLatin)));
                t.add(new Tool("چاککردنی ك ي ة", "done", true, () -> transform(x -> Kurdish.fixArabic(x, pAutoR))));
                t.add(new Tool("Aa گەورە / بچووک", "font", true, () -> transform(Kurdish::cycleCase)));
                t.add(new Tool("پیتی گەورەی ڕستە", "font", true, () -> transform(Kurdish::sentenceCase)));
                t.add(new Tool("بۆشایی زیادە", "space", true, () -> transform(Kurdish::collapseSpaces)));
                t.add(new Tool("ڕیزکردنی دێڕەکان", "sparkle", true, () -> transform(Kurdish::sortLines)));
                t.add(new Tool("سڕینەوەی دێڕی دووبارە", "trash", true, () -> transform(Kurdish::uniqueLines)));
                t.add(new Tool("پێچەوانەکردنەوە", "undo", true, () -> transform(x -> new StringBuilder(x).reverse().toString())));
                t.add(new Tool("کۆپیی هەموو", "clip", true, () -> {
                    menuAction(android.R.id.selectAll);
                    menuAction(android.R.id.copy);
                    toast("کۆپی کرا");
                }));
                t.add(new Tool("سڕینەوەی هەموو", "trash", true, () -> {
                    menuAction(android.R.id.selectAll);
                    commit("");
                }));
                t.add(new Tool("زیادکردن بۆ ڕستە ئامادەکان", "chat", true, this::addCurrentToPhrases));
                t.add(new Tool("وشەی نهێنیی بەهێز", "gear", true, this::insertPassword));
                break;
            case 1:
                t.add(new Tool("ژمێرەر =", "calc", true, this::calculate));
                t.add(new Tool("2500 ⇄ 2,500", "calc", true, () -> numberTool(Kurdish::toggleGrouping)));
                t.add(new Tool("١٢٣ ⇄ 123", "calc", true, () -> transform(x -> Kurdish.hasKuDigits(x) ? Kurdish.toLatinDigits(x) : Kurdish.toKuDigits(x))));
                t.add(new Tool("دینار  ٢٬٥٠٠ د.ع", "calc", true, () -> numberTool(x -> Kurdish.group(x) + " د.ع")));
                t.add(new Tool("دۆلار  $2,500", "calc", true, () -> numberTool(x -> "$" + Kurdish.group(Kurdish.toLatinDigits(x)))));
                t.add(new Tool("ژمارە بۆ وشە", "edit", true, this::numberToWords));
                t.add(new Tool("ژمارەی مۆبایل", "chat", true, () -> numberTool(Kurdish::formatPhone)));
                t.add(new Tool("کۆی ژمارەکان", "calc", true, this::sumNumbers));
                t.add(new Tool("ڕێژەی سەدی %", "calc", true, () -> numberTool(x -> x + "٪")));
                t.add(new Tool("ژمارەی هەڕەمەکی", "sparkle", true, () -> {
                    int n = new java.security.SecureRandom().nextInt(100) + 1;
                    commit(kurdishScript() ? Kurdish.toKuDigits(String.valueOf(n)) : String.valueOf(n));
                }));
                break;
            case 2: {
                final boolean kd = pKuDigits || kurdishScript();
                t.add(new Tool("کاتژمێر ٢٤", "gear", true, () -> commit(Kurdish.timeNow(Calendar.getInstance(), kd))));
                t.add(new Tool("کاتژمێر ١٢ (پ.ن / د.ن)", "gear", true, () -> commit(Kurdish.time12(Calendar.getInstance(), kd))));
                t.add(new Tool("بەرواری کوردی", "sparkle", true, () -> commit(Kurdish.kurdishSolarDate(Calendar.getInstance(), kd))));
                t.add(new Tool("بەرواری زایینی", "sparkle", true, () -> commit(Kurdish.gregorianKurdish(Calendar.getInstance(), kd))));
                t.add(new Tool("بەرواری کۆچی", "sparkle", true, () -> commit(Kurdish.hijriDate(kd))));
                t.add(new Tool("بەروار بە ژمارە", "calc", true, () -> commit(Kurdish.numericDate(Calendar.getInstance(), kd))));
                t.add(new Tool("ڕۆژی هەفتە", "sparkle", true, () -> commit(Kurdish.KU_DAYS[Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - 1])));
                t.add(new Tool("بەروار و کات", "gear", true, () -> commit(Kurdish.numericDate(Calendar.getInstance(), kd) + " - " + Kurdish.time12(Calendar.getInstance(), kd))));
                t.add(new Tool("چەند ڕۆژ بۆ نەورۆز", "sparkle", true, () -> commit(Kurdish.daysToNewroz(kd))));
                break;
            }
            case 3:
                t.add(new Tool("هەموو ئامرازەکانی بارکۆد", "qr", false, () -> showBarcodePanel(0)));
                t.add(new Tool("سکانی بارکۆد / QR بە کامێرا", "scan", false, () -> openScan("camera")));
                t.add(new Tool("سکان لە وێنە", "scan", false, () -> openScan("image")));
                t.add(new Tool("QR لە دەقەکە", "qr", true, () -> makeCode("qr")));
                t.add(new Tool("بارکۆد لە دەقەکە", "qr", true, () -> makeCode("code128")));
                t.add(new Tool("QR ی زانیاریی من", "qr", true, () -> {
                    String v = MyInfo.vcard(this);
                    if (v == null) {
                        toast("سەرەتا لە ڕێکخستنەکان «زانیاریی من» پڕ بکەرەوە");
                        return;
                    }
                    sendCode(v, "qr", "کارتی من");
                }));
                t.add(new Tool("QR ی شوێنی ئێستام", "qr", true, () -> toast("سەرەتا 📍 شوێنی ئێستام دابنێ، پاشان هەڵیبژێرە و QR لە دەقەکە دابگرە")));
                break;
            case 4: {
                String[] keys = MyInfo.KEYS;
                for (int k = 0; k < keys.length; k++) {
                    final String v = Prefs.s(this, keys[k], "");
                    if (!v.trim().isEmpty()) t.add(new Tool(MyInfo.NAMES[k], MyInfo.ICONS[k], true, () -> commit(v)));
                }
                t.add(new Tool("📍 شوێنی ئێستام", "globe", true, this::insertLocation));
                t.add(new Tool("دەستکاریی زانیارییەکانم", "edit", false, () -> openSettingsExtra("my_info")));
                break;
            }
            default:
                t.add(new Tool("ستایلی من ⇄ ئاسایی", "palette", true, () -> {
                    setStyleNormal(!styleNormal);
                    toast(styleNormal ? "ستایلی ئاسایی" : "ستایلی خۆت");
                }));
                t.add(new Tool("Aa→ئا", "translit", false, this::toggleTranslit));
                t.add(new Tool("🎤 نووسینی دەنگی", "mic", false, this::startVoice));
                t.add(new Tool("زمانەکان", "globe", false, this::showLanguages));
                t.add(new Tool("ڕستە ئامادەکان", "chat", false, () -> showPhrases(1)));
                t.add(new Tool("ڕێکخستنی شوێنی پیتەکان", "keyboard", false, this::startLayoutEdit));
                t.add(new Tool("ڕیزبەندی من ⇄ بنەڕەت", "keyboard", false, this::toggleMyLayout));
                t.add(new Tool("گەورە / بچووککردن", "hand", false, this::startResize));
                t.add(new Tool("یەک دەست", "hand", true, this::cycleOneHand));
                t.add(new Tool("ڕێکخستنەکان", "gear", false, this::openSettings));
                t.add(new Tool("تەلەگرام", "send", false, () -> {
                    Intent tg = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://t.me/professorkurdish"));
                    tg.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    try {
                        startActivity(tg);
                    } catch (Exception e) {
                        toast("t.me/professorkurdish");
                    }
                }));
                break;
        }
        return t;
    }

    private void showToolsPanel() {
        commitComposing();
        LinearLayout box = vbox();
        panelHeader(box, "ئامرازەکان");

        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout tabs = hbox();
        tabs.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        tabs.setPadding(dp(8), dp(6), dp(8), dp(4));
        hs.addView(tabs);
        for (int i = 0; i < TOOL_TABS.length; i++) {
            final int ti = i;
            boolean on = i == toolsTab;
            TextView tv = label(TOOL_TABS[i], 14, on ? 0xFFFFFFFF : theme.text);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(dp(16), 0, dp(16), 0);
            tv.setBackground(rounded(on ? theme.accent : theme.key, 17));
            tv.setOnClickListener(v -> {
                toolsTab = ti;
                showToolsPanel();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP, dp(34));
            lp.setMargins(dp(4), 0, dp(4), 0);
            tabs.addView(tv, lp);
        }
        box.addView(hs, new LinearLayout.LayoutParams(MATCH, WRAP));

        ScrollView sv = new ScrollView(this);
        LinearLayout body = vbox();
        body.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        body.setPadding(dp(6), 0, dp(6), dp(10));
        sv.addView(body);
        box.addView(sv, new LinearLayout.LayoutParams(MATCH, 0, 1));

        if (toolsTab == 0) {
            TextView st = label(Kurdish.stats(fieldText()), 12.5f, theme.subText);
            st.setGravity(Gravity.CENTER);
            st.setPadding(0, dp(4), 0, dp(2));
            body.addView(st);
        }
        if (toolsTab == 3) {
            TextView n = label("QR و بارکۆد وەک وێنە دەنێردرێن. ئەوەی سکان دەکرێت لە خانەی نووسینەکەدا دادەنرێت و کۆپیش دەکرێت.", 12.5f, theme.subText);
            n.setGravity(Gravity.CENTER);
            n.setPadding(dp(8), dp(6), dp(8), dp(4));
            body.addView(n);
        }
        if (toolsTab == 4 && MyInfo.isEmpty(this)) {
            TextView n = label("ناو، ژمارە، ئیمەیڵ، ناونیشان و لینکەکانت یەک جار بنووسە، پاشان بە یەک دەستلێدان دایانبنێ.", 12.5f, theme.subText);
            n.setGravity(Gravity.CENTER);
            n.setPadding(dp(8), dp(6), dp(8), dp(4));
            body.addView(n);
        }
        if (toolsTab == 1 || toolsTab == 0) {
            TextView h = label("ئەگەر شتێک هەڵبژێریت تەنها ئەو دەگۆڕێت", 11.5f, theme.subText);
            h.setGravity(Gravity.CENTER);
            body.addView(h);
        }

        List<Tool> list = toolsFor(toolsTab);
        LinearLayout row = null;
        for (int i = 0; i < list.size(); i++) {
            final Tool tool = list.get(i);
            if (i % 3 == 0) {
                row = hbox();
                body.addView(row, new LinearLayout.LayoutParams(MATCH, dp(84)));
            }
            View b = tile(tool.name, null, theme.key, theme.text, 13.5f, v -> {
                tool.run.run();
                if (tool.stay && panel != null) showToolsPanel();
            });
            if (tool.icon != null) {
                LinearLayout tl = (LinearLayout) b;
                IconView iv = new IconView(this, tool.icon, theme.accent);
                iv.setClickable(false);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(32), dp(30));
                ilp.setMargins(0, 0, 0, dp(4));
                tl.addView(iv, 0, ilp);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, MATCH, 1);
            lp.setMargins(dp(4), dp(4), dp(4), dp(4));
            row.addView(b, lp);
        }
        if (row != null) {
            for (int k = list.size() % 3; k != 0 && k < 3; k++) row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        }
        showPanel(box);
    }

    private void openSettingsExtra(String extra) {
        Intent i = new Intent(this, SettingsActivity.class);
        i.putExtra(extra, true);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
    }

    /** Runs f on the selected text's numbers, or on the number just before the cursor. */
    private void numberTool(Function<String, String> f) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        commitComposing();
        CharSequence sel = ic.getSelectedText(0);
        java.util.regex.Pattern num = java.util.regex.Pattern.compile("[+]?[0-9٠-٩۰-۹][0-9٠-٩۰-۹,٬.٫ ]*[0-9٠-٩۰-۹]|[0-9٠-٩۰-۹]");
        if (sel != null && sel.length() > 0) {
            java.util.regex.Matcher m = num.matcher(sel);
            StringBuffer sb = new StringBuffer();
            boolean any = false;
            while (m.find()) {
                any = true;
                m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(f.apply(m.group().trim())));
            }
            m.appendTail(sb);
            if (!any) {
                toast("هیچ ژمارەیەک لە هەڵبژاردنەکەدا نییە");
                return;
            }
            ic.commitText(sb.toString(), 1);
            return;
        }
        String before = str(ic.getTextBeforeCursor(40, 0));
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("([+]?[0-9٠-٩۰-۹][0-9٠-٩۰-۹,٬.٫ ]*)$").matcher(before);
        if (!m.find()) {
            toast("سەرەتا ژمارەکە بنووسە، نموونە: ٢٥٠٠");
            return;
        }
        String raw = m.group(1);
        String trimmed = raw.replaceAll("\\s+$", "");
        ic.deleteSurroundingText(raw.length(), 0);
        ic.commitText(f.apply(trimmed) + raw.substring(trimmed.length()), 1);
    }

    private void sumNumbers() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        CharSequence sel = ic.getSelectedText(0);
        String src = sel != null && sel.length() > 0 ? sel.toString() : fieldText();
        java.math.BigDecimal sum = java.math.BigDecimal.ZERO;
        int count = 0;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("-?[0-9]+(?:[.][0-9]+)?").matcher(
                Kurdish.toLatinDigits(src).replace(",", "").replace("٬", "").replace('٫', '.'));
        while (m.find()) {
            sum = sum.add(new java.math.BigDecimal(m.group()));
            count++;
        }
        if (count == 0) {
            toast("هیچ ژمارەیەک نەدۆزرایەوە");
            return;
        }
        String out = Kurdish.group(sum.stripTrailingZeros().toPlainString());
        if (Kurdish.hasKuDigits(src)) out = Kurdish.toKuDigits(out);
        if (sel != null && sel.length() > 0) ic.commitText(sel + " = " + out, 1);
        else commit("\nکۆ: " + out);
    }

    // ── current location (offline GPS; written as a map link) ──
    private void insertLocation() {
        if (checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            openSettingsExtra("ask_location");
            toast("مۆڵەتی شوێن بدە، پاشان دووبارە هەوڵ بدەرەوە");
            return;
        }
        android.location.LocationManager lm = (android.location.LocationManager) getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) return;
        android.location.Location best = null;
        try {
            for (String p : lm.getProviders(true)) {
                android.location.Location l = lm.getLastKnownLocation(p);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            }
        } catch (SecurityException ignored) {
        }
        if (best != null && System.currentTimeMillis() - best.getTime() < 10 * 60 * 1000) {
            commitLocation(best);
            return;
        }
        toast("شوێنەکەت دەدۆزرێتەوە...");
        String provider = lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER)
                ? android.location.LocationManager.GPS_PROVIDER : android.location.LocationManager.NETWORK_PROVIDER;
        final android.location.Location fallback = best;
        try {
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                lm.getCurrentLocation(provider, null, getMainExecutor(), loc -> {
                    if (loc != null) commitLocation(loc);
                    else if (fallback != null) commitLocation(fallback);
                    else toast("شوێن نەدۆزرایەوە، GPS ـەکەت هەڵبکە");
                });
            } else {
                lm.requestSingleUpdate(provider, new android.location.LocationListener() {
                    @Override public void onLocationChanged(android.location.Location loc) { commitLocation(loc); }
                    @Override public void onStatusChanged(String p, int s, android.os.Bundle b) {}
                    @Override public void onProviderEnabled(String p) {}
                    @Override public void onProviderDisabled(String p) {}
                }, android.os.Looper.getMainLooper());
            }
        } catch (Exception e) {
            if (fallback != null) commitLocation(fallback);
            else toast("شوێن نەدۆزرایەوە، GPS ـەکەت هەڵبکە");
        }
    }

    private void commitLocation(android.location.Location l) {
        commit(String.format(Locale.ROOT, "📍 https://maps.google.com/?q=%.6f,%.6f", l.getLatitude(), l.getLongitude()));
    }

    // ── calculator ──
    private void calculate() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        commitComposing();
        CharSequence sel = ic.getSelectedText(0);
        String src = sel != null && sel.length() > 0 ? sel.toString() : str(ic.getTextBeforeCursor(200, 0));
        String expr = Calc.tailExpression(src);
        if (expr == null) {
            toast("بیرکاری بنووسە، نموونە: ١٢+٨×٣ پاشان ژمێرەر دابگرە");
            return;
        }
        try {
            String r = Calc.evaluate(expr);
            if (sel != null && sel.length() > 0) ic.commitText(sel + " = " + r, 1);
            else ic.commitText(" = " + r, 1);
        } catch (Exception e) {
            toast("ناتوانرێت بژمێردرێت");
        }
    }

    private List<String> myPhrases() {
        List<String> l = new ArrayList<>();
        for (String x : Prefs.s(this, Prefs.MY_PHRASES, "").split("\n")) if (!x.trim().isEmpty()) l.add(x);
        return l;
    }

    private void saveMyPhrases(List<String> l) {
        Prefs.put(this, Prefs.MY_PHRASES, TextUtils.join("\n", l));
    }

    private void addCurrentToPhrases() {
        String t = fieldText().trim().replace("\n", " ");
        if (t.isEmpty()) {
            toast("سەرەتا دەقەکە بنووسە یان هەڵیبژێرە");
            return;
        }
        List<String> l = myPhrases();
        l.remove(t);
        l.add(0, t);
        saveMyPhrases(l);
        toast("زیاد کرا بۆ «هی خۆم» ✓");
    }

    // ── ready phrases ──
    private void showPhrases(int tab) {
        commitComposing();
        LinearLayout box = vbox();
        panelHeader(box, "ڕستە ئامادەکان");

        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout tabs = hbox();
        tabs.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        tabs.setPadding(dp(8), dp(6), dp(8), dp(6));
        hs.addView(tabs);
        hs.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        for (int i = 0; i < Phrases.TABS.length; i++) {
            final int t = i;
            TextView tv = label(Phrases.TABS[i], 14, i == tab ? 0xFFFFFFFF : theme.text);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(dp(16), 0, dp(16), 0);
            tv.setBackground(rounded(i == tab ? theme.accent : theme.key, 17));
            tv.setOnClickListener(v -> showPhrases(t));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP, dp(34));
            lp.setMargins(dp(4), 0, dp(4), 0);
            tabs.addView(tv, lp);
        }
        box.addView(hs, new LinearLayout.LayoutParams(MATCH, WRAP));

        List<String> items = new ArrayList<>();
        final List<String> mine = myPhrases();
        final boolean own = tab >= Phrases.DATA.length - 1;
        if (!own) {
            for (String p : Phrases.DATA[tab]) items.add(p);
        } else {
            items.addAll(mine);
            for (Map.Entry<String, String> e : shortcuts.entrySet()) if (!items.contains(e.getValue())) items.add(e.getValue());
        }
        ScrollView sv = new ScrollView(this);
        LinearLayout list = vbox();
        list.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        list.setPadding(dp(10), dp(2), dp(10), dp(10));
        sv.addView(list);
        box.addView(sv, new LinearLayout.LayoutParams(MATCH, 0, 1));
        if (own) {
            View add = tile("+ زیادکردنی ئەو دەقەی نووسیوتە", null, theme.accent, 0xFFFFFFFF, 14, v -> {
                addCurrentToPhrases();
                showPhrases(tab);
            });
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(MATCH, dp(48));
            alp.setMargins(0, dp(4), 0, dp(4));
            list.addView(add, alp);
            if (items.isEmpty()) list.addView(note("دەقێک بنووسە (یان هەڵیبژێرە) پاشان دوگمەی سەرەوە دابگرە.\nلە ڕێکخستنەکانیش دەتوانیت زیادی بکەیت.\nبۆ سڕینەوە، دەستت لەسەر ڕستەکە ڕابگرە."));
        }
        Typeface religious = Fonts.get(this, "naskh");
        for (final String p : items) {
            LinearLayout card = hbox();
            card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            card.setBackground(tileBg(theme.key));
            card.setPadding(dp(14), dp(8), dp(8), dp(8));
            card.setMinimumHeight(dp(50));
            TextView tv = label(p, 15.5f, theme.text);
            if (tab == 0) {
                tv.setTypeface(religious);
                tv.setTextSize(17);
            }
            tv.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            tv.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG_RTL);
            tv.setLineSpacing(dp(3), 1f);
            card.addView(tv, new LinearLayout.LayoutParams(0, WRAP, 1));
            IconView go = new IconView(this, "send", theme.accent);
            go.setClickable(false);
            go.setScale(0.55f);
            card.addView(go, new LinearLayout.LayoutParams(dp(30), dp(30)));
            card.setOnClickListener(v -> {
                onFeedback();
                commit(p);
            });
            if (own && mine.contains(p)) {
                card.setOnLongClickListener(v -> {
                    mine.remove(p);
                    saveMyPhrases(mine);
                    toast("سڕایەوە");
                    showPhrases(tab);
                    return true;
                });
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
            lp.setMargins(0, dp(4), 0, dp(4));
            list.addView(card, lp);
        }
        showPanel(box);
    }

    private void reloadStyle() {
        pShape = Prefs.s(this, Prefs.KEY_SHAPE, "round");
        pFont = Prefs.s(this, Prefs.KEY_FONT, "vazir");
        pWeight = Prefs.i(this, Prefs.LABEL_WEIGHT, 400);
        pGap = Prefs.i(this, Prefs.KEY_GAP, 100);
        pLabel = Prefs.i(this, Prefs.LABEL_SIZE, 100);
    }

    // ── languages, on the keyboard itself ──
    private void showLanguages() {
        commitComposing();
        LinearLayout box = vbox();
        panelHeader(box, "زمانەکان");
        ScrollView sv = new ScrollView(this);
        LinearLayout list = vbox();
        list.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        list.setPadding(dp(8), dp(4), dp(8), dp(8));
        sv.addView(list);
        box.addView(sv, new LinearLayout.LayoutParams(MATCH, 0, 1));
        LinearLayout row = null;
        for (int i = 0; i < Layouts.ALL.length; i++) {
            final String code = Layouts.ALL[i];
            if (i % 2 == 0) {
                row = hbox();
                list.addView(row, new LinearLayout.LayoutParams(MATCH, dp(52)));
            }
            final boolean on = langs.contains(code);
            View t = tile((on ? "✓  " : "") + Layouts.langShort(code), null, on ? theme.accent : theme.key,
                    on ? 0xFFFFFFFF : theme.text, 14.5f, v -> {
                        if (on && langs.size() == 1) {
                            toast("لانیکەم یەک زمان پێویستە");
                            return;
                        }
                        Prefs.put(this, "lang_" + code, !on);
                        if (on) langs.remove(code);
                        else langs.add(code);
                        java.util.List<String> ordered = new ArrayList<>();
                        for (String x : Layouts.ALL) if (langs.contains(x)) ordered.add(x);
                        langs.clear();
                        langs.addAll(ordered);
                        if (!langs.contains(lang)) switchLanguage(langs.get(0));
                        showLanguages();
                    });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, MATCH, 1);
            lp.setMargins(dp(4), dp(4), dp(4), dp(4));
            row.addView(t, lp);
        }
        TextView hint = label("دەستلێدان: چالاککردن / کوژاندنەوە · بە 🌐 لە نێوانیاندا بگۆڕە", 12, theme.subText);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, dp(8), 0, 0);
        list.addView(hint);
        showPanel(box);
    }

    // ── voice typing (uses the phone's own speech service) ──
    private String speechTag() {
        String l = base != null ? base.lang : "en";
        switch (l) {
            case "so": return "ckb-IQ";
            case "ku": return "ku-TR";
            case "ar": return "ar-IQ";
            case "fa": return "fa-IR";
            case "tr": return "tr-TR";
            case "zh": return "zh-CN";
            case "de": return "de-DE";
            case "fr": return "fr-FR";
            case "es": return "es-ES";
            case "it": return "it-IT";
            case "pt": return "pt-BR";
            case "nl": return "nl-NL";
            case "sv": return "sv-SE";
            case "ru": return "ru-RU";
            case "el": return "el-GR";
            case "ur": return "ur-PK";
            default: return "en-US";
        }
    }

    private void startVoice() {
        commitComposing();
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Intent i = new Intent(this, SettingsActivity.class);
            i.putExtra("ask_mic", true);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            toast("مۆڵەتی مایک بدە، پاشان دووبارە هەوڵ بدەرەوە");
            return;
        }
        if (!android.speech.SpeechRecognizer.isRecognitionAvailable(this)) {
            toast("خزمەتگوزاریی ناسینەوەی دەنگ لەم مۆبایلەدا نییە");
            return;
        }
        if (recognizer == null) recognizer = android.speech.SpeechRecognizer.createSpeechRecognizer(this);
        recognizer.setRecognitionListener(new android.speech.RecognitionListener() {
            @Override public void onReadyForSpeech(android.os.Bundle b) {}
            @Override public void onBeginningOfSpeech() {}
            @Override public void onRmsChanged(float v) {}
            @Override public void onBufferReceived(byte[] b) {}
            @Override public void onEndOfSpeech() {}
            @Override public void onPartialResults(android.os.Bundle b) {}
            @Override public void onEvent(int t, android.os.Bundle b) {}
            @Override public void onError(int error) {
                listening = false;
                renderStrip();
                toast(error == android.speech.SpeechRecognizer.ERROR_NO_MATCH ? "هیچ قسەیەک نەناسرایەوە"
                        : (error == android.speech.SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED
                        || error == android.speech.SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
                        ? "ئەم زمانە بۆ دەنگ پشتگیری ناکرێت، زمانێکی تر هەڵبژێرە" : "نووسینی دەنگی سەرکەوتوو نەبوو"));
            }
            @Override public void onResults(android.os.Bundle b) {
                listening = false;
                java.util.ArrayList<String> r = b.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION);
                if (r != null && !r.isEmpty()) commit(r.get(0) + " ");
                refreshSuggestions();
            }
        });
        Intent it = new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        it.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        it.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, speechTag());
        try {
            recognizer.startListening(it);
            listening = true;
            closePanelSilently();
            renderStrip();
        } catch (Exception e) {
            toast("نووسینی دەنگی سەرکەوتوو نەبوو");
        }
    }

    private void stopVoice() {
        if (recognizer != null) recognizer.cancel();
        listening = false;
        refreshSuggestions();
    }

    // ── extra text tools ──
    private void numberToWords() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        CharSequence sel = ic.getSelectedText(0);
        String src = sel != null && sel.length() > 0 ? sel.toString() : str(ic.getTextBeforeCursor(30, 0));
        String digits = Kurdish.toLatinDigits(src).replaceAll("^.*?(\\d+)\\s*$", "$1");
        if (!digits.matches("\\d{1,15}")) {
            toast("ژمارەیەک بنووسە، نموونە: ٢٥٠٠");
            return;
        }
        String words = Kurdish.numberToWords(Long.parseLong(digits));
        if (sel != null && sel.length() > 0) {
            ic.commitText(words, 1);
        } else {
            int len = 0;
            String b = src;
            int i = b.length();
            while (i > 0 && Character.isWhitespace(b.charAt(i - 1))) i--;
            while (i > 0 && Character.isDigit(b.charAt(i - 1))) {
                i--;
                len++;
            }
            int trail = b.length() - (i + len);
            ic.deleteSurroundingText(len + trail, 0);
            ic.commitText(words, 1);
        }
    }

    private void insertPassword() {
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%&*?";
        java.security.SecureRandom r = new java.security.SecureRandom();
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 16; i++) b.append(chars.charAt(r.nextInt(chars.length())));
        commit(b.toString());
        toast("وشەی نهێنیی بەهێز دانرا");
    }

    // ── scanning and QR / barcode ──
    private void openScan(String mode) {
        commitComposing();
        Intent i = new Intent(this, ScanActivity.class);
        i.putExtra("mode", mode);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
    }

    private void makeCode(String type) {
        String text = fieldText().trim();
        if (text.isEmpty()) {
            toast("سەرەتا دەقەکە یان لینکەکە بنووسە (یان هەڵیبژێرە)");
            return;
        }
        sendCode(text, type, type.equals("qr") ? "QR" : "بارکۆد");
    }

    private boolean codeSave;   // save to gallery instead of sending

    private void sendCode(String text, String type, String label) {
        try {
            android.graphics.Bitmap b = Codes.make(text, type);
            if (b == null) {
                int i = java.util.Arrays.asList(Codes.IDS).indexOf(type);
                toast("ئەم دەقە بۆ " + (i >= 0 ? Codes.NAMES[i] : type) + " ناگونجێت" + (i >= 0 ? " (" + Codes.HINTS[i] + ")" : ""));
                return;
            }
            if (codeSave) saveToGallery(b, type);
            else sendBitmap(b, type, label);
        } catch (Exception e) {
            toast("دروستکردن سەرکەوتوو نەبوو");
        }
    }

    private void saveToGallery(android.graphics.Bitmap b, String name) {
        if (android.os.Build.VERSION.SDK_INT < 29) {
            toast("پاشەکەوتکردن لەم وەشانەی ئەندرۆیددا نییە، دەنێردرێت");
            sendBitmap(b, name, name);
            return;
        }
        try {
            android.content.ContentValues v = new android.content.ContentValues();
            v.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "Professorboard_" + name + "_" + System.currentTimeMillis() + ".png");
            v.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png");
            v.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Professorboard");
            android.net.Uri uri = getContentResolver().insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            if (uri == null) throw new Exception();
            try (java.io.OutputStream o = getContentResolver().openOutputStream(uri)) {
                b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o);
            }
            toast("لە گالەری پاشەکەوت کرا ✓ (Pictures/Professorboard)");
        } catch (Exception e) {
            toast("پاشەکەوتکردن سەرکەوتوو نەبوو");
        }
    }

    // ── barcode centre: scan, make, ready QR, history ──
    private static final String[] BC_TABS = {"سکان", "دروستکردن", "QR ی ئامادە", "مێژووی سکان"};

    private void showBarcodePanel(int tab) {
        commitComposing();
        LinearLayout box = vbox();
        LinearLayout head = panelHeader(box, "بارکۆد و QR");
        TextView mode = label(codeSave ? "📥 پاشەکەوت" : "📤 ناردن", 13, 0xFFFFFFFF);
        mode.setGravity(Gravity.CENTER);
        mode.setPadding(dp(12), 0, dp(12), 0);
        mode.setBackground(rounded(theme.accent, 14));
        mode.setOnClickListener(v -> {
            codeSave = !codeSave;
            showBarcodePanel(tab);
        });
        head.addView(mode, new LinearLayout.LayoutParams(WRAP, dp(32)));

        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout tabs = hbox();
        tabs.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        tabs.setPadding(dp(8), dp(6), dp(8), dp(4));
        hs.addView(tabs);
        for (int i = 0; i < BC_TABS.length; i++) {
            final int ti = i;
            boolean on = i == tab;
            TextView tv = label(BC_TABS[i], 14, on ? 0xFFFFFFFF : theme.text);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(dp(16), 0, dp(16), 0);
            tv.setBackground(rounded(on ? theme.accent : theme.key, 17));
            tv.setOnClickListener(v -> showBarcodePanel(ti));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP, dp(34));
            lp.setMargins(dp(4), 0, dp(4), 0);
            tabs.addView(tv, lp);
        }
        box.addView(hs, new LinearLayout.LayoutParams(MATCH, WRAP));

        ScrollView sv = new ScrollView(this);
        LinearLayout body = vbox();
        body.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        body.setPadding(dp(6), 0, dp(6), dp(10));
        sv.addView(body);
        box.addView(sv, new LinearLayout.LayoutParams(MATCH, 0, 1));

        List<Tool> list = new ArrayList<>();
        String hint = null;
        if (tab == 0) {
            hint = "ئەوەی سکان دەکرێت لە خانەی نووسین دادەنرێت، کۆپی دەکرێت، و لە مێژوودا دەمێنێتەوە.";
            list.add(new Tool("سکان بە کامێرا", "scan", false, () -> openScan("camera")));
            list.add(new Tool("سکانی چەند دانە بە دوای یەک", "scan", false, () -> openScan("multi")));
            list.add(new Tool("سکان لە وێنە / سکرینشۆت", "scan", false, () -> openScan("image")));
            final boolean auto = Prefs.b(this, "scan_auto_open", false);
            list.add(new Tool((auto ? "✓ " : "") + "کردنەوەی خۆکاری لینک", "globe", true,
                    () -> Prefs.put(this, "scan_auto_open", !auto)));
            list.add(new Tool("دوایین سکان", "clip", false, () -> showBarcodePanel(3)));
        } else if (tab == 1) {
            hint = "دەقەکە بنووسە یان هەڵیبژێرە، پاشان جۆری بارکۆدەکە هەڵبژێرە.";
            for (int i = 0; i < Codes.IDS.length; i++) {
                final String id = Codes.IDS[i];
                final String nm = Codes.NAMES[i];
                list.add(new Tool(nm + "\n" + Codes.HINTS[i], i == 0 || i >= 9 ? "qr" : "scan", true, () -> {
                    String text = fieldText().trim();
                    if (text.isEmpty()) {
                        toast("سەرەتا دەقەکە بنووسە");
                        return;
                    }
                    sendCode(text, id, nm);
                }));
            }
        } else if (tab == 2) {
            hint = "زانیارییەکە بنووسە (یان هەڵیبژێرە)، پاشان دوگمەکە دابگرە. وای‌فای: ناو و وشەی نهێنی بە بۆشایی یان کۆما جیا بکەرەوە.";
            list.add(new Tool("وای‌فای", "globe", true, () -> {
                String w = Codes.wifi(fieldText());
                if (w == null) toast("نموونە: MyWifi 12345678");
                else sendCode(w, "qr", "Wi-Fi");
            }));
            list.add(new Tool("لینک / ماڵپەڕ", "globe", true, () -> {
                String u = fieldText().trim();
                if (!u.matches("(?i)^[a-z]+://.*")) u = "https://" + u;
                sendCode(u, "qr", "Link");
            }));
            list.add(new Tool("پەیوەندی (تەلەفۆن)", "chat", true, () -> {
                String d = Codes.digits(fieldText());
                if (d.isEmpty()) toast("ژمارەکە بنووسە");
                else sendCode("tel:" + d, "qr", "Phone");
            }));
            list.add(new Tool("واتسئەپ", "chat", true, () -> {
                String w = Codes.whatsapp(fieldText());
                if (w == null) toast("ژمارەکە بنووسە");
                else sendCode(w, "qr", "WhatsApp");
            }));
            list.add(new Tool("نامەی SMS", "chat", true, () -> {
                String[] p = fieldText().trim().split("\\s+", 2);
                String d = p.length > 0 ? Codes.digits(p[0]) : "";
                if (d.isEmpty()) toast("نموونە: 07501234567 سڵاو");
                else sendCode("SMSTO:" + d + ":" + (p.length > 1 ? p[1] : ""), "qr", "SMS");
            }));
            list.add(new Tool("ئیمەیڵ", "send", true, () -> {
                String e = fieldText().trim();
                if (!e.contains("@")) toast("ئیمەیڵەکە بنووسە");
                else sendCode("mailto:" + e, "qr", "Email");
            }));
            list.add(new Tool("کارتی من (vCard)", "qr", true, () -> {
                String v = MyInfo.vcard(this);
                if (v == null) toast("سەرەتا لە ڕێکخستنەکان «زانیاریی من» پڕ بکەرەوە");
                else sendCode(v, "qr", "vCard");
            }));
            list.add(new Tool("تەلەگرام", "send", true, () -> {
                String t = fieldText().trim().replace("@", "");
                sendCode(t.isEmpty() ? "https://t.me/professorkurdish" : (t.startsWith("http") ? t : "https://t.me/" + t), "qr", "Telegram");
            }));
            list.add(new Tool("دەقی ئاسایی", "edit", true, () -> makeCode("qr")));
        }

        if (hint != null) {
            TextView h = label(hint, 12, theme.subText);
            h.setGravity(Gravity.CENTER);
            h.setPadding(dp(8), dp(6), dp(8), dp(4));
            body.addView(h);
        }

        if (tab == 3) {
            org.json.JSONArray arr;
            try {
                arr = new org.json.JSONArray(Prefs.s(this, ScanActivity.HISTORY, "[]"));
            } catch (Exception e) {
                arr = new org.json.JSONArray();
            }
            if (arr.length() == 0) body.addView(note("هێشتا هیچ شتێک سکان نەکراوە."));
            else {
                TextView clear = label("سڕینەوەی مێژوو", 13, theme.accent);
                clear.setPadding(dp(8), dp(8), dp(8), dp(4));
                clear.setOnClickListener(v -> {
                    Prefs.put(this, ScanActivity.HISTORY, "[]");
                    showBarcodePanel(3);
                });
                body.addView(clear);
            }
            java.text.DateFormat df = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT);
            for (int i = 0; i < arr.length(); i++) {
                org.json.JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                final String text = o.optString("t");
                LinearLayout card = vbox();
                card.setBackground(tileBg(theme.key));
                card.setPadding(dp(12), dp(8), dp(12), dp(6));
                TextView meta = label(o.optString("f") + "  ·  " + df.format(new java.util.Date(o.optLong("d"))), 11, theme.subText);
                card.addView(meta);
                TextView tv = label(text, 15, theme.text);
                tv.setMaxLines(3);
                tv.setEllipsize(TextUtils.TruncateAt.END);
                tv.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
                card.addView(tv);
                LinearLayout actions = hbox();
                actions.setPadding(0, dp(6), 0, 0);
                addAction(actions, "دانان", () -> commit(text));
                addAction(actions, "کۆپی", () -> {
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("scan", text));
                    toast("کۆپی کرا ✓");
                });
                if (text.matches("(?i)^(https?://|www\\.)\\S+$")) {
                    addAction(actions, "کردنەوە", () -> {
                        try {
                            Intent it = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(text.startsWith("www") ? "https://" + text : text));
                            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(it);
                        } catch (Exception e) {
                            toast("ناکرێتەوە");
                        }
                    });
                }
                addAction(actions, "QR", () -> sendCode(text, "qr", "QR"));
                card.addView(actions);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
                lp.setMargins(dp(4), dp(4), dp(4), dp(4));
                body.addView(card, lp);
            }
            showPanel(box);
            return;
        }

        LinearLayout row = null;
        int cols = tab == 1 ? 2 : 3;
        for (int i = 0; i < list.size(); i++) {
            final Tool tool = list.get(i);
            if (i % cols == 0) {
                row = hbox();
                body.addView(row, new LinearLayout.LayoutParams(MATCH, dp(tab == 1 ? 76 : 84)));
            }
            View b = tile(tool.name, null, theme.key, theme.text, 13.5f, v -> {
                tool.run.run();
                if (tool.stay && panel != null) showBarcodePanel(tab);
            });
            if (tool.icon != null) {
                LinearLayout tl = (LinearLayout) b;
                IconView iv = new IconView(this, tool.icon, theme.accent);
                iv.setClickable(false);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(28), dp(26));
                ilp.setMargins(0, 0, 0, dp(2));
                tl.addView(iv, 0, ilp);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, MATCH, 1);
            lp.setMargins(dp(4), dp(4), dp(4), dp(4));
            row.addView(b, lp);
        }
        if (row != null) {
            for (int k = list.size() % cols; k != 0 && k < cols; k++) row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        }
        showPanel(box);
    }

    private void addAction(LinearLayout row, String name, Runnable r) {
        TextView a = label(name, 13, theme.accent);
        a.setGravity(Gravity.CENTER);
        a.setPadding(dp(12), dp(4), dp(12), dp(4));
        a.setBackground(rounded(theme.special, 12));
        a.setOnClickListener(v -> {
            onFeedback();
            r.run();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP, dp(30));
        lp.setMargins(0, 0, dp(6), 0);
        row.addView(a, lp);
    }
}
