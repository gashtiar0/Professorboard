package app.professor.board;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Clipboard history with pinned items, stored only on the phone. */
public final class ClipStore {
    public static final class Item {
        public final String text;
        public boolean pin;

        Item(String t, boolean p) {
            text = t;
            pin = p;
        }
    }

    private static final int MAX_UNPINNED = 40;
    private final SharedPreferences sp;
    public final List<Item> items = new ArrayList<>();

    public ClipStore(Context c) {
        sp = c.getSharedPreferences("pb_clip", Context.MODE_PRIVATE);
        try {
            JSONArray arr = new JSONArray(sp.getString("items", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                items.add(new Item(o.getString("t"), o.optBoolean("p", false)));
            }
        } catch (JSONException ignored) {
        }
    }

    private void save() {
        JSONArray arr = new JSONArray();
        try {
            for (Item it : items) {
                JSONObject o = new JSONObject();
                o.put("t", it.text);
                o.put("p", it.pin);
                arr.put(o);
            }
        } catch (JSONException ignored) {
        }
        sp.edit().putString("items", arr.toString()).apply();
    }

    public void add(String t) {
        if (t == null || t.trim().isEmpty() || t.length() > 8000) return;
        boolean pin = false;
        for (int i = items.size() - 1; i >= 0; i--) {
            if (items.get(i).text.equals(t)) {
                pin = items.get(i).pin;
                items.remove(i);
            }
        }
        items.add(0, new Item(t, pin));
        int unpinned = 0;
        for (int i = 0; i < items.size(); i++) {
            if (!items.get(i).pin) {
                unpinned++;
                if (unpinned > MAX_UNPINNED) {
                    items.remove(i);
                    i--;
                }
            }
        }
        save();
    }

    public void togglePin(int i) {
        if (i < 0 || i >= items.size()) return;
        items.get(i).pin = !items.get(i).pin;
        save();
    }

    public void remove(int i) {
        if (i < 0 || i >= items.size()) return;
        items.remove(i);
        save();
    }

    public void clearUnpinned() {
        for (int i = items.size() - 1; i >= 0; i--) if (!items.get(i).pin) items.remove(i);
        save();
    }
}
