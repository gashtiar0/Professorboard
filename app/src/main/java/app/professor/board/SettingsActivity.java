package app.professor.board;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class SettingsActivity extends Activity {

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final int GREEN = 0xFF1E6B35;
    private static final int RED = 0xFFED2024;
    private static final int SUN = 0xFFFEBD11;

    private LinearLayout root;
    private TextView status;
    private TextView step1, step2;
    private Typeface font = Typeface.DEFAULT;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            font = Typeface.createFromAsset(getAssets(), "fonts/Vazirmatn.ttf");
        } catch (Exception e) {
            font = Typeface.DEFAULT;
        }
        getWindow().setStatusBarColor(0xFF17552A);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xFFF2F5F3);
        sv.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(0, 0, 0, dp(32));
        sv.addView(root);
        setContentView(sv);
        build();
        if (getIntent() != null && getIntent().getBooleanExtra("pick_bg", false)) pickBackground();
        if (getIntent() != null && getIntent().getBooleanExtra("ask_mic", false)) askMic();
        if (getIntent() != null && getIntent().getBooleanExtra("ask_location", false)) {
            requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION}, 43);
        }
        if (getIntent() != null && getIntent().getBooleanExtra("my_info", false) && myInfoCard != null) {
            final View target = myInfoCard;
            root.post(() -> ((ScrollView) root.getParent()).smoothScrollTo(0, target.getTop()));
        }
    }

    private static final int REQ_BG = 41;

    private void askMic() {
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "مۆڵەتی مایک دراوە ✓", Toast.LENGTH_SHORT).show();
            return;
        }
        requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 42);
    }

    private void pickBackground() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        try {
            startActivityForResult(i, REQ_BG);
        } catch (Exception e) {
            Intent g = new Intent(Intent.ACTION_GET_CONTENT);
            g.setType("image/*");
            startActivityForResult(g, REQ_BG);
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_BG || res != RESULT_OK || data == null || data.getData() == null) return;
        try {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (java.io.InputStream in = getContentResolver().openInputStream(data.getData())) {
                android.graphics.BitmapFactory.decodeStream(in, null, o);
            }
            int s = 1;
            while (Math.max(o.outWidth, o.outHeight) / s > 2400) s *= 2;
            android.graphics.BitmapFactory.Options o2 = new android.graphics.BitmapFactory.Options();
            o2.inSampleSize = s;
            android.graphics.Bitmap bm;
            try (java.io.InputStream in = getContentResolver().openInputStream(data.getData())) {
                bm = android.graphics.BitmapFactory.decodeStream(in, null, o2);
            }
            if (bm == null) throw new Exception("decode");
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(new java.io.File(getFilesDir(), "bg.jpg"))) {
                bm.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out);
            }
            Prefs.put(this, Prefs.BG_VER, Prefs.i(this, Prefs.BG_VER, 0) + 1);
            Prefs.put(this, Prefs.THEME, "photo");
            Prefs.put(this, Prefs.STYLE_NORMAL, false);
            Toast.makeText(this, "باکگراوندی کیبۆرد گۆڕا ✓", Toast.LENGTH_SHORT).show();
            build();
        } catch (Exception e) {
            Toast.makeText(this, "وێنەکە نەکرایەوە", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStatus();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) updateStatus();
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable rounded(int color, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(r));
        return g;
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(font, bold ? Typeface.BOLD : Typeface.NORMAL);
        return t;
    }

    private LinearLayout card(String title) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(rounded(Color.WHITE, 16));
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        c.setElevation(dp(1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
        lp.setMargins(dp(14), dp(12), dp(14), 0);
        root.addView(c, lp);
        TextView t = text(title, 17, GREEN, true);
        t.setPadding(0, 0, 0, dp(6));
        c.addView(t);
        return c;
    }

    private TextView bigButton(LinearLayout parent, String s, int bg, View.OnClickListener l) {
        TextView t = text(s, 15, Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(rounded(bg, 12));
        t.setPadding(dp(12), dp(12), dp(12), dp(12));
        t.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
        lp.setMargins(0, dp(6), 0, dp(2));
        parent.addView(t, lp);
        return t;
    }

    private void toggle(LinearLayout parent, String label, String sub, String key, boolean def) {
        Switch sw = new Switch(this);
        sw.setText(label);
        sw.setTextSize(15);
        sw.setTypeface(font);
        sw.setTextColor(0xFF1F2A22);
        sw.setChecked(Prefs.b(this, key, def));
        sw.setPadding(0, dp(8), 0, sub == null ? dp(8) : 0);
        sw.setOnCheckedChangeListener((v, on) -> Prefs.put(this, key, on));
        parent.addView(sw, new LinearLayout.LayoutParams(MATCH, WRAP));
        if (sub != null) {
            TextView s = text(sub, 12.5f, 0xFF6B776F, false);
            s.setPadding(0, 0, dp(4), dp(8));
            parent.addView(s);
        }
    }

    private void seek(LinearLayout parent, String label, String key, int min, int max, int def, String unit) {
        TextView t = text("", 15, 0xFF1F2A22, false);
        t.setPadding(0, dp(8), 0, 0);
        parent.addView(t);
        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        int val = Prefs.i(this, key, def);
        sb.setProgress(val - min);
        t.setText(label + ":  " + Kurdish.toKuDigits(String.valueOf(val)) + " " + unit);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                int v = p + min;
                t.setText(label + ":  " + Kurdish.toKuDigits(String.valueOf(v)) + " " + unit);
                Prefs.put(SettingsActivity.this, key, v);
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        parent.addView(sb, new LinearLayout.LayoutParams(MATCH, WRAP));
    }

    private void build() {
        root.removeAllViews();
        shortcutCard = null;
        phraseCard = null;
        myInfoCard = null;

        // header
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFF17552A, 0xFF2A8C4A});
        head.setBackground(g);
        head.setPadding(dp(20), dp(26), dp(20), dp(22));
        PhotoView photo = new PhotoView(this, SUN);
        photo.setScale(0.95f);
        photo.setClickable(false);
        head.addView(photo, new LinearLayout.LayoutParams(dp(84), dp(84)));
        TextView name = text("پڕۆفیسۆربۆرد", 26, Color.WHITE, true);
        name.setPadding(0, dp(8), 0, 0);
        head.addView(name);
        head.addView(text("کیبۆردی کوردیی زیرەک · ١٧ زمان", 13.5f, 0xFFDDEFE2, false));
        head.addView(text("دروستکراوە لەلایەن گەشتیار یوسف و تیمی پرۆفیسۆر", 12.5f, 0xFFFEBD11, false));
        root.addView(head);

        // setup
        LinearLayout c1 = card("دەستپێکردن");
        status = text("", 14, 0xFF444444, false);
        c1.addView(status);
        step1 = bigButton(c1, "١. کیبۆردەکە چالاک بکە", GREEN,
                v -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        step2 = bigButton(c1, "٢. وەک کیبۆردی سەرەکی هەڵیبژێرە", RED, v -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.showInputMethodPicker();
        });
        EditText test = new EditText(this);
        test.setHint("لێرە تاقی بکەرەوە...");
        test.setTypeface(font);
        test.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        test.setMinLines(2);
        test.setBackground(rounded(0xFFF0F3F1, 10));
        test.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(MATCH, WRAP);
        tlp.setMargins(0, dp(10), 0, 0);
        c1.addView(test, tlp);

        // features overview
        LinearLayout cf = card("تایبەتمەندییەکان");
        String[] feats = {
                "🔤 هەموو پیتەکانی سۆرانی ڕاستەوخۆ لەسەر کیبۆرد، و هێماکان بە دەستلێدانی درێژ",
                "✍️ بە لاتینی بنووسە و بە کوردی دەربچێت (دوگمەی Aa→ئا)",
                "🔄 گۆڕینی هەموو دەق لە لاتینییەوە بۆ کوردی و بە پێچەوانەوە",
                "🛠 چاککردنی خۆکاری ك ي ة بۆ ک ی ە، و ڕ لە سەرەتای وشە",
                "💡 پێشنیازی وشە و چاککردنی هەڵەی ل/ڵ، ر/ڕ، ی/ێ، و/ۆ",
                "🧠 فێربوونی وشەکانی خۆت و وشەی دواتر",
                "📋 کلیپبۆردی زیرەک لەگەڵ جێگیرکردن",
                "⚡ کورتکراوە: چەند پیتێک دەبێتە ڕستەیەکی تەواو",
                "👆 ڕاکێشانی دوگمەی بۆشایی بۆ جوڵاندنی نیشاندەر، و ⌫ بۆ سڕینەوەی وشە",
                "📅 بەرواری کوردی (ساڵی کوردی) بە یەک دەستلێدان",
                "🤚 دۆخی یەک دەست، ١٦ ڕووکار و وێنەی خۆت وەک باکگراوند، کیبۆردی ژمارە بۆ خانەی ژمارە",
                "✦ فۆنتی جوان (𝓢𝓬𝓻𝓲𝓹𝓽، 𝐁𝐨𝐥𝐝، کـــشیدە...) بۆ هەموو ئەپەکان",
                "😀 هەموو ئیمۆجییەکان تا نوێترین وەشان (Emoji 17) و ڕەنگی پێست",
                "💬 ڕستەی ئامادە بۆ سڵاو و بۆنەکان (نەورۆز، جەژن، لەدایکبوون...)",
                "🧮 ژمێرەر: بیرکاری بنووسە و ئەنجامەکەی وەربگرە",
                "🌍 ١١ زمان: سۆرانی، کرمانجی، English، العربية، فارسی، Türkçe، Deutsch، Français، Español، Svenska، Русский",
                "🎨 ستایلی خۆت: فۆنتی پیت، شێوەی دوگمە، قەبارەی پیت، و گۆڕینی خێرا بۆ ستایلی ئاسایی",
                "🕌 ڕستەی ئایینی ئامادە",
                "🀄 چینی (پینیین) بە بێ ئینتەرنێت، و ١٧ زمان",
                "🎤 نووسینی دەنگی، ژمارە بۆ وشەی کوردی، وشەی نهێنیی بەهێز",
                "📷 سکانی بارکۆد و QR بە کامێرا یان لە وێنە، و دروستکردنی QR و بارکۆد",
                "🧰 ئامرازەکان بە بەش: دەق، ژمارە (2,500 · دینار · مۆبایل · کۆکردنەوە)، کات و بەروار (کۆچی، کوردی، نەورۆز)، زانیاریی من و 📍 شوێن",
                "✒ ستایلی کوردی (کـ۪ـوردی، ڪـوردی، ک و ر د...)، چوارچێوەی ناو، و وێنەی نەستەعلیق",
                "🅱 پیتی قەڵەو و تەنک، قەبارەی پیت، و بۆشایی نێوان دوگمەکان",
                "☀️ ئاڵای کوردستان وەک ستیکەر لە بەشی ئیمۆجی",
                "🔀 ڕێکخستنی شوێنی پیتەکان بە دڵی خۆت، و گۆڕینەوە لە نێوان ڕیزبەندیی خۆت و بنەڕەت",
                "↕ گەورە و بچووککردنی کیبۆرد ڕاستەوخۆ لەسەر شاشە",
                "🔒 هیچ مۆڵەتی ئینتەرنێتی نییە؛ لە خانەی وشەی نهێنی هیچ فێرنابێت"
        };
        for (String f : feats) {
            TextView t = text(f, 13.5f, 0xFF333333, false);
            t.setPadding(0, dp(3), 0, dp(3));
            cf.addView(t);
        }

        // appearance
        LinearLayout c2 = card("ڕووکار");
        RadioGroup rg = new RadioGroup(this);
        String curTheme = Prefs.s(this, Prefs.THEME, "light");
        for (int i = 0; i < Theme.IDS.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setText(Theme.NAMES[i]);
            rb.setTypeface(font);
            rb.setTextSize(15);
            rb.setId(1000 + i);
            Theme th = Theme.get(Theme.IDS[i]);
            GradientDrawable sw = new GradientDrawable();
            sw.setColor(th.photo ? 0xFF6A3093 : th.key);
            sw.setStroke(dp(4), th.bg);
            sw.setCornerRadius(dp(6));
            sw.setSize(dp(26), dp(20));
            rb.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, sw, null);
            rb.setCompoundDrawablePadding(dp(10));
            rg.addView(rb);
            if (Theme.IDS[i].equals(curTheme)) rb.setChecked(true);
        }
        rg.setOnCheckedChangeListener((group, id) -> {
            int i = id - 1000;
            if (i >= 0 && i < Theme.IDS.length) {
                if ("photo".equals(Theme.IDS[i]) && !new java.io.File(getFilesDir(), "bg.jpg").exists()) {
                    pickBackground();
                    return;
                }
                Prefs.put(this, Prefs.THEME, Theme.IDS[i]);
                Prefs.put(this, Prefs.STYLE_NORMAL, false);
                Prefs.put(this, Prefs.STYLE_NORMAL, false);
            }
        });
        c2.addView(rg);
        seek(c2, "قەبارەی دوگمەکان", Prefs.KEY_SCALE, 80, 130, 100, "%");
        bigButton(c2, "🖼 وێنەی خۆت بکە بە باکگراوند", GREEN, v -> pickBackground());
        bigButton(c2, "🎤 مۆڵەتی مایک بۆ نووسینی دەنگی", 0xFF3949AB, v -> askMic());
        toggle(c2, "ڕیزی ژمارە لە سەرەوە", null, Prefs.NUM_ROW, false);
        toggle(c2, "پیشاندانی پیت لە کاتی داگرتن", null, Prefs.PREVIEW, true);
        toggle(c2, "پیشاندانی هێمای دەستلێدانی درێژ", "پیتێکی بچووک لە گۆشەی دوگمە", Prefs.HINTS, true);
        toggle(c2, "لەرینەوە", null, Prefs.VIBRATE, true);
        seek(c2, "هێزی لەرینەوە", Prefs.VIB_MS, 5, 60, 18, "ms");
        toggle(c2, "دەنگی دوگمە", null, Prefs.SOUND, false);

        // languages
        LinearLayout c3 = card("زمانەکان");
        c3.addView(text("بە دوگمەی 🌐 لە نێوانیاندا بگۆڕە", 12.5f, 0xFF6B776F, false));
        final String[] keys = new String[Layouts.ALL.length];
        final String[] names = new String[Layouts.ALL.length];
        final boolean[] defs = new boolean[Layouts.ALL.length];
        for (int i = 0; i < Layouts.ALL.length; i++) {
            keys[i] = "lang_" + Layouts.ALL[i];
            names[i] = Layouts.langShort(Layouts.ALL[i]);
            defs[i] = Layouts.defaultOn(Layouts.ALL[i]);
        }
        final List<CheckBox> boxes = new ArrayList<>();
        for (int i = 0; i < keys.length; i++) {
            final String k = keys[i];
            CheckBox cb = new CheckBox(this);
            cb.setText(names[i]);
            cb.setTypeface(font);
            cb.setTextSize(15);
            cb.setChecked(Prefs.b(this, k, defs[i]));
            cb.setOnCheckedChangeListener((v, on) -> {
                if (!on) {
                    int count = 0;
                    for (CheckBox x : boxes) if (x.isChecked()) count++;
                    if (count == 0) {
                        v.setChecked(true);
                        Toast.makeText(this, "لانیکەم یەک زمان پێویستە", Toast.LENGTH_SHORT).show();
                        return;
                    }
                }
                Prefs.put(this, k, on);
            });
            boxes.add(cb);
            c3.addView(cb);
        }
        c3.addView(text("ڕیزبەندیی سۆرانی", 15, 0xFF1F2A22, true));
        RadioGroup lg = new RadioGroup(this);
        String[] lids = {"standard", "pro", "classic", "alpha", "persian"};
        String[] lnames = {"ستاندارد (وەک کیبۆردی ئاسایی مۆبایل)", "پرۆفیسۆر (٤ ڕیز + Shift)", "کلاسیک (ڕیزی ژمارە + ٣ ڕیز)", "ئەلفوبێیی", "شوێنی پیتی فارسی"};
        String curL = Prefs.soLayout(this);
        for (int i = 0; i < lids.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setText(lnames[i]);
            rb.setTypeface(font);
            rb.setTextSize(14.5f);
            rb.setId(2000 + i);
            lg.addView(rb);
            if (lids[i].equals(curL)) rb.setChecked(true);
        }
        lg.setOnCheckedChangeListener((g2, id) -> {
            int k = id - 2000;
            if (k >= 0 && k < lids.length) {
                Prefs.put(this, Prefs.SO_LAYOUT, lids[k]);
                Prefs.put(this, Prefs.LAYOUT_CHOSEN, true);
            }
        });
        c3.addView(lg);
        toggle(c3, "گۆڕینی خۆکار بۆ لاتینی", "لە خانەی ئیمەیڵ، لینک و وشەی نهێنی", Prefs.SMART_LANG, true);

        // typing
        LinearLayout c4 = card("نووسین و زیرەکی");
        toggle(c4, "ڕ ی خۆکار لە سەرەتای وشە", "لە سۆرانیدا ر لە سەرەتای وشە هەمیشە ڕ ە", Prefs.AUTO_R, true);
        toggle(c4, "ژمارەی کوردی (١٢٣)", "لە کیبۆردی سۆرانی و عەرەبیدا", Prefs.KU_DIGITS, false);
        toggle(c4, "پێشنیازی وشە", null, Prefs.SUGGEST, true);
        toggle(c4, "فێربوونی وشەکانم", "تەنها لەسەر مۆبایلەکەت دەمێنێتەوە", Prefs.LEARN, true);
        toggle(c4, "پیتی گەورەی خۆکار (لاتینی)", null, Prefs.AUTO_CAP, true);
        toggle(c4, "دوو بۆشایی = خاڵ", null, Prefs.DOUBLE_SPACE, true);
        toggle(c4, "مێژووی کلیپبۆرد", "شتی نهێنی (وەک وشەی نهێنی) پاشەکەوت ناکرێت", Prefs.CLIP_ON, true);
        toggle(c4, "کورتکراوەکان", null, Prefs.SHORTCUTS_ON, true);

        // shortcuts
        buildShortcuts();

        // my own details
        buildMyInfo();

        // my phrases
        buildMyPhrases();

        // dictionary
        LinearLayout c6 = card("فەرهەنگی تایبەت");
        TextView cnt = text("وشەی فێربوو: " + Kurdish.toKuDigits(String.valueOf(Dict.learnedCount(this))),
                14, 0xFF444444, false);
        c6.addView(cnt);
        bigButton(c6, "سڕینەوەی هەموو وشە فێربووەکان", RED, v -> {
            Dict.clearAll(this);
            cnt.setText("وشەی فێربوو: ٠");
            Toast.makeText(this, "سڕایەوە", Toast.LENGTH_SHORT).show();
        });

        // about
        LinearLayout c7 = card("دەربارە");
        TextView by = text("دروستکراوە لەلایەن گەشتیار یوسف و تیمی پرۆفیسۆر", 15, GREEN, true);
        by.setPadding(0, dp(2), 0, dp(6));
        c7.addView(by);
        bigButton(c7, "✈️ کەناڵی تەلەگرام: t.me/professorkurdish", 0xFF229ED9, v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://t.me/professorkurdish")));
            } catch (Exception e) {
                Toast.makeText(this, "t.me/professorkurdish", Toast.LENGTH_LONG).show();
            }
        });
        c7.addView(text("پڕۆفیسۆربۆرد · وەشانی ٨.٠\nهیچ شتێک لە مۆبایلەکەت دەرناچێت، چونکە ئەپەکە مۆڵەتی ئینتەرنێتی نییە.\n"
                + "دەستلێدانی درێژ لەسەر بۆشایی: گۆڕینی کیبۆرد · لەسەر 🌐: ڕێکخستنەکان", 13, 0xFF555555, false));

        updateStatus();
    }

    private LinearLayout shortcutCard;

    private void buildShortcuts() {
        if (shortcutCard == null) {
            shortcutCard = card("کورتکراوەکان");
        } else {
            while (shortcutCard.getChildCount() > 1) shortcutCard.removeViewAt(1);
        }
        LinearLayout c = shortcutCard;
        c.addView(text("کورتکراوەکە بنووسە و بۆشایی لێبدە، دەبێتە دەقە تەواوەکە", 12.5f, 0xFF6B776F, false));
        final List<String[]> list = new ArrayList<>();
        String raw = Prefs.s(this, Prefs.SHORTCUTS, Prefs.DEFAULT_SHORTCUTS);
        for (String line : raw.split("\n")) {
            int t = line.indexOf('\t');
            if (t > 0 && t < line.length() - 1) list.add(new String[]{line.substring(0, t), line.substring(t + 1)});
        }
        for (int i = 0; i < list.size(); i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(rounded(0xFFF0F3F1, 10));
            row.setPadding(dp(10), dp(6), dp(6), dp(6));
            TextView k = text(list.get(i)[0], 15, GREEN, true);
            row.addView(k, new LinearLayout.LayoutParams(dp(70), WRAP));
            TextView v = text("← " + list.get(i)[1], 14, 0xFF333333, false);
            row.addView(v, new LinearLayout.LayoutParams(0, WRAP, 1));
            TextView del = text("✕", 18, RED, true);
            del.setPadding(dp(10), dp(2), dp(10), dp(2));
            del.setOnClickListener(x -> {
                list.remove(idx);
                saveShortcuts(list);
                buildShortcuts();
            });
            row.addView(del);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
            lp.setMargins(0, dp(3), 0, dp(3));
            c.addView(row, lp);
        }
        EditText ek = new EditText(this);
        ek.setHint("کورتکراوە (نموونە: سچ)");
        ek.setTypeface(font);
        ek.setSingleLine(true);
        c.addView(ek, new LinearLayout.LayoutParams(MATCH, WRAP));
        EditText ev = new EditText(this);
        ev.setHint("دەقی تەواو (نموونە: سڵاو، چۆنی؟)");
        ev.setTypeface(font);
        c.addView(ev, new LinearLayout.LayoutParams(MATCH, WRAP));
        bigButton(c, "+ زیادکردن", GREEN, x -> {
            String k = ek.getText().toString().trim().replace("\t", " ");
            String v = ev.getText().toString().replace("\t", " ").replace("\n", " ").trim();
            if (k.isEmpty() || v.isEmpty() || k.contains(" ")) {
                Toast.makeText(this, "کورتکراوە دەبێت یەک وشە بێت و دەقەکەش بەتاڵ نەبێت", Toast.LENGTH_SHORT).show();
                return;
            }
            for (int i = list.size() - 1; i >= 0; i--) if (list.get(i)[0].equals(k)) list.remove(i);
            list.add(new String[]{k, v});
            saveShortcuts(list);
            buildShortcuts();
        });
    }

    private LinearLayout myInfoCard;

    private void buildMyInfo() {
        myInfoCard = card("زانیاریی من");
        LinearLayout c = myInfoCard;
        c.addView(text("یەک جار بینووسە؛ لە کیبۆرد ✨ ← «زانیاریی من» بە یەک دەستلێدان دادەنرێن. تەنها لەسەر مۆبایلەکەت دەمێنێتەوە.",
                12.5f, 0xFF6B776F, false));
        for (int i = 0; i < MyInfo.KEYS.length; i++) {
            final String key = MyInfo.KEYS[i];
            TextView l = text(MyInfo.NAMES[i], 13, 0xFF1F2A22, true);
            l.setPadding(0, dp(8), 0, 0);
            c.addView(l);
            EditText e = new EditText(this);
            e.setTypeface(font);
            e.setText(Prefs.s(this, key, ""));
            e.setTextSize(15);
            if (key.contains("phone")) e.setInputType(InputType.TYPE_CLASS_PHONE);
            else if (key.equals("me_email")) e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
            else if (key.equals("me_address") || key.equals("me_note")) e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            e.addTextChangedListener(new android.text.TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int d) {}
                @Override public void onTextChanged(CharSequence s, int a, int b, int d) {}
                @Override public void afterTextChanged(android.text.Editable s) {
                    Prefs.put(SettingsActivity.this, key, s.toString());
                }
            });
            c.addView(e, new LinearLayout.LayoutParams(MATCH, WRAP));
        }
        bigButton(c, "📍 مۆڵەتی شوێن (بۆ ناردنی شوێنی ئێستا)", 0xFF3949AB, v -> requestPermissions(
                new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION}, 43));
    }

    private LinearLayout phraseCard;

    private void buildMyPhrases() {
        if (phraseCard == null) phraseCard = card("ڕستە ئامادەکانی خۆم");
        else while (phraseCard.getChildCount() > 1) phraseCard.removeViewAt(1);
        LinearLayout c = phraseCard;
        c.addView(text("لە کیبۆرد: 💬 ← «هی خۆم»", 12.5f, 0xFF6B776F, false));
        final List<String> list = new ArrayList<>();
        for (String x : Prefs.s(this, Prefs.MY_PHRASES, "").split("\n")) if (!x.trim().isEmpty()) list.add(x);
        for (int i = 0; i < list.size(); i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(rounded(0xFFF0F3F1, 10));
            row.setPadding(dp(12), dp(8), dp(6), dp(8));
            row.addView(text(list.get(i), 14, 0xFF333333, false), new LinearLayout.LayoutParams(0, WRAP, 1));
            TextView del = text("✕", 18, RED, true);
            del.setPadding(dp(10), dp(2), dp(10), dp(2));
            del.setOnClickListener(x -> {
                list.remove(idx);
                Prefs.put(this, Prefs.MY_PHRASES, android.text.TextUtils.join("\n", list));
                buildMyPhrases();
            });
            row.addView(del);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH, WRAP);
            lp.setMargins(0, dp(3), 0, dp(3));
            c.addView(row, lp);
        }
        EditText ep = new EditText(this);
        ep.setHint("ڕستەی نوێ بنووسە...");
        ep.setTypeface(font);
        c.addView(ep, new LinearLayout.LayoutParams(MATCH, WRAP));
        bigButton(c, "+ زیادکردن", GREEN, x -> {
            String v = ep.getText().toString().replace("\n", " ").trim();
            if (v.isEmpty()) return;
            list.remove(v);
            list.add(0, v);
            Prefs.put(this, Prefs.MY_PHRASES, android.text.TextUtils.join("\n", list));
            buildMyPhrases();
        });
    }

    private void saveShortcuts(List<String[]> list) {
        StringBuilder b = new StringBuilder();
        for (String[] p : list) b.append(p[0]).append('\t').append(p[1]).append('\n');
        Prefs.put(this, Prefs.SHORTCUTS, b.toString());
    }

    private void updateStatus() {
        if (status == null) return;
        boolean enabled = false;
        boolean selected = false;
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) {
                for (InputMethodInfo i : imm.getEnabledInputMethodList()) {
                    if (i.getPackageName().equals(getPackageName())) enabled = true;
                }
            }
            String def = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
            selected = def != null && def.startsWith(getPackageName() + "/");
        } catch (Exception ignored) {
        }
        if (enabled && selected) {
            status.setText("✅ کیبۆردەکە ئامادەیە و بەکاردێت");
            status.setTextColor(GREEN);
        } else if (enabled) {
            status.setText("⚠️ چالاکە، بەڵام هێشتا هەڵنەبژێردراوە (هەنگاوی ٢)");
            status.setTextColor(0xFFB26A00);
        } else {
            status.setText("❌ هێشتا چالاک نەکراوە (هەنگاوی ١)");
            status.setTextColor(RED);
        }
        if (step1 != null) step1.setAlpha(enabled ? 0.5f : 1f);
        if (step2 != null) step2.setAlpha(selected ? 0.5f : 1f);
    }
}
