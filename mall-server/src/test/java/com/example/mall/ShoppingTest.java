package com.example.mall;

import com.example.mall.entity.Product;
import com.example.mall.repository.ProductRepository;
import com.example.mall.security.TokenManager;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:shopping", "mall.seed=false"})
@AutoConfigureMockMvc
class ShoppingTest {
    @Autowired MockMvc api;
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
        if (product == null) data.put("cartItemIds", ids);
        else {
            data.put("productId", product);
            data.put("quantity", 1);
        }
        return data;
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
        TokenManager expired = new TokenManager(0);
        assertNull(expired.resolve(expired.issue(1)));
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
