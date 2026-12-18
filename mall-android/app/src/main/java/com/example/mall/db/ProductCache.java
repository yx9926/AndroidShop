package com.example.mall.db;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.*;
import android.os.Handler;
import android.os.Looper;
import com.example.mall.model.Product;
import com.google.gson.Gson;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

public final class ProductCache extends SQLiteOpenHelper {
    private static ProductCache instance;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Gson json = new Gson();

    public static synchronized ProductCache get(Context context) {
        if (instance == null) instance = new ProductCache(context.getApplicationContext());
        return instance;
    }

    private ProductCache(Context context) { super(context, databaseName(com.example.mall.network.ApiConfig.BASE_URL), null, 1); }

    static String databaseName(String baseUrl) {
        return "catalog-" + okio.ByteString.encodeUtf8(baseUrl).sha256().hex() + ".db";
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE catalog (id INTEGER PRIMARY KEY, data TEXT NOT NULL)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS catalog");
        onCreate(db);
    }

    // 仅用完整目录覆盖缓存，避免一次搜索清空其他分类。
    public void replace(List<Product> products) {
        worker.execute(() -> {
            try {
                SQLiteDatabase db = getWritableDatabase();
                db.beginTransaction();
                try {
                    db.delete("catalog", null, null);
                    for (Product p : products) {
                        ContentValues values = new ContentValues();
                        values.put("id", p.id);
                        values.put("data", json.toJson(p));
                        db.insertOrThrow("catalog", null, values);
                    }
                    db.setTransactionSuccessful();
                } finally {
                    db.endTransaction();
                }
            } catch (SQLiteException e) {
                android.util.Log.w("ProductCache", "商品缓存写入失败", e);
            }
        });
    }

    public void read(Long id, Consumer<List<Product>> callback) {
        worker.execute(() -> {
            List<Product> rows = new ArrayList<>();
            try (var cursor = getReadableDatabase().query("catalog", new String[]{"data"},
                    id == null ? null : "id=?", id == null ? null : new String[]{id.toString()},
                    null, null, "id ASC")) {
                while (cursor.moveToNext()) rows.add(json.fromJson(cursor.getString(0), Product.class));
            } catch (SQLiteException | com.google.gson.JsonParseException e) {
                rows.clear();
            }
            main.post(() -> callback.accept(rows));
        });
    }
}
