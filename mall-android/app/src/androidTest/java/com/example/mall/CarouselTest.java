package com.example.mall;

import android.os.SystemClock;
import android.view.View;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.espresso.action.GeneralLocation;
import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Swipe;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.mall.model.*;
import com.example.mall.network.RetrofitClient;
import com.example.mall.ui.main.MainActivity;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.*;

public class CarouselTest {
    @org.junit.BeforeClass public static void isolatedOnly() {
        assertEquals("请使用 -PisolatedTests=true 构建独立测试包", "com.example.mall.isolated",
                androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext().getPackageName());
    }

    @Test public void matchingAndFallback() {
        Product first = new Product(), second = new Product();
        first.id = 4;
        first.stock = 1;
        second.id = 6;
        second.stock = 2;
        var catalog = Arrays.asList(first, second);
        CarouselConfig config = new CarouselConfig();
        assertSame(catalog, config.select(catalog, () -> catalog));
        config.mode = "CURATED";
        config.productIds = Arrays.asList(6L, 8L, 6L, 4L);
        assertEquals(Arrays.asList(second, first), config.select(catalog, Collections::emptyList));
        second.stock = 0;
        assertEquals(Collections.singletonList(first), config.select(catalog, Collections::emptyList));
        config.productIds = Collections.singletonList(8L);
        assertSame(catalog, config.select(catalog, () -> catalog));
        config.mode = "OFF";
        assertTrue(config.select(catalog, () -> { throw new AssertionError(); }).isEmpty());
    }

    private void waitFor(org.hamcrest.Matcher<View> target) {
        long deadline = SystemClock.elapsedRealtime() + 10000;
        do {
            try {
                onView(target).check(matches(isDisplayed()));
                return;
            } catch (androidx.test.espresso.NoMatchingViewException | AssertionError e) {
                if (SystemClock.elapsedRealtime() > deadline) throw e;
                SystemClock.sleep(100);
            }
        } while (true);
    }

    private void capture(String name) throws Exception {
        var test = InstrumentationRegistry.getInstrumentation();
        SystemClock.sleep(450);
        var image = test.getUiAutomation().takeScreenshot();
        try (var stream = test.getTargetContext().openFileOutput(name + ".png", 0)) {
            android.graphics.Bitmap.createScaledBitmap(image, 405, 405 * image.getHeight() / image.getWidth(), true)
                    .compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream);
        } finally {
            image.recycle();
        }
    }

    @Test public void isolatedCatalog() throws Exception {
        var args = InstrumentationRegistry.getArguments();
        org.junit.Assume.assumeTrue("true".equals(args.getString("testCatalog")));
        var api = RetrofitClient.API;
        var user = new Credentials("home" + System.nanoTime(), "local-test");
        assertTrue(api.register(user).execute().isSuccessful());
        var login = api.login(user).execute().body().data;
        RetrofitClient.session.save(login);
        try (var screen = ActivityScenario.launch(MainActivity.class)) {
            for (int round = 0; round < 2; round++) {
                if (round == 1) {
                    if (!"true".equals(args.getString("reorder"))) break;
                    long end = SystemClock.elapsedRealtime() + 30000;
                    while (api.carousel().execute().body().data.productIds.get(0).equals(previous)
                            && SystemClock.elapsedRealtime() < end) SystemClock.sleep(300);
                    assertNotEquals(previous, api.carousel().execute().body().data.productIds.get(0));
                    onView(withId(R.id.products)).perform(swipeDown());
                }
                var config = api.carousel().execute().body().data;
                var catalog = api.products(null, null).execute().body().data;
                if (catalog.isEmpty()) {
                    waitFor(withText(R.string.empty));
                    capture("empty-home");
                    return;
                }
                var picks = config.select(catalog, Collections::emptyList);
                assertFalse(picks.isEmpty());
                Product first = picks.get(0);
                previous = first.id;
                var title = allOf(withId(R.id.name), withText(first.name), isDescendantOfA(withId(R.id.pager)), isDisplayed());
                waitFor(title);
                waitFor(allOf(withId(R.id.price), withText("¥" + first.price.toPlainString() + "  ›"), isDisplayed()));
                if (picks.size() > 1) {
                    waitFor(withId(R.id.dots));
                    onView(withId(R.id.dots)).check(matches(hasChildCount(picks.size())));
                }
                if (picks.size() == 1) onView(withId(R.id.dots)).check(matches(hasChildCount(0)));
                capture("home-" + round);
                onView(title).perform(click());
                waitFor(allOf(withId(R.id.name), withText(first.name), isDisplayed()));
                waitFor(withId(R.id.buy));
                androidx.test.espresso.Espresso.pressBack();
                waitFor(withId(R.id.carouselHeader));
                if (round == 0 && picks.size() > 1 && !"true".equals(args.getString("reorder"))) {
                    onView(withId(R.id.pager)).perform(swipeLeft());
                    waitFor(allOf(withId(R.id.name), withText(picks.get(1).name),
                            isDescendantOfA(withId(R.id.pager)), isDisplayed()));
                    capture("home-next");
                    if (android.animation.ValueAnimator.areAnimatorsEnabled() && picks.size() == 2) {
                        waitFor(title);
                    }
                    var up = new GeneralSwipeAction(Swipe.FAST, GeneralLocation.CENTER,
                            GeneralLocation.TOP_CENTER, Press.FINGER);
                    onView(withId(R.id.products)).perform(up);
                    capture("home-scroll");
                    onView(withId(R.id.products)).perform(up, up);
                    screen.onActivity(activity -> {
                        RecyclerView list = activity.findViewById(R.id.products);
                        assertFalse(list.canScrollVertically(1));
                        View last = list.findViewHolderForAdapterPosition(list.getAdapter().getItemCount() - 1).itemView;
                        int[] nav = new int[2], item = new int[2];
                        activity.findViewById(R.id.navigation).getLocationOnScreen(nav);
                        last.getLocationOnScreen(item);
                        assertTrue(item[1] + last.getHeight() <= nav[1]);
                    });
                    capture("home-bottom");
                }
            }
        } finally {
            RetrofitClient.session.clearIfCurrent(login.token);
        }
    }
    private Long previous;

    private void awaitRound(okhttp3.OkHttpClient client, AtomicInteger calls, AtomicInteger products,
                            int round, int blocked) {
        long end = SystemClock.elapsedRealtime() + 10000;
        var dispatcher = client.dispatcher();
        while (calls.get() < round || products.get() < round || dispatcher.queuedCallsCount() != 0
                || dispatcher.runningCallsCount() != blocked) {
            if (SystemClock.elapsedRealtime() >= end) fail("请求未完成，轮次 " + round);
            SystemClock.sleep(25);
        }
        // OkHttp 结束前 Retrofit 已投递回调，等待主线程完成视图更新。
        var applied = new CountDownLatch(1);
        new android.os.Handler(android.os.Looper.getMainLooper()).post(applied::countDown);
        try {
            assertTrue("主线程未处理响应", applied.await(5, TimeUnit.SECONDS));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
        assertEquals(round, calls.get());
        assertEquals(round, products.get());
    }

    @Test public void lateResponseAndOffSurviveRefresh() throws Exception {
        var original = RetrofitClient.API;
        var login = new LoginResponse();
        login.userId = 9997;
        login.username = "carousel-test";
        login.token = "isolated-test";
        RetrofitClient.session.save(login);
        var calls = new AtomicInteger();
        var products = new AtomicInteger();
        var fresh = new CountDownLatch(1);
        var delayed = new CountDownLatch(1);
        var history = new com.example.mall.ui.shared.Interests(InstrumentationRegistry.getInstrumentation().getTargetContext());
        history.clear("homePick");
        var release = new CountDownLatch(1);
        var client = new okhttp3.OkHttpClient.Builder().addInterceptor(chain -> {
            String path = chain.request().url().encodedPath();
            String data = "[]";
            int code = 200;
            if (path.endsWith("/products")) data = """
                    [{"id":1,"name":"样本","price":12,"category":"测试","stock":1,"description":""}]
                    """;
            if (path.endsWith("/products") && products.incrementAndGet() == 4) {
                try {
                    if (!fresh.await(30, TimeUnit.SECONDS)) throw new java.io.IOException("目录等待超时");
                } catch (InterruptedException e) { throw new java.io.IOException(e); }
                data = data.replace("\"id\":1", "\"id\":2").replace("样本", "新商品");
            }
            if (path.endsWith("/products") && products.get() >= 5) {
                data = """
                        [{"id":1,"name":"样本","price":12,"category":"测试","stock":1},
                         {"id":2,"name":"第二张","price":15,"category":"测试","stock":1}]
                        """;
            }
            if (path.endsWith("/products") && products.get() == 9) {
                data = """
                        [{"id":2,"name":"已售罄","price":15,"category":"测试","stock":0}]
                        """;
            }
            if (path.endsWith("/carousel")) {
                int call = calls.incrementAndGet();
                if (call == 1) {
                    try { if (!release.await(45, TimeUnit.SECONDS)) throw new java.io.IOException("配置等待超时"); }
                    catch (InterruptedException e) { throw new java.io.IOException(e); }
                }
                if (call == 9) {
                    try {
                        if (!delayed.await(30, TimeUnit.SECONDS)) throw new java.io.IOException("等待失效商品超时");
                    } catch (InterruptedException e) { throw new java.io.IOException(e); }
                }
                if (call == 3) code = 404;
                data = call == 1 || call == 4 ? "{\"mode\":\"AUTO\"}" : "{\"mode\":\"OFF\"}";
                if (call >= 5) data = "{\"mode\":\"CURATED\",\"productIds\":[1,2]}";
                if (call == 8) data = data.replace("[1,2]", "[2,1]");
            }
            return new okhttp3.Response.Builder().request(chain.request()).protocol(okhttp3.Protocol.HTTP_1_1)
                    .code(code).message("test").body(okhttp3.ResponseBody.create(okhttp3.MediaType.get("application/json"),
                            "{\"code\":" + code + ",\"data\":" + data + "}")).build();
        }).build();
        RetrofitClient.API = new retrofit2.Retrofit.Builder().baseUrl("http://127.0.0.1/")
                .client(client).addConverterFactory(retrofit2.converter.gson.GsonConverterFactory.create())
                .build().create(com.example.mall.network.MallApiService.class);
        try (var screen = ActivityScenario.launch(MainActivity.class)) {
            waitFor(allOf(withId(R.id.name), withText("样本")));
            onView(withId(R.id.carouselHeader)).check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist());
            onView(withText("测试")).perform(click());
            onView(withId(R.id.carouselHeader)).check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist());
            onView(withText(R.string.all)).perform(click());
            waitFor(allOf(withId(R.id.name), withText("样本")));
            onView(withId(R.id.carouselHeader)).check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist());
            for (int round = 2; round <= 3; round++) {
                onView(withId(R.id.products)).perform(swipeDown());
                awaitRound(client, calls, products, round, round == 2 ? 1 : 0);
                if (round == 2) {
                    onView(withId(R.id.carouselHeader)).check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist());
                    release.countDown();
                    awaitRound(client, calls, products, round, 0);
                }
                screen.onActivity(activity -> {
                    RecyclerView list = activity.findViewById(R.id.products);
                    assertEquals(1, list.getAdapter().getItemCount());
                    assertEquals(0, list.getAdapter().getItemViewType(0));
                });
            }
            onView(withId(R.id.products)).perform(swipeDown());
            awaitRound(client, calls, products, 4, 1);
            onView(withText("测试")).perform(click());
            onView(withText(R.string.all)).perform(click());
            assertEquals(1, client.dispatcher().runningCallsCount());
            assertTrue(history.list("homePick").isEmpty());
            fresh.countDown();
            waitFor(withId(R.id.carouselHeader));
            assertEquals(Collections.singletonList("2"), history.list("homePick"));

            onView(withId(R.id.products)).perform(swipeDown());
            waitFor(allOf(withId(R.id.dots), hasChildCount(2)));
            onView(withId(R.id.pager)).perform(swipeLeft());
            var second = allOf(withId(R.id.name), withText("第二张"),
                    isDescendantOfA(withId(R.id.pager)), isDisplayed());
            waitFor(second);
            screen.moveToState(androidx.lifecycle.Lifecycle.State.STARTED);
            screen.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED);
            awaitRound(client, calls, products, 6, 0);
            onView(second).check(matches(isDisplayed()));
            screen.recreate();
            awaitRound(client, calls, products, 7, 0);
            waitFor(second);
            onView(withId(R.id.products)).perform(swipeDown());
            awaitRound(client, calls, products, 8, 0);
            screen.onActivity(activity -> {
                androidx.viewpager2.widget.ViewPager2 pager = activity.findViewById(R.id.pager);
                assertEquals(0, pager.getCurrentItem());
            });
            waitFor(second);
            onView(withId(R.id.products)).perform(swipeDown());
            awaitRound(client, calls, products, 9, 1);
            waitFor(allOf(withId(R.id.name), withText("已售罄")));
            onView(withId(R.id.carouselHeader)).check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist());
            delayed.countDown();
            awaitRound(client, calls, products, 9, 0);
            onView(withId(R.id.carouselHeader)).check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist());
        } finally {
            delayed.countDown();
            fresh.countDown();
            release.countDown();
            RetrofitClient.API = original;
            RetrofitClient.session.clearIfCurrent(login.token);
        }
    }
}
