package com.example.mall;

import android.os.SystemClock;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.example.mall.network.RetrofitClient;
import com.example.mall.ui.auth.LoginActivity;
import org.junit.Test;
import org.junit.runner.RunWith;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.junit.Assert.*;
import static org.hamcrest.Matchers.allOf;

@RunWith(AndroidJUnit4.class)
public class SessionNavigationTest {
    // 只在显式开启的隔离测试中记录演示页面，不截取登录信息。
    private void preview(String name) throws Exception {
        if (!"true".equals(androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("previews"))) return;
        var test = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation();
        SystemClock.sleep(400);
        var screen = test.getUiAutomation().takeScreenshot();
        var file = new java.io.File(test.getTargetContext().getFilesDir(), name + ".png");
        try (var stream = new java.io.FileOutputStream(file)) {
            android.graphics.Bitmap.createScaledBitmap(screen, 405, Math.round(405f * screen.getHeight() / screen.getWidth()), true)
                    .compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream);
        } finally {
            screen.recycle();
        }
    }

    private void waitForRotation(boolean landscape) {
        var context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
        long end = SystemClock.elapsedRealtime() + 6000;
        while (SystemClock.elapsedRealtime() < end) {
            boolean wide = context.getResources().getConfiguration().orientation
                    == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
            if (wide == landscape) return;
            SystemClock.sleep(100);
        }
        fail("屏幕方向未更新");
    }

    private void waitFor(int id) {
        waitFor(withId(id));
    }

    private void waitFor(org.hamcrest.Matcher<android.view.View> view) {
        long deadline = SystemClock.elapsedRealtime() + 12000;
        while (true) {
            try {
                onView(view).check(matches(isDisplayed()));
                return;
            } catch (androidx.test.espresso.NoMatchingViewException | AssertionError ex) {
                if (SystemClock.elapsedRealtime() >= deadline) throw ex;
                SystemClock.sleep(150);
            }
        }
    }

    @Test public void expiredSessionReturnsToLogin() {
        var expired = new com.example.mall.model.LoginResponse();
        expired.userId = 123;
        expired.username = "expired";
        expired.token = "expired-session";
        RetrofitClient.session.save(expired);
        var context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals(expired.token, new com.example.mall.utils.SessionManager(context).token());
        try (var screen = ActivityScenario.launch(com.example.mall.ui.main.MainActivity.class)) {
            waitFor(withText(R.string.login_title));
            assertTrue(RetrofitClient.session.token().isEmpty());
            assertEquals(0, RetrofitClient.session.userId());
            assertTrue(RetrofitClient.session.username().isEmpty());
        }
    }

    @Test public void registerLoginNavigateLogout() throws Exception {
        String name = "test" + System.currentTimeMillis();
        String password = "demo-abc123";
        try (var screen = ActivityScenario.launch(LoginActivity.class)) {
            preview("login");
            onView(withId(R.id.switchMode)).perform(scrollTo(), click());
            onView(withId(R.id.username)).perform(replaceText(name));
            onView(withId(R.id.password)).perform(replaceText(password));
            onView(withId(R.id.confirm)).perform(replaceText(password), closeSoftKeyboard());
            onView(withId(R.id.submit)).perform(scrollTo(), click());
            waitFor(withText(R.string.login_title));
            onView(withId(R.id.username)).check(matches(withText(name)));
            onView(withId(R.id.password)).perform(replaceText(password), closeSoftKeyboard());
            onView(withId(R.id.submit)).perform(scrollTo(), click());
            waitFor(R.id.home);
            assertEquals(name, RetrofitClient.session.username());
            assertTrue(RetrofitClient.API.cart().execute().isSuccessful());
            onView(withId(R.id.category)).perform(click());
            onView(withId(R.id.cart)).perform(click());
            waitFor(withText(R.string.shopping));
            onView(withId(R.id.retry)).check(matches(withText(R.string.shopping))).perform(click());
            onView(withId(R.id.profile)).perform(click());
            onView(withId(R.id.username)).check(matches(withText(name)));
            onView(withId(R.id.logout)).perform(click());
            waitFor(withText(R.string.login_title));
            assertTrue(RetrofitClient.session.token().isEmpty());
        }
    }

    @Test public void browseAndBuyInTestCatalog() throws Exception {
        org.junit.Assume.assumeTrue("true".equals(androidx.test.platform.app.InstrumentationRegistry
                .getArguments().getString("testCatalog")));
        var api = RetrofitClient.API;
        var input = new com.example.mall.model.Credentials("buyer" + System.nanoTime(), "demo-cart");
        assertTrue(api.register(input).execute().isSuccessful());
        var login = api.login(input).execute().body().data;
        RetrofitClient.session.save(login);
        try (var screen = ActivityScenario.launch(com.example.mall.ui.main.MainActivity.class)) {
            waitFor(R.id.badge);
            preview("home");
            onView(withId(R.id.category)).perform(click());
            waitFor(withText("Books"));
            onView(withText("Books")).perform(click());
            waitFor(withText("Atlas"));
            preview("category");
            onView(withId(R.id.home)).perform(click());
            waitFor(R.id.badge);
            onView(withId(R.id.keyword)).perform(replaceText("Memo"), closeSoftKeyboard());
            onView(withId(R.id.search)).perform(click());
            waitFor(withText("Memo Pad"));
            onView(withId(R.id.add)).perform(click());
            long deadline = SystemClock.elapsedRealtime() + 5000;
            while (api.cart().execute().body().data.isEmpty() && SystemClock.elapsedRealtime() < deadline)
                SystemClock.sleep(100);
            assertEquals(1, api.cart().execute().body().data.size());
            onView(withText("Memo Pad")).perform(click());
            waitFor(withText("Notebook"));
            preview("detail");
            int initialStock = api.products(null, "Memo").execute().body().data.get(0).stock;
            onView(withId(R.id.buy)).perform(click());
            waitFor(withId(R.id.receiver));
            onView(withId(R.id.receiver)).perform(replaceText("Test"));
            onView(withId(R.id.phone)).perform(replaceText("13800000000"));
            onView(withId(R.id.address)).perform(scrollTo(), replaceText("Campus"), closeSoftKeyboard());
            onView(withId(R.id.submit)).perform(click());
            waitFor(R.id.number);
            androidx.test.espresso.Espresso.pressBack();
            waitFor(withText("Notebook"));
            assertEquals(1, api.orders().execute().body().data.size());
            assertEquals(1, api.cart().execute().body().data.size());
            var product = api.products(null, "Memo").execute().body().data.get(0);
            assertEquals(initialStock - 1, product.stock);
            var context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
            var cached = new java.util.concurrent.CompletableFuture<java.util.List<com.example.mall.model.Product>>();
            com.example.mall.db.ProductCache.get(context).read(null, cached::complete);
            assertEquals(3, cached.get(5, java.util.concurrent.TimeUnit.SECONDS).size());
            androidx.test.espresso.Espresso.pressBack();
        } finally {
            RetrofitClient.session.clearIfCurrent(login.token);
        }
    }

    @Test public void offlineCatalogAndRetry() throws Exception {
        org.junit.Assume.assumeTrue("true".equals(androidx.test.platform.app.InstrumentationRegistry
                .getArguments().getString("testCatalog")));
        var api = RetrofitClient.API;
        var input = new com.example.mall.model.Credentials("offline" + System.nanoTime(), "demo-cart");
        assertTrue(api.register(input).execute().isSuccessful());
        var login = api.login(input).execute().body().data;
        RetrofitClient.session.save(login);
        var context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
        var catalog = api.products(null, null).execute().body().data;
        com.example.mall.db.ProductCache.get(context).replace(java.util.Collections.emptyList());
        RetrofitClient.API = new retrofit2.Retrofit.Builder().baseUrl("http://127.0.0.1:1/")
                .addConverterFactory(retrofit2.converter.gson.GsonConverterFactory.create())
                .build().create(com.example.mall.network.MallApiService.class);
        try (var screen = ActivityScenario.launch(com.example.mall.ui.main.MainActivity.class)) {
            waitFor(withText(R.string.failed));
            com.example.mall.db.ProductCache.get(context).replace(catalog);
            onView(withId(R.id.retry)).perform(click());
            waitFor(withText("离线缓存 · 价格和库存以联网后为准"));
            onView(withId(R.id.badge)).perform(click());
            waitFor(withText("离线缓存 · 联网后可购买"));
            onView(withId(R.id.buy)).check(matches(org.hamcrest.Matchers.not(isEnabled())));
            onView(withId(R.id.add)).check(matches(org.hamcrest.Matchers.not(isEnabled())));
            RetrofitClient.API = api;
            onView(withId(R.id.retry)).perform(click());
            waitFor(withText("Notebook"));
            onView(withId(R.id.buy)).check(matches(isEnabled()));
            androidx.test.espresso.Espresso.pressBack();
        } finally {
            RetrofitClient.API = api;
            RetrofitClient.session.clearIfCurrent(login.token);
        }
    }

    @Test public void checkoutSelectedItemsAndReadHistory() throws Exception {
        org.junit.Assume.assumeTrue("true".equals(androidx.test.platform.app.InstrumentationRegistry
                .getArguments().getString("testCatalog")));
        var api = RetrofitClient.API;
        var credentials = new com.example.mall.model.Credentials("cart" + System.nanoTime(), "demo-cart");
        assertTrue(api.register(credentials).execute().isSuccessful());
        var login = api.login(credentials).execute().body().data;
        RetrofitClient.session.save(login);
        var products = api.products(null, null).execute().body().data;
        for (var p : products) {
            var input = new com.example.mall.model.CartChange();
            input.productId = p.id;
            input.quantity = 1;
            assertTrue(api.add(input).execute().isSuccessful());
        }

        try (var screen = ActivityScenario.launch(com.example.mall.ui.main.MainActivity.class)) {
            waitFor(R.id.profile);
            onView(withId(R.id.profile)).perform(click());
            preview("profile");
            screen.recreate();
            waitFor(R.id.shipping);
            onView(withId(R.id.username)).check(matches(withText(login.username)));
            onView(withId(R.id.shipping)).perform(click());
            waitFor(R.id.save);
            onView(withId(R.id.receiver)).perform(replaceText("Buyer"));
            onView(withId(R.id.phone)).perform(replaceText("13800000000"));
            onView(withId(R.id.address)).perform(replaceText("Room 8"), closeSoftKeyboard());
            onView(withId(R.id.save)).perform(scrollTo(), click());
            waitFor(R.id.cart);
            onView(withId(R.id.cart)).perform(click());
            waitFor(withText("去结算 (3)"));
            onView(withId(R.id.all)).perform(click());
            waitFor(withText("去结算 (0)"));
            onView(withId(R.id.all)).perform(click());
            waitFor(withText("去结算 (3)"));
            onView(withContentDescription("Memo Pad")).perform(click());
            waitFor(withText("去结算 (2)"));
            onView(allOf(withId(R.id.plus), hasSibling(withId(R.id.quantity)),
                    isDescendantOfA(allOf(hasDescendant(withText("Atlas")), hasSibling(withId(R.id.icon)))))).perform(click());
            waitFor(withText("去结算 (3)"));
            preview("cart");
            onView(withId(R.id.settle)).perform(click());
            waitFor(withText("Room 8"));
            waitFor(allOf(withId(R.id.submit), isEnabled()));
            preview("checkout");
            onView(withId(R.id.address)).perform(scrollTo(), click());
            onView(withId(R.id.submit)).check(matches(isDisplayed()));
            onView(withId(R.id.address)).perform(closeSoftKeyboard());
            var device = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getUiAutomation();
            try {
                assertTrue(device.setRotation(android.app.UiAutomation.ROTATION_FREEZE_90));
                waitForRotation(true);
                waitFor(allOf(withId(R.id.submit), isEnabled()));
                onView(withId(R.id.address)).check(matches(withText("Room 8")));
            } finally {
                device.setRotation(android.app.UiAutomation.ROTATION_UNFREEZE);
            }
            waitForRotation(false);
            waitFor(allOf(withId(R.id.submit), isEnabled()));
            // 方向更新早于系统旋转过渡结束，等待窗口稳定再发送真实双击。
            device.waitForIdle(700, 6000);
            onView(withId(R.id.submit)).perform(doubleClick());
            waitFor(R.id.number);
            onView(withId(R.id.number)).perform(click());
            waitFor(withText("Room 8"));
            preview("order");
            onView(withText("Atlas")).check(matches(isDisplayed()));
            onView(withText("Pencil")).check(matches(isDisplayed()));
            var history = api.orders().execute().body().data;
            assertEquals(1, history.size());
            var order = history.get(0);
            assertEquals("31.50", order.total.toPlainString());
            var detail = api.order(order.id).execute().body().data;
            assertEquals(2, detail.items.size());
            assertEquals("Buyer", detail.receiver);
            var left = api.cart().execute().body().data;
            assertEquals(1, left.size());
            assertEquals("Memo Pad", left.get(0).name);
            assertFalse(left.get(0).checked);
            androidx.test.espresso.Espresso.pressBack();
            androidx.test.espresso.Espresso.pressBack();
            waitFor(R.id.remove);
            onView(withId(R.id.remove)).perform(click());
            onView(withId(android.R.id.button1)).perform(click());
            waitFor(withText(R.string.shopping));
            onView(withId(R.id.profile)).perform(click());
            onView(withId(R.id.orders)).perform(click());
            waitFor(R.id.number);
            androidx.test.espresso.Espresso.pressBack();
        } finally {
            RetrofitClient.session.clearIfCurrent(login.token);
        }
    }
}
