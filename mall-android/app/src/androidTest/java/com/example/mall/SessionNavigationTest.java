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
    @org.junit.BeforeClass public static void isolatedOnly() {
        assertEquals("请使用 -PisolatedTests=true 构建独立测试包", "com.example.mall.isolated",
                androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext().getPackageName());
    }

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

    @Test public void profileScrollsThroughAllRecommendations() throws Exception {
        var api = RetrofitClient.API;
        var login = new com.example.mall.model.LoginResponse();
        login.userId = 9998;
        login.username = "profile-test";
        login.token = "local-test";
        RetrofitClient.session.save(login);
        String products = java.util.stream.IntStream.rangeClosed(1, 12)
                .mapToObj(i -> "{\"id\":" + i + ",\"name\":\"双列推荐商品 长标题换行测试 " + i
                        + "\",\"price\":19.90,\"stock\":6,\"category\":\"测试\"}")
                .collect(java.util.stream.Collectors.joining(","));
        var client = new okhttp3.OkHttpClient.Builder().addInterceptor(chain -> {
            String rows = chain.request().url().encodedPath().endsWith("/products") ? products : "";
            return new okhttp3.Response.Builder().request(chain.request()).protocol(okhttp3.Protocol.HTTP_1_1)
                    .code(200).message("OK").body(okhttp3.ResponseBody.create(
                            okhttp3.MediaType.get("application/json"), "{\"code\":200,\"data\":[" + rows + "]}")).build();
        }).build();
        RetrofitClient.API = new retrofit2.Retrofit.Builder().baseUrl("http://127.0.0.1/")
                .client(client).addConverterFactory(retrofit2.converter.gson.GsonConverterFactory.create())
                .build().create(com.example.mall.network.MallApiService.class);
        try (var screen = ActivityScenario.launch(com.example.mall.ui.main.MainActivity.class)) {
            waitFor(R.id.profile);
            onView(withId(R.id.profile)).perform(click());
            waitFor(R.id.suggestionTitle);
            for (int round = 0; round < 2; round++) {
                if (round > 0) onView(withId(R.id.suggestionTitle)).perform(scrollTo(), click());
                onView(withId(R.id.profileScroll)).perform(swipeUp());
                onView(withId(R.id.profileEnd)).perform(scrollTo());
                waitFor(allOf(withId(R.id.profileEnd), isCompletelyDisplayed()));
                onView(withId(R.id.profileEnd)).check(matches(isCompletelyDisplayed()));
                screen.onActivity(activity -> {
                    android.view.ViewGroup rows = activity.findViewById(R.id.suggestions);
                    assertEquals(4, rows.getChildCount());
                    var last = (android.view.ViewGroup) rows.getChildAt(3);
                    assertEquals(2, last.getChildCount());
                    for (int i = 0; i < 2; i++) {
                        assertTrue(isCompletelyDisplayed().matches(last.getChildAt(i).findViewById(R.id.add)));
                        assertTrue(isCompletelyDisplayed().matches(last.getChildAt(i).findViewById(R.id.price)));
                    }
                });
            }
            preview("profile-bottom");
        } finally {
            RetrofitClient.API = api;
            RetrofitClient.session.clearIfCurrent(login.token);
        }
    }

    @Test public void searchSortsByNumericPrice() throws Exception {
        var api = RetrofitClient.API;
        var login = new com.example.mall.model.LoginResponse();
        login.userId = 9999;
        login.username = "sort-test";
        login.token = "local-test";
        RetrofitClient.session.save(login);
        String data = """
                {"code":200,"data":[
                    {"id":1,"name":"A","category":"测试","price":12.50,"stock":1},
                    {"id":2,"name":"B","category":"测试","price":2.75,"stock":1},
                    {"id":3,"name":"C","category":"测试","price":109.99,"stock":1}
                ]}
                """;
        var client = new okhttp3.OkHttpClient.Builder().addInterceptor(chain ->
                new okhttp3.Response.Builder().request(chain.request()).protocol(okhttp3.Protocol.HTTP_1_1)
                        .code(200).message("OK").body(okhttp3.ResponseBody.create(
                                okhttp3.MediaType.get("application/json"), data)).build()).build();
        RetrofitClient.API = new retrofit2.Retrofit.Builder().baseUrl("http://127.0.0.1/")
                .client(client).addConverterFactory(retrofit2.converter.gson.GsonConverterFactory.create())
                .build().create(com.example.mall.network.MallApiService.class);
        try (var screen = ActivityScenario.launch(com.example.mall.ui.catalog.SearchActivity.class)) {
            onView(withId(R.id.keyword)).perform(closeSoftKeyboard());
            waitFor(withText("A"));
            onView(withId(R.id.asc)).perform(click());
            verifyFirst(screen, "B");
            onView(withId(R.id.desc)).perform(click());
            verifyFirst(screen, "C");
        } finally {
            RetrofitClient.API = api;
            RetrofitClient.session.clearIfCurrent(login.token);
        }
    }

    private void verifyFirst(ActivityScenario<com.example.mall.ui.catalog.SearchActivity> screen, String expected) {
        onView(withId(R.id.results)).check(matches(isDisplayed()));
        screen.onActivity(activity -> {
            androidx.recyclerview.widget.RecyclerView grid = activity.findViewById(R.id.results);
            android.widget.TextView name = grid.findViewHolderForAdapterPosition(0).itemView.findViewById(R.id.name);
            assertEquals(expected, name.getText().toString());
        });
    }

    @Test public void personalizedBatches() {
        var context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
        var user = new com.example.mall.ui.shared.Interests(context);
        var products = new java.util.ArrayList<com.example.mall.model.Product>();
        for (int i = 1; i <= 20; i++) {
            var product = new com.example.mall.model.Product();
            product.id = i;
            product.category = "分类" + i % 5;
            product.name = "商品" + i;
            product.stock = i == 1 ? 0 : 1;
            products.add(product);
        }
        var first = user.recommend(products, "testPicks", 8);
        var second = user.recommend(products, "testPicks", 8);
        assertEquals(8, first.size());
        assertEquals(8, second.size());
        assertTrue(java.util.Collections.disjoint(first, second));
        assertFalse(first.contains(products.get(0)) || second.contains(products.get(0)));
        user.clear("testPicks");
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
            waitFor(R.id.suggestionTitle);
            onView(withId(R.id.emptyScroll)).check((view, error) -> {
                if (error != null) throw error;
                android.view.View intro = view.findViewById(R.id.intro);
                int distance = intro.getBottom();
                view.scrollTo(0, distance / 2);
                assertTrue(intro.getAlpha() > 0 && intro.getAlpha() < 1);
                view.scrollTo(0, distance);
                assertEquals(0f, intro.getAlpha(), .01f);
                view.scrollTo(0, 0);
                assertEquals(1f, intro.getAlpha(), .01f);
            });
            onView(withId(R.id.browse)).check(matches(withText(R.string.shopping))).perform(click());
            onView(withId(R.id.profile)).perform(click());
            onView(withId(R.id.username)).check(matches(withText(name)));
            onView(withId(R.id.settings)).perform(click());
            onView(withText(R.string.logout)).perform(click());
            waitFor(withText(R.string.login_title));
            assertTrue(RetrofitClient.session.token().isEmpty());
        }
    }

    @Test public void memberWalletAndMessages() throws Exception {
        org.junit.Assume.assumeTrue("true".equals(androidx.test.platform.app.InstrumentationRegistry
                .getArguments().getString("testCatalog")));
        var api = RetrofitClient.API;
        var input = new com.example.mall.model.Credentials("buyer" + System.nanoTime(), "demo-cart");
        assertTrue(api.register(input).execute().isSuccessful());
        var login = api.login(input).execute().body().data;
        RetrofitClient.session.save(login);
        var context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
        var intent = new android.content.Intent(context, com.example.mall.ui.profile.MemberActivity.class);
        try {
            try (var screen = ActivityScenario.launch(intent.putExtra("wallet", true))) {
                waitFor(withText("满 20.00 减 10.00"));
                preview("wallet");
                assertTrue(api.coupons().execute().body().data.stream().anyMatch(c -> "可领取".equals(c.state)));
            }
            try (var screen = ActivityScenario.launch(intent.putExtra("wallet", false))) {
                waitFor(withText("查看优惠券"));
                preview("messages");
            }
        } finally {
            RetrofitClient.session.clearIfCurrent(login.token);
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
            onView(withId(R.id.keyword)).check(matches(isDisplayed()));
            preview("category");
            onView(withId(R.id.home)).perform(click());
            waitFor(R.id.badge);
            onView(withId(R.id.keyword)).perform(click());
            waitFor(R.id.asc);
            onView(withId(R.id.keyword)).perform(closeSoftKeyboard());
            onView(withId(R.id.asc)).perform(click());
            onView(withId(R.id.desc)).perform(click());
            onView(withId(R.id.keyword)).perform(replaceText("Memo"), closeSoftKeyboard());
            onView(withId(R.id.search)).perform(click());
            waitFor(withText("Memo Pad"));
            onView(withId(R.id.add)).perform(click());
            long deadline = SystemClock.elapsedRealtime() + 5000;
            while (api.cart().execute().body().data.isEmpty() && SystemClock.elapsedRealtime() < deadline)
                SystemClock.sleep(100);
            assertEquals(1, api.cart().execute().body().data.size());
            onView(withText("Memo Pad")).perform(click());
            waitFor(allOf(withId(R.id.subtitle), withText("Notebook")));
            preview("detail");
            onView(withId(R.id.favorite)).perform(click());
            onView(withId(R.id.favorite)).check(matches(withContentDescription("取消收藏")));
            onView(withId(R.id.sku)).perform(click());
            waitFor(R.id.plus);
            preview("sku");
            onView(withId(R.id.plus)).perform(click());
            onView(withId(R.id.count)).check(matches(withText("2")));
            onView(withId(R.id.minus)).perform(click());
            onView(withId(R.id.confirm)).perform(click());
            waitFor(withText("标准款，1 件"));
            int initialStock = api.products(null, "Memo").execute().body().data.get(0).stock;
            onView(withId(R.id.buy)).perform(click());
            waitFor(withId(R.id.receiver));
            onView(withId(R.id.receiver)).perform(replaceText("Test"));
            onView(withId(R.id.phone)).perform(replaceText("13800000000"));
            onView(withId(R.id.address)).perform(scrollTo(), replaceText("Campus"), closeSoftKeyboard());
            onView(withId(R.id.submit)).perform(click());
            waitFor(R.id.number);
            exerciseOrderFlow();
            androidx.test.espresso.Espresso.pressBack();
            waitFor(allOf(withId(R.id.subtitle), withText("Notebook")));
            assertEquals(1, api.orders().execute().body().data.size());
            assertEquals(1, api.cart().execute().body().data.size());
            var product = api.products(null, "Memo").execute().body().data.get(0);
            assertEquals(initialStock - 1, product.stock);
            var context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
            var cached = new java.util.concurrent.CompletableFuture<java.util.List<com.example.mall.model.Product>>();
            com.example.mall.db.ProductCache.get(context).read(null, cached::complete);
            assertEquals(3, cached.get(5, java.util.concurrent.TimeUnit.SECONDS).size());
            androidx.test.espresso.Espresso.pressBack();
            waitFor(R.id.desc);
            preview("search-results");
            androidx.test.espresso.Espresso.pressBack();
            waitFor(R.id.profile);
            onView(withId(R.id.profile)).perform(click());
            waitFor(allOf(withId(R.id.favoriteCount), withText("1")));
            onView(withId(R.id.visits)).check(matches(withText("1"))).perform(click());
            waitFor(withText("Memo Pad"));
            preview("visits");
            androidx.test.espresso.Espresso.pressBack();
            onView(withId(R.id.favoriteCount)).perform(click());
            waitFor(withText("Memo Pad"));
            onView(withText("Memo Pad")).perform(click());
            waitFor(withContentDescription("取消收藏"));
            onView(withId(R.id.favorite)).perform(click());
            androidx.test.espresso.Espresso.pressBack();
            waitFor(withText(R.string.empty));
            preview("empty-favorites");
            androidx.test.espresso.Espresso.pressBack();
            waitFor(allOf(withId(R.id.favoriteCount), withText("0")));
            androidx.test.espresso.Espresso.pressBack();
            waitFor(R.id.profile);
            screen.onActivity(activity -> {
                activity.getOnBackPressedDispatcher().onBackPressed();
                assertTrue(activity.isFinishing());
            });
        } finally {
            RetrofitClient.session.clearIfCurrent(login.token);
        }
    }

    @Test public void offlineBanner() throws Exception {
        org.junit.Assume.assumeTrue("true".equals(androidx.test.platform.app.InstrumentationRegistry
                .getArguments().getString("offlineDevice")));
        var login = new com.example.mall.model.LoginResponse();
        login.userId = 9999;
        login.username = "offline-test";
        login.token = "local-test";
        RetrofitClient.session.save(login);
        try (var screen = ActivityScenario.launch(com.example.mall.ui.main.MainActivity.class)) {
            waitFor(withText(R.string.offline_banner));
            waitFor(R.id.retry);
            preview("offline-banner");
            onView(withId(R.id.cart)).perform(click());
            waitFor(withText("购物车暂时无法同步，联网后请重新加载"));
            preview("offline-cart");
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
            preview("unavailable");
            com.example.mall.db.ProductCache.get(context).replace(catalog);
            onView(withId(R.id.retry)).perform(click());
            waitFor(withText(R.string.cached_goods));
            preview("cached");
            onView(withId(R.id.badge)).perform(click());
            waitFor(withText(R.string.cached_detail));
            preview("cached-detail");
            onView(withId(R.id.buy)).check(matches(org.hamcrest.Matchers.not(isEnabled())));
            onView(withId(R.id.add)).check(matches(org.hamcrest.Matchers.not(isEnabled())));
            RetrofitClient.API = api;
            onView(withId(R.id.retry)).perform(click());
            waitFor(allOf(withId(R.id.subtitle), withText("Notebook")));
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
            preview("address");
            onView(withId(R.id.region)).perform(click());
            waitFor(withText("北京市"));
            onView(withText("北京市")).perform(click());
            waitFor(withText("市辖区"));
            onView(withText("市辖区")).perform(click());
            waitFor(withText("东城区"));
            onView(withText("东城区")).perform(click());
            onView(withText("确定")).perform(click());
            waitFor(withText("北京市 东城区"));
            onView(withId(R.id.receiver)).perform(replaceText("Buyer"));
            onView(withId(R.id.phone)).perform(replaceText("13800000000"));
            onView(withId(R.id.address)).perform(replaceText("Room 8"), closeSoftKeyboard());
            onView(withId(R.id.save)).check(matches(isDisplayed())).perform(click());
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
            waitFor(withText("北京市 东城区 Room 8"));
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
                onView(withId(R.id.address)).check(matches(withText("北京市 东城区 Room 8")));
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
            waitFor(withText("北京市 东城区 Room 8"));
            preview("order");
            onView(withText("Atlas")).check(matches(isDisplayed()));
            onView(withText("Pencil")).check(matches(isDisplayed()));
            var history = api.orders().execute().body().data;
            assertEquals(1, history.size());
            var order = history.get(0);
            assertEquals("21.50", order.total.toPlainString());
            assertEquals("10.00", order.discount.toPlainString());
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
            exerciseOrderFlow();
            androidx.test.espresso.Espresso.pressBack();
        } finally {
            RetrofitClient.session.clearIfCurrent(login.token);
        }
    }

    private void exerciseOrderFlow() throws Exception {
        var api = RetrofitClient.API;
        onView(withId(R.id.number)).perform(click());
        waitFor(withText("待付款"));
        preview("pending");
        onView(withId(R.id.advance)).perform(click());
        preview("payment");
        onView(withText("取消")).perform(click());
        assertEquals("待付款", api.orders().execute().body().data.get(0).status);
        waitFor(allOf(withId(R.id.advance), withText("模拟付款")));
        onView(withId(R.id.advance)).perform(click());
        onView(withText("确认")).perform(click());
        waitFor(allOf(withId(R.id.orderState), withText("待发货")));
        onView(withId(R.id.advance)).check(matches(org.hamcrest.Matchers.not(isDisplayed())));
        onView(withId(R.id.guidance)).check(matches(withText(org.hamcrest.Matchers.containsString("请等待商家发货"))));
        onView(withText("申请整单退款")).check(matches(isDisplayed()));
        var order = api.orders().execute().body().data.get(0);
        assertEquals("待发货", order.status);
        assertNull(order.shippedAt);
        preview("awaiting-dispatch");
        boolean waitForMerchant = "true".equals(androidx.test.platform.app.InstrumentationRegistry
                .getArguments().getString("waitForMerchant"));
        if (waitForMerchant) exerciseAfterDispatch(order.id);
        boolean refund = order.discount != null && order.discount.signum() > 0;
        if (refund) {
            onView(withText("申请整单退款")).perform(click());
            onView(withHint("请填写退款原因")).perform(replaceText("Refund test"));
            onView(withText("确认提交")).perform(click());
            waitFor(withText("退款审核中"));
            onView(withId(R.id.advance)).check(matches(org.hamcrest.Matchers.not(isDisplayed())));
            preview("refund");
        }
        androidx.test.espresso.Espresso.pressBack();
        waitFor(withText(refund ? "退款审核中" : waitForMerchant ? "已完成" : "待发货"));
    }

    // 发货由隔离环境的商家端执行，测试 App 只读取自己的订单。
    private void exerciseAfterDispatch(long orderId) throws Exception {
        var api = RetrofitClient.API;
        long deadline = SystemClock.elapsedRealtime() + 90000;
        while ("待发货".equals(api.order(orderId).execute().body().data.status)) {
            if (SystemClock.elapsedRealtime() >= deadline) fail("等待测试商家发货超时");
            SystemClock.sleep(500);
        }
        onView(withText("刷新")).perform(click());
        waitFor(allOf(withId(R.id.orderState), withText("待收货")));
        String[] actions = {"确认收货", "完成订单"};
        String[] states = {"待完成", "已完成"};
        for (int step = 0; step < actions.length; step++) {
            waitFor(allOf(withId(R.id.advance), withText(actions[step])));
            onView(withId(R.id.advance)).perform(click());
            onView(withText("确认")).perform(click());
            waitFor(allOf(withId(R.id.orderState), withText(states[step])));
            assertEquals(states[step], api.orders().execute().body().data.get(0).status);
        }
        onView(withId(R.id.advance)).check(matches(org.hamcrest.Matchers.not(isDisplayed())));
        onView(withText("查看模拟物流")).perform(click());
        waitFor(withText("模拟物流"));
        preview("logistics");
        onView(withText("知道了")).perform(click());
        preview("completed");
        var line = api.order(orderId).execute().body().data.items.get(0);
        onView(withText("评价 · " + line.name)).perform(click());
        onView(androidx.test.espresso.matcher.ViewMatchers.withHint("分享真实使用感受")).perform(replaceText("Very good"));
        try {
            RetrofitClient.API = new retrofit2.Retrofit.Builder().baseUrl("http://127.0.0.1:1/")
                    .addConverterFactory(retrofit2.converter.gson.GsonConverterFactory.create())
                    .build().create(com.example.mall.network.MallApiService.class);
            onView(withText("确认提交")).perform(click());
            waitFor(withText(R.string.failed));
            onView(withText("Very good")).check(matches(isDisplayed()));
            preview("review-retry");
        } finally {
            RetrofitClient.API = api;
        }
        onView(withText("重新提交")).perform(click());
        waitFor(withText("已评价 · " + line.name));
        assertTrue(api.order(orderId).execute().body().data.items.get(0).reviewed);
    }
}
