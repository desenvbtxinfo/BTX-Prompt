package br.com.btx.prompt;

import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Guarda os roteiros no armazenamento privado do app. */
final class ScriptStore {
    private final SharedPreferences prefs;
    final List<Script> scripts = new ArrayList<Script>();

    ScriptStore(SharedPreferences prefs, String sampleText) {
        this.prefs = prefs;
        String json = prefs.getString("scripts", null);
        if (json == null) {
            // Primeira vez nesta versão: aproveita o texto que já estava no app.
            String old = prefs.getString("text", null);
            Script first = create(old == null ? "Boas-vindas" : "Meu roteiro",
                    old == null ? sampleText : old);
            prefs.edit().putString("current", first.id).apply();
            save();
            return;
        }
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.getJSONObject(i);
                scripts.add(new Script(o.getString("id"), o.getString("title"),
                        o.getString("text"), o.optLong("updatedAt")));
            }
        } catch (JSONException e) {
            // Mantém uma cópia do conteúdo ilegível antes que ele seja sobrescrito.
            prefs.edit().putString("scripts_backup", json).apply();
        }
    }

    /** Cria no topo da lista. Chame save() em seguida. */
    Script create(String title, String text) {
        Script s = new Script(UUID.randomUUID().toString(), title, text,
                System.currentTimeMillis());
        scripts.add(0, s);
        return s;
    }

    Script current() {
        String id = prefs.getString("current", "");
        for (Script s : scripts) if (s.id.equals(id)) return s;
        return null;
    }

    void setCurrent(Script s) { prefs.edit().putString("current", s == null ? "" : s.id).apply(); }

    void save() {
        JSONArray array = new JSONArray();
        try {
            for (Script s : scripts) {
                array.put(new JSONObject().put("id", s.id).put("title", s.title)
                        .put("text", s.text).put("updatedAt", s.updatedAt));
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        prefs.edit().putString("scripts", array.toString()).apply();
    }
}
