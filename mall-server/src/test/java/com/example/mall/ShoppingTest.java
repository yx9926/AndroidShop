package com.example.mall;

import com.example.mall.entity.Product;
import com.example.mall.repository.ProductRepository;
import com.example.mall.security.TokenManager;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.address=127.0.0.1", "spring.datasource.url=jdbc:h2:mem:shopping", "mall.seed=false", "mall.admin-key=test-ship"})
@AutoConfigureMockMvc
class ShoppingTest {
    @LocalServerPort int port;
    @Autowired MockMvc api;
    @Autowired com.example.mall.repository.LoginSessionRepository sessions;
    @Autowired TokenManager tokens;
    @Autowired ObjectMapper json;
    @Autowired ProductRepository products;
    static final String CART = "/api/cart";
    static final String ORDERS = "/api/orders";

    private JsonNode call(MockHttpServletRequestBuilder req, String auth, Object body, int code) throws Exception {
        if (auth != null) req.header("Authorization", auth);
        if (body != null) req.contentType("application/json").content(json.writeValueAsBytes(body));
        byte[] bytes = api.perform(req).andExpect(status().is(code)).andExpect(jsonPath("$.code").value(code))
                .andReturn().getResponse().getContentAsByteArray();
        return json.readTree(bytes).path("data");
    }

    private String user(String name) throws Exception {
        var input = Map.of("username", name, "password", "pass123");
        call(post("/api/auth/register"), null, input, 200);
        return "Bearer " + call(post("/api/auth/login"), null, input, 200).get("token").asText();
    }

    private Product product(int stock) {
        Product p = new Product();
        p.name = "白茶";
        p.price = p.originalPrice = new BigDecimal("12.55");
        p.cover = "";
        p.description = "";
        p.category = "茶";
        p.stock = stock;
        p.published = true;
        return products.save(p);
    }

    private long add(String token, Product product) throws Exception {
        return call(post(CART + "/add"), token, Map.of("productId", product.id, "quantity", 1), 200)
                .get("id").asLong();
    }

    private Map<String, Object> order(String requestId, Long product, Long... ids) {
        Map<String, Object> data = new HashMap<>();
        data.put("receiver", "张三");
        data.put("address", "校园服务站");
        data.put("phone", "13800000000");
        data.put("requestId", requestId);
        data.put("expectedTotal", "12.55");
        if (product == null) {
            data.put("cartItemIds", ids);
            var prices = new HashMap<Long, String>();
            for (Long id : ids) prices.put(id, "12.55");
            data.put("expectedPrices", prices);
        }
        else {
            data.put("productId", product);
            data.put("quantity", 1);
        }
        return data;
    }

    @Autowired com.example.mall.repository.OrderRepository orderRepo;
    @Autowired com.example.mall.service.OrderExpiry expiry;

    private JsonNode editStock(long id, int expected, int stock, int status) throws Exception {
        return call(post("/api/admin/products/" + id).param("name", "新名称").param("category", "茶")
                .param("price", "13.00").param("published", "true")
                .param("expectedStock", String.valueOf(expected)).param("stock", String.valueOf(stock)),
                "Bearer test-ship", null, status);
    }

    @Test void replenishBeforeRelease() throws Exception {
        String owner = user("补货边界");
        for (String action : List.of("cancel", "expire", "refund")) {
            var item = product(10);
            long id = call(post(ORDERS + "/create"), owner, order(action, item.id), 200).get("id").asLong();
            String path = ORDERS + "/" + id;
            if (action.equals("refund")) call(post(path + "/pay"), owner, null, 200);
            editStock(item.id, 9, 100_000_000, 400);
            assertEquals(9, products.findById(item.id).orElseThrow().stock);
            editStock(item.id, 9, 99_999_999, 200);
            switch (action) {
                case "cancel" -> call(post(path + "/cancel"), owner, null, 200);
                case "expire" -> {
                    var record = orderRepo.findById(id).orElseThrow();
                    record.createdAt = java.time.LocalDateTime.now().minusMinutes(31);
                    orderRepo.save(record);
                    expiry.run();
                }
                case "refund" -> {
                    call(post(path + "/refund?reason=test"), owner, null, 200);
                    call(post("/api/admin/orders/" + id + "/refund?approve=true"), "Bearer test-ship", null, 200);
                }
            }
            assertEquals(100_000_000, products.findById(item.id).orElseThrow().stock);
            editStock(item.id, 100_000_000, 100_000_000, 200);
        }
    }

    @Test void aggregateReservationsAndRaceReplenishment() throws Exception {
        String owner = user("累计预留");
        var item = product(10);
        long first = call(post(ORDERS + "/create"), owner, order("reserve1", item.id), 200).get("id").asLong();
        long second = call(post(ORDERS + "/create"), owner, order("reserve2", item.id), 200).get("id").asLong();
        String capacity = "/api/admin/products/" + item.id + "/capacity";
        call(get(capacity), owner, null, 401);
        assertEquals(99_999_998, call(get(capacity), "Bearer test-ship", null, 200).asLong());
        editStock(item.id, 8, 99_999_999, 400);
        var start = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var cancel = pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return call(post(ORDERS + "/" + first + "/cancel"), owner, null, 200);
            });
            var supply = pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return api.perform(post("/api/admin/products/" + item.id).header("Authorization","Bearer test-ship")
                        .param("name","茶").param("category","茶").param("price","12.55").param("published","true")
                        .param("expectedStock","8").param("stock","99999998")).andReturn().getResponse().getStatus();
            });
            cancel.get(15, TimeUnit.SECONDS);
            int status = supply.get(15, TimeUnit.SECONDS);
            assertTrue(status == 200 || status == 409);
            assertEquals(status == 200 ? 99_999_999 : 9, products.findById(item.id).orElseThrow().stock);
            assertEquals(99_999_999, call(get(capacity), "Bearer test-ship", null, 200).asLong());
            if (status == 409) editStock(item.id, 9, 99_999_999, 200);
            call(post(ORDERS + "/" + second + "/cancel"), owner, null, 200);
            assertEquals(100_000_000, products.findById(item.id).orElseThrow().stock);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test void maintainLegacyStock() throws Exception {
        var item = product(100_000_002);
        var result = editStock(item.id, item.stock, item.stock, 200);
        assertEquals("新名称", result.get("name").asText());
        assertEquals(13, result.get("price").asInt());
        editStock(item.id, item.stock, item.stock + 1, 400);
        editStock(item.id, item.stock, 100_000_001, 200);
        editStock(item.id, 100_000_001, 100_000_000, 200);
    }

    @Test void cancellationAndExpiry() throws Exception {
        var owner = user("超时用户");
        var item = product(100_000_000);
        for (String action : List.of("cancel", "expire", "pay")) {
            var input = order(action, item.id);
            long id = call(post(ORDERS + "/create"), owner, input, 200).get("id").asLong();
            String path = ORDERS + "/" + id;
            if (!action.equals("cancel")) {
                var record = orderRepo.findById(id).orElseThrow();
                record.createdAt = java.time.LocalDateTime.now().minusMinutes(31);
                orderRepo.save(record);
            }
            if (action.equals("expire")) expiry.run();
            else call(post(path + "/" + action), owner, null, 200);
            assertEquals("已取消", call(get(path), owner, null, 200).path("status").asText());
            call(post(path + "/pay"), owner, null, 409);
            call(post(path + "/cancel"), owner, null, 409);
            assertEquals(100_000_000, products.findById(item.id).orElseThrow().stock);
        }
    }

    @Test void refundAuditBehindHttpsProxy() throws Exception {
        String owner = user("代理退款买家");
        var item = product(5);
        long id = call(post(ORDERS + "/create"), owner, order("https-refund", item.id), 200).get("id").asLong();
        String path = ORDERS + "/" + id;
        call(post(path + "/pay"), owner, null, 200);
        call(post(path + "/refund?reason=test"), owner, null, 200);

        // 浏览器访问 HTTPS 管理页，Nginx 转发到本机 HTTP。MockMvc 不经过 Tomcat 的代理处理。
        var client = HttpClient.newHttpClient();
        String audit = "http://127.0.0.1:" + port + "/api/admin/orders/" + id + "/refund?approve=";
        var request = HttpRequest.newBuilder(URI.create(audit + "false")).timeout(Duration.ofSeconds(5))
                .POST(HttpRequest.BodyPublishers.noBody())
                .header("X-Forwarded-Proto", "https").header("X-Forwarded-For", "192.0.2.1")
                .header("Authorization", "Bearer test-ship").header("Origin", "https://unrelated.invalid");
        var response = HttpResponse.BodyHandlers.ofString();
        assertEquals(403, client.send(request.build(), response).statusCode());
        var forged = request.copy().header("X-Forwarded-Host", "unrelated.invalid").build();
        assertEquals(403, client.send(forged, response).statusCode());
        request.setHeader("Origin", "https://127.0.0.1").setHeader("Authorization", owner);
        assertEquals(401, client.send(request.build(), response).statusCode());
        assertEquals("退款审核中", call(get(path), owner, null, 200).path("status").asText());

        request.setHeader("Authorization", "Bearer test-ship");
        assertEquals(200, client.send(request.build(), response).statusCode());
        assertEquals("待发货", call(get(path), owner, null, 200).path("status").asText());
        assertEquals(4, products.findById(item.id).orElseThrow().stock);
        call(post(path + "/refund?reason=again"), owner, null, 200);
        request.uri(URI.create(audit + "true"));
        assertEquals(200, client.send(request.build(), response).statusCode());
        assertEquals("已退款", call(get(path), owner, null, 200).path("status").asText());
        assertEquals(409, client.send(request.build(), response).statusCode());
        assertEquals(5, products.findById(item.id).orElseThrow().stock);
    }

    @Test void couponsRefundAndReview() throws Exception {
        String owner = user("售后买家"), other = user("售后旁观者"), admin = "Bearer test-ship";
        var item = product(100_000_000);
        String coupons = "/api/member/coupons";
        call(get(coupons), null, null, 401);
        var offer = call(post("/api/admin/coupons?threshold=10&amount=2&days=7"), admin, null, 200);
        String claim = coupons + "/" + offer.get("id").asLong();
        var wallet = call(post(claim), owner, null, 200);
        call(post(claim), owner, null, 400);
        long coupon = 0;
        for (var c : wallet) if (c.path("offerId").equals(offer.get("id"))) coupon = c.get("id").asLong();
        assertTrue(coupon > 0);
        var input = order("coupon-order", item.id);
        input.put("couponId", coupon);
        input.put("expectedTotal", "10.55");
        call(post(ORDERS + "/create"), other, input, 400);
        var result = call(post(ORDERS + "/create"), owner, input, 200);
        assertEquals("10.55", result.path("total").asText());
        String path = ORDERS + "/" + result.path("id").asLong();
        input.put("requestId", "coupon-reuse");
        call(post(ORDERS + "/create"), owner, input, 400);
        String review = path + "/reviews?productId=" + item.id + "&rating=5&content=great";
        call(post(review), owner, null, 400);
        call(post(path + "/pay"), owner, null, 200);
        call(post(path + "/refund?reason=test"), other, null, 404);
        call(post(path + "/refund?reason=test"), owner, null, 200);
        String adminPath = "/api/admin/orders/" + result.path("id").asLong();
        call(post(adminPath + "/ship"), admin, null, 409);
        String audit = adminPath + "/refund?approve=";
        call(post(audit + "true"), owner, null, 401);
        call(post(audit + "false"), owner, null, 401);
        call(post(audit + "false"), admin, null, 200);
        call(post(adminPath + "/ship"), admin, null, 200);
        call(post(path + "/receive"), owner, null, 200);
        call(post(path + "/complete"), owner, null, 200);
        call(post(review), other, null, 404);
        call(post(review), owner, null, 200);
        call(post(review), owner, null, 400);
        assertEquals(1, call(get("/api/products/" + item.id + "/reviews"), null, null, 200).size());
        call(post(path + "/refund?reason=test"), owner, null, 200);
        call(post(audit + "true"), admin, null, 200);
        call(post(audit + "true"), admin, null, 409);
        assertEquals(100_000_000, products.findById(item.id).orElseThrow().stock);
        call(post(ORDERS + "/create"), owner, input, 200);
        assertTrue(call(get("/api/member/messages"), owner, null, 200).size() >= 8);
        call(post("/api/member/messages/read"), owner, null, 200);
        assertTrue(call(get("/api/member/messages"), owner, null, 200).get(0).get("seen").asBoolean());
    }

    @Test
    void buyerCannotManageStore() throws Exception {
        String buyer = user("普通买家");
        var item = product(3);
        call(get("/api/admin/orders"), buyer, null, 401);
        call(post("/api/admin/coupons?threshold=10&amount=2&days=7"), buyer, null, 401);
        call(patch("/api/admin/products/" + item.id + "/publication?published=false"), buyer, null, 401);
        call(patch("/api/admin/home/carousel?enabled=false"), buyer, null, 401);
    }

    @Test
    void onlyAdminCanShipPaidOrders() throws Exception {
        String owner = user("流程买家"), other = user("其他买家"), admin = "Bearer test-ship";
        Product item = product(3);
        var input = order("flow", item.id);
        var created = call(post(ORDERS + "/create"), owner, input, 200);
        assertEquals("待付款", created.path("status").asText());
        String path = ORDERS + "/" + created.path("id").asLong();
        String adminPath = "/api/admin/orders/" + created.path("id").asLong();
        call(post(path + "/pay"), other, null, 404);
        call(post(path + "/receive"), owner, null, 409);
        call(post(adminPath + "/ship"), admin, null, 409);
        assertEquals("待发货", call(post(path + "/pay"), owner, null, 200).path("status").asText());
        call(post(path + "/pay"), owner, null, 409);
        call(post(path + "/ship"), owner, null, 404);
        call(post(adminPath + "/ship"), owner, null, 401);
        call(post(adminPath + "/ship"), null, null, 401);
        call(post(path + "/receive"), owner, null, 409);
        call(post(path + "/complete"), owner, null, 409);
        var waiting = call(get(path), owner, null, 200);
        assertEquals("待发货", waiting.path("status").asText());
        assertFalse(waiting.hasNonNull("shippedAt"));

        call(get("/api/admin/orders"), admin, null, 200);
        var shipped = call(post(adminPath + "/ship"), admin, null, 200);
        assertEquals("待收货", shipped.path("status").asText());
        call(post(adminPath + "/ship"), admin, null, 409);
        call(post(path + "/receive"), other, null, 404);
        call(post(path + "/complete"), owner, null, 409);
        assertEquals("待完成", call(post(path + "/receive"), owner, null, 200).path("status").asText());
        call(post(path + "/complete"), owner, null, 200);
        call(post(path + "/complete"), owner, null, 409);
        var result = call(get(path), owner, null, 200);
        assertEquals("已完成", result.path("status").asText());
        for (String field : List.of("paidAt", "shippedAt", "receivedAt", "completedAt"))
            assertTrue(result.hasNonNull(field));
        assertEquals("已完成", call(post(ORDERS + "/create"), owner, input, 200).path("status").asText());
        assertEquals(2, products.findById(item.id).orElseThrow().stock);
    }

    @Test
    void offsettingPriceChanges() throws Exception {
        String token = user("核价买家");
        Product a = product(2), b = product(2);
        long first = add(token, a), second = add(token, b);
        var input = order("offset", null, first, second);
        input.put("expectedTotal", "25.10");
        input.put("expectedPrices", Map.of(first, "11.55", second, "13.55"));
        call(post(ORDERS + "/create"), token, input, 409);
        assertEquals(2, products.findById(a.id).orElseThrow().stock);
        assertEquals(2, call(get(CART), token, null, 200).size());
    }

    @Test
    void authentication() throws Exception {
        call(get(CART), null, null, 401);
        call(get(ORDERS), "Bearer invalid", null, 401);
        String auth = user("用户甲");
        var wrong = Map.of("username", "用户甲", "password", "wrongpwd");
        call(post("/api/auth/register"), null, wrong, 409);
        call(post("/api/auth/login"), null, wrong, 401);
        call(post("/api/auth/logout"), auth, null, 200);
        call(get(CART), auth, null, 401);
        TokenManager expired = new TokenManager(sessions, 0);
        assertNull(expired.resolve(expired.issue(1)));
        var another = new TokenManager(sessions, 86400);
        String issued = tokens.issue(123L);
        assertEquals(123L, another.resolve(issued));
        another.revoke(issued);
        assertNull(tokens.resolve(issued));
    }

    @Test
    void cartAndHistory() throws Exception {
        String a = user("买家甲"), b = user("买家乙");
        Product p = product(8);
        long first = add(a, p), second = add(a, product(3));
        assertEquals(first, add(a, p));
        JsonNode cart = call(get(CART), a, null, 200);
        assertEquals(2, cart.size());
        assertEquals(2, cart.get(1).get("quantity").asInt());
        call(put(CART + "/" + first), b, Map.of("quantity", 2), 404);
        call(delete(CART + "/" + first), b, null, 404);
        call(put(CART + "/" + first), a, Map.of("quantity", 1.5), 400);
        call(put(CART + "/" + first), a, Map.of("quantity", 3), 200);
        call(put(CART + "/" + second), a, Map.of("checked", false), 200);
        call(post(ORDERS + "/create"), a, order("unchecked", null, second), 400);
        var buy = order("cart1", null, first);
        call(post(ORDERS + "/create"), b, buy, 400);
        var missing = order("missing", p.id);
        missing.remove("expectedTotal");
        call(post(ORDERS + "/create"), a, missing, 400);
        var stale = new HashMap<>(buy);
        stale.put("expectedTotal", "30.00");
        call(post(ORDERS + "/create"), a, stale, 409);
        assertEquals(8, products.findById(p.id).orElseThrow().stock);
        buy.put("expectedTotal", "37.65");
        JsonNode created = call(post(ORDERS + "/create"), a, buy, 200);
        assertEquals(37.65, created.get("total").asDouble());
        assertEquals(created.get("id"), call(post(ORDERS + "/create"), a, buy, 200).get("id"));
        call(post(ORDERS + "/create"), a, order("cart1", p.id), 409);
        assertEquals(5, products.findById(p.id).orElseThrow().stock);
        String detail = ORDERS + "/" + created.get("id");
        call(get(detail), b, null, 404);
        assertTrue(call(get(ORDERS), b, null, 200).isEmpty());
        JsonNode direct = call(post(ORDERS + "/create"), a, order("direct1", p.id), 200);
        assertEquals(direct.get("id"), call(get(ORDERS), a, null, 200).get(0).get("id"));
        JsonNode left = call(get(CART), a, null, 200);
        assertEquals(1, left.size());
        assertEquals(second, left.get(0).get("id").asLong());
        call(delete(CART + "/" + second), a, null, 200);
        assertTrue(call(get(CART), a, null, 200).isEmpty());
        Product current = products.findById(p.id).orElseThrow();
        current.price = BigDecimal.ONE;
        current.published = false;
        products.save(current);
        JsonNode snapshot = call(get(detail), a, null, 200);
        assertEquals(created.get("id"), snapshot.get("id"));
        assertEquals(12.55, snapshot.get("items").get(0).get("price").asDouble());
        call(post(ORDERS + "/create"), a, order("hidden", p.id), 400);
    }

    @Test
    void shortageRollsBackWholeCart() throws Exception {
        String auth = user("回滚测试");
        Product p = product(2), q = product(1);
        long first = add(auth, p), second = add(auth, q);
        q.stock = 0;
        products.save(q);
        call(post(ORDERS + "/create"), auth, order("multi", null, second, first), 400);
        Product unchanged = products.findById(p.id).orElseThrow();
        assertEquals(2, unchanged.stock);
        assertEquals(0, unchanged.sales);
        assertEquals(2, call(get(CART), auth, null, 200).size());
        assertTrue(call(get(ORDERS), auth, null, 200).isEmpty());
    }

    @Test
    void competingForLastUnit() throws Exception {
        Product p = product(1);
        String a = user("并发甲"), b = user("并发乙");
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CyclicBarrier start = new CyclicBarrier(2);
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (String auth : List.of(a, b)) {
                results.add(pool.submit(() -> {
                    start.await(5, TimeUnit.SECONDS);
                    return api.perform(post(ORDERS + "/create").header("Authorization", auth)
                            .contentType("application/json").content(json.writeValueAsBytes(order("last", p.id))))
                            .andReturn().getResponse().getStatus();
                }));
            }
            List<Integer> codes = new ArrayList<>();
            for (var f : results) codes.add(f.get(10, TimeUnit.SECONDS));
            Collections.sort(codes);
            assertEquals(List.of(200, 400), codes);
            Product current = products.findById(p.id).orElseThrow();
            assertEquals(0, current.stock);
            assertEquals(1, current.sales);
        } finally {
            pool.shutdownNow();
        }
    }
}
