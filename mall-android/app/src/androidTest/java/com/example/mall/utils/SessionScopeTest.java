package com.example.mall.utils;

import androidx.test.platform.app.InstrumentationRegistry;
import com.example.mall.model.LoginResponse;
import org.junit.Test;
import static org.junit.Assert.*;

public class SessionScopeTest {
    @Test public void tokenOnlyVisibleAtOriginalEndpoint() {
        var context = InstrumentationRegistry.getInstrumentation().getContext();
        String endpoint = "https://example.test/a/";
        var original = new SessionManager(context, endpoint);
        var login = new LoginResponse();
        login.token = "test-only";
        login.username = "scope";
        login.userId = 77;
        original.save(login);
        try {
            assertEquals(login.token, new SessionManager(context, endpoint).token());
            var other = new SessionManager(context, "https://example.test/b/");
            assertTrue(other.token().isEmpty());
            assertEquals(0, other.userId());
            assertTrue(other.username().isEmpty());
        } finally {
            original.clearIfCurrent(login.token);
        }
    }
}
