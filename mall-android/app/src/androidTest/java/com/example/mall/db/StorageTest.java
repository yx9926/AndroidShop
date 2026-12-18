package com.example.mall.db;

import androidx.test.platform.app.InstrumentationRegistry;
import com.example.mall.ui.shared.AddressForm;
import com.example.mall.ui.shared.Interests;
import org.junit.Test;
import static org.junit.Assert.*;

public class StorageTest {
    @org.junit.BeforeClass public static void isolatedOnly() {
        assertEquals("请使用 -PisolatedTests=true 构建独立测试包", "com.example.mall.isolated",
                androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext().getPackageName());
    }

    private static final String DAMAGED = """
            [null,{"id":"old","receiver":"甲","phone":"13800000000","address":"旧地址"},
            {"id":"missing","receiver":"乙","phone":"13800000001","address":"待恢复"}]
            """;

    @Test public void dismissedSnapshotStaysDismissed() {
        var context = InstrumentationRegistry.getInstrumentation().getContext();
        var prefs = context.getSharedPreferences("shipping", 0);
        String key = AddressForm.accountKey();
        prefs.edit().putString(key + "book", DAMAGED).apply();
        try {
            assertEquals(2, AddressForm.book(context).size());
            assertTrue(AddressForm.hasBackup(context));
            assertTrue(AddressForm.discardBackup(context, key));
            for (int i = 0; i < 2; i++) {
                assertEquals(2, AddressForm.book(context).size());
                assertFalse(AddressForm.hasBackup(context));
            }
            prefs.edit().putString(key + "book", DAMAGED.replace("旧地址", "新地址")).apply();
            AddressForm.book(context);
            assertTrue(AddressForm.hasBackup(context));
        } finally {
            prefs.edit().remove(key + "book").remove(key + "bookBackup").remove(key + "dismissedBackup").apply();
        }
    }

    @Test public void restoreUsesFreshBookAndChecksOwner() {
        var context = InstrumentationRegistry.getInstrumentation().getContext();
        var prefs = context.getSharedPreferences("shipping", 0);
        String key = AddressForm.accountKey();
        String url = com.example.mall.network.ApiConfig.BASE_URL;
        assertEquals("http://10.0.2.2:18081/", url);
        String other = url + "#704#other#";
        String remote = key.replace(url, "https://example.test/");
        prefs.edit().putString(key + "book", DAMAGED).putString(other + "book", "[]")
                .putString(remote + "book", "[]").apply();
        try {
            var stale = AddressForm.book(context);
            var latest = AddressForm.book(context);
            latest.get(0).address = "最新地址";
            latest.get(1).id = "new";
            AddressForm.store(context, latest);
            for (String foreign : new String[]{other, remote}) {
                prefs.edit().putString(foreign + "bookBackup", "foreign").apply();
                assertEquals(-1, AddressForm.restoreBackup(context, foreign, stale));
                assertFalse(AddressForm.discardBackup(context, foreign));
                assertEquals("foreign", prefs.getString(foreign + "bookBackup", ""));
                assertEquals("[]", prefs.getString(foreign + "book", ""));
            }
            assertEquals(1, AddressForm.restoreBackup(context, key, stale));
            var result = AddressForm.book(context);
            assertEquals(3, result.size());
            assertEquals("最新地址", result.get(0).address);
            assertEquals("new", result.get(1).id);
            assertEquals("missing", result.get(2).id);
        } finally {
            for (String owner : new String[]{key, other, remote})
                prefs.edit().remove(owner + "book").remove(owner + "bookBackup").remove(owner + "bookVersion").apply();
        }
    }

    @Test public void distinctCatalogs() {
        String first = ProductCache.databaseName("https://shop.example/a/");
        assertNotEquals(first, ProductCache.databaseName("https://shop.example/b/"));
        assertNotEquals(first, ProductCache.databaseName("https://shop.example:8443/a/"));
        assertNotEquals("catalog.db", first);
    }

    @Test public void migrateLegacyAddress() {
        var context = InstrumentationRegistry.getInstrumentation().getContext();
        String key = AddressForm.accountKey();
        var prefs = context.getSharedPreferences("shipping", 0);
        prefs.edit().remove(key + "book").putString(key + "address", "旧地址").apply();
        try {
            assertEquals("旧地址", AddressForm.book(context).get(0).address);
            assertEquals(1, prefs.getInt(key + "bookVersion", 0));
            assertEquals("旧地址", prefs.getString(key + "address", ""));
            assertEquals("legacy", AddressForm.book(context).get(0).id);
        } finally {
            prefs.edit().remove(key + "book").remove(key + "bookVersion").remove(key + "address").apply();
        }
    }

    @Test public void backupRestoresOnlyMissingEntries() {
        var context = InstrumentationRegistry.getInstrumentation().getContext();
        String key = AddressForm.accountKey();
        var prefs = context.getSharedPreferences("shipping", 0);
        prefs.edit().putString(key + "book", """
                [null,{"id":"restore","receiver":"收件人","phone":"13800000000","address":"旧地址"}]
                """).apply();
        try {
            var entries = AddressForm.book(context);
            assertTrue(AddressForm.hasBackup(context));
            entries.clear();
            AddressForm.store(context, entries);
            assertEquals(1, AddressForm.restoreBackup(context, key, entries));
            assertEquals(0, AddressForm.restoreBackup(context, key, entries));
            assertEquals("旧地址", AddressForm.book(context).get(0).address);
            AddressForm.discardBackup(context, key);
            assertFalse(AddressForm.hasBackup(context));
        } finally {
            prefs.edit().remove(key + "book").remove(key + "bookVersion").remove(key + "bookBackup").apply();
        }
    }

    @Test public void damagedPreferences() {
        var context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String key = AddressForm.accountKey();
        var shipping = context.getSharedPreferences("shipping", 0);
        var visits = context.getSharedPreferences("visits", 0);
        String book = key + "book";
        String original = shipping.getString(book, null);
        String backup = shipping.getString(key + "bookBackup", null);
        try {
            for (String raw : new String[]{"[", "null", "[null]", "{}"}) {
                shipping.edit().putString(book, raw).apply();
                visits.edit().putString(key + "testBroken", raw).apply();
                assertTrue(AddressForm.book(context).isEmpty());
                assertTrue(shipping.contains(key + "bookBackup"));
                assertTrue(new Interests(context).list("testBroken").isEmpty());
            }
        } finally {
            shipping.edit().putString(book, original).putString(key + "bookBackup", backup).apply();
            visits.edit().remove(key + "testBroken").apply();
        }
    }
}
