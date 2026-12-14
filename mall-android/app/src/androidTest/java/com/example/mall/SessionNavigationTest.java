package com.example.mall;

import android.os.SystemClock;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.example.mall.network.RetrofitClient;
import com.example.mall.ui.LoginActivity;
import org.junit.Test;
import org.junit.runner.RunWith;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class SessionNavigationTest {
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
        var expired = new com.example.mall.model.ShopModels.Login();
        expired.userId = 123;
        expired.username = "expired";
        expired.token = "expired-session";
        RetrofitClient.session.save(expired);
        var context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals(expired.token, new com.example.mall.utils.SessionManager(context).token());
        try (var screen = ActivityScenario.launch(com.example.mall.ui.MainActivity.class)) {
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
}
