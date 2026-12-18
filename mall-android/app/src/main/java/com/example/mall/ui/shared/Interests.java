package com.example.mall.ui.shared;

import android.content.Context;
import android.content.SharedPreferences;
import com.example.mall.model.Product;
import com.google.gson.Gson;
import java.util.*;

public final class Interests {
    public static final String VISITS = "visits", FAVORITES = "favorites", SEARCH = "search";
    private final SharedPreferences prefs;
    private final String key;
    private static final Gson JSON = new Gson();

    public Interests(Context context) {
        prefs = context.getSharedPreferences("visits", Context.MODE_PRIVATE);
        key = AddressForm.accountKey();
        if (!prefs.contains(key + VISITS) && prefs.contains(key)) {
            // Older builds kept an unordered set of visited IDs.
            try {
                save(VISITS, new ArrayList<>(prefs.getStringSet(key, Collections.emptySet())));
                prefs.edit().remove(key).apply();
            } catch (ClassCastException ex) {
                android.util.Log.w("Interests", "旧版浏览记录格式异常");
            }
        }
    }

    public List<String> list(String kind) {
        List<String> result = new ArrayList<>();
        try {
            String[] values = JSON.fromJson(prefs.getString(key + kind, "[]"), String[].class);
            if (values != null) for (String value : values)
                if (value != null && !value.trim().isEmpty()) result.add(value);
        } catch (com.google.gson.JsonParseException | ClassCastException ex) {
            android.util.Log.w("Interests", "本地记录格式异常，已跳过读取");
        }
        return result;
    }

    private void save(String kind, List<String> values) {
        prefs.edit().putInt(key + "historyVersion", 1).putString(key + kind, JSON.toJson(values)).apply();
    }

    public void clear(String kind) { save(kind, Collections.emptyList()); }

    public void remember(String kind, String value) {
        var values = list(kind);
        values.remove(value);
        values.add(0, value);
        int limit = SEARCH.equals(kind) ? 10 : VISITS.equals(kind) ? 200 : values.size();
        save(kind, values.subList(0, Math.min(limit, values.size())));
    }

    public boolean toggle(long id) {
        var favorites = list(FAVORITES);
        boolean added = !favorites.remove(String.valueOf(id));
        if (added) favorites.add(0, String.valueOf(id));
        save(FAVORITES, favorites);
        return added;
    }

    // Rank by recent category affinity, keyword matches and popularity. Penalize
    // repeated impressions and reserve every fourth slot for exploration.
    public List<Product> recommend(List<Product> catalog, String surface, int limit) {
        var picks = rank(catalog, surface, limit);
        recordShown(surface, picks);
        return picks;
    }

    public void recordShown(String surface, List<Product> picks) {
        List<String> ids = new ArrayList<>();
        for (Product product : picks) ids.add(String.valueOf(product.id));
        save(surface, ids);
    }

    public List<Product> rank(List<Product> catalog, String surface, int limit) {
        List<String> views = list(VISITS), terms = list(SEARCH);
        Set<String> favorites = new HashSet<>(list(FAVORITES));
        Set<String> previous = new HashSet<>(list(surface));
        Map<String, Double> affinity = new HashMap<>();
        Map<Long, Double> relevance = new HashMap<>();
        List<Product> pool = new ArrayList<>();
        for (Product p : catalog) {
            String id = String.valueOf(p.id);
            int age = views.indexOf(id);
            double interest = age < 0 ? 0 : 3 * Math.exp(-age / 8.0);
            if (favorites.contains(id)) interest += 5;
            double match = 0;
            String text = (p.name + " " + p.category).toLowerCase(Locale.ROOT);
            for (int i = 0; i < terms.size(); i++) {
                if (text.contains(terms.get(i).toLowerCase(Locale.ROOT))) {
                    match = 3.0 / (i + 1);
                    break;
                }
            }
            affinity.merge(p.category, interest + match, Double::sum);
            relevance.put(p.id, match + 0.25 * Math.log1p(p.sales) - (age >= 0 && age < 3 ? 2 : 0));
            if (p.stock > 0) pool.add(p);
        }
        // When enough alternatives exist, never repeat the preceding batch.
        if (pool.stream().filter(p -> !previous.contains(String.valueOf(p.id))).count() >= limit)
            pool.removeIf(p -> previous.contains(String.valueOf(p.id)));
        Random random = new Random();
        Map<String, Integer> counts = new HashMap<>();
        List<Product> picks = new ArrayList<>();
        List<String> shown = new ArrayList<>();
        while (!pool.isEmpty() && picks.size() < limit) {
            boolean explore = picks.size() % 4 == 3;
            Product best = null;
            double high = Double.NEGATIVE_INFINITY;
            for (Product p : pool) {
                double score = random.nextDouble() * 2 - counts.getOrDefault(p.category, 0) * 2.5;
                if (!explore) score += relevance.get(p.id) + 2 * Math.log1p(affinity.get(p.category));
                if (previous.contains(String.valueOf(p.id))) score -= 5;
                if (score > high) { high = score; best = p; }
            }
            pool.remove(best);
            picks.add(best);
            shown.add(String.valueOf(best.id));
            counts.merge(best.category, 1, Integer::sum);
        }
        if (shown.size() > 1 && shown.equals(list(surface))) {
            Collections.rotate(shown, 1);
            Collections.rotate(picks, 1);
        }
        return picks;
    }
}
