package com.example.mall;

import com.example.mall.entity.Product;
import com.example.mall.repository.ProductRepository;
import com.example.mall.service.CarouselService;
import java.math.BigDecimal;
import java.time.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:carousel", "mall.admin-key=test-key"})
@AutoConfigureMockMvc
@Transactional
class CarouselTest {
    static final String ADMIN = "/api/admin/home/carousel", ITEMS = ADMIN + "/items";
    static final String PUBLIC = "/api/home/carousel", KEY = "Bearer test-key";
    @Autowired MockMvc api;
    @Autowired ProductRepository products;
    @Autowired CarouselService service;
    @MockitoBean Clock clock;

    @Test void publicSelectionMatchesPreview() {
        var first = product();
        var next = product();
        add(first, 2);
        add(first, 0);
        add(next, 1);
        assertEquals(service.view().preview(), service.display());
        first.stock = 0;
        products.flush();
        assertEquals(java.util.List.of(next.id), service.display().productIds());
        next.published = false;
        products.flush();
        assertEquals("AUTO", service.display().mode());
        service.toggle(false);
        assertEquals("OFF", service.display().mode());
    }

    Product product() {
        Product p = new Product();
        p.name = p.description = p.category = "测试";
        p.cover = "";
        p.stock = 1;
        p.published = true;
        p.price = p.originalPrice = BigDecimal.TEN;
        return products.save(p);
    }

    long add(Product p, int order) {
        return service.save(null, null, new com.example.mall.dto.CarouselForm(p.id, order, true, null, null));
    }

    @Test void permissionsAndValidation() throws Exception {
        for (var request : java.util.List.of(get(ADMIN), post(ITEMS), post(ITEMS+"/1"),
                patch(ADMIN), delete(ITEMS+"/1"))) {
            api.perform(request.header("Authorization", "Bearer ordinary")).andExpect(status().isUnauthorized());
        }
        api.perform(get(PUBLIC)).andExpect(header().string("Cache-Control", "no-store")).andExpect(content().json("""
                {"code":200,"message":"成功","data":{"mode":"AUTO","productIds":[]}}
                """, org.springframework.test.json.JsonCompareMode.STRICT));
        var p = product();
        for (String[] args : new String[][]{{"-1","0"}, {p.id.toString(),"-1"}}) {
            api.perform(post(ITEMS).header("Authorization",KEY).param("productId",args[0])
                    .param("sortOrder",args[1]).param("enabled","true")).andExpect(status().isBadRequest());
        }
        for (String date : new String[]{"2026-01-01T00:00:00Z","2026-01-01T00:00:00","invalid"}) {
            api.perform(post(ITEMS).header("Authorization",KEY).param("productId",p.id.toString())
                    .param("sortOrder","0").param("enabled","true").param("startsAt","2026-01-01T08:00:00+08:00")
                    .param("endsAt",date)).andExpect(status().isBadRequest());
        }
    }

    @Test void scheduleAndSwitch() throws Exception {
        Product p = product();
        api.perform(post(ITEMS).header("Authorization",KEY).param("productId",p.id.toString())
                .param("sortOrder","0").param("enabled","true").param("startsAt","2026-01-01T08:00:00+08:00")
                .param("endsAt","2026-01-01T00:00:01Z")).andExpect(status().isOk());
        long start = Instant.parse("2026-01-01T00:00:00Z").toEpochMilli();
        when(clock.millis()).thenReturn(start-1);
        assertEquals("未开始",service.view().items().get(0).status());
        when(clock.millis()).thenReturn(start);
        api.perform(get(PUBLIC)).andExpect(jsonPath("$.data.productIds[0]").value(p.id))
                .andExpect(jsonPath("$.data.mode").value("CURATED")).andExpect(jsonPath("$.data.items").doesNotExist());
        api.perform(get(ADMIN).header("Authorization",KEY)).andExpect(jsonPath("$.data.preview.productIds[0]").value(p.id));
        for (boolean enabled : new boolean[]{false,true}) {
            api.perform(patch(ADMIN).param("enabled",String.valueOf(enabled)).header("Authorization",KEY))
                    .andExpect(status().isOk());
            assertEquals(enabled ? "CURATED" : "OFF",service.view().preview().mode());
        }
        when(clock.millis()).thenReturn(start+1000);
        assertEquals("已结束",service.view().items().get(0).status());
        assertEquals("AUTO",service.view().preview().mode());
    }

    @Test void orderAndAvailability() throws Exception {
        Product a = product(), b = product(), c = product(), d = product(), e = product();
        long first = add(a,1);
        add(b,0);
        add(a,1);
        add(c,1);
        add(d,1);
        add(e,1);
        assertEquals(java.util.List.of(b.id,a.id,c.id,d.id),service.view().preview().productIds());
        api.perform(get(PUBLIC)).andExpect(content().json("""
                {"code":200,"message":"成功","data":{"mode":"CURATED","productIds":[%d,%d,%d,%d]}}
                """.formatted(b.id,a.id,c.id,d.id), org.springframework.test.json.JsonCompareMode.STRICT));
        assertEquals("商品重复",service.view().items().get(2).status());
        assertEquals("超出四张",service.view().items().get(5).status());
        a.published = false;
        b.stock = 0;
        assertEquals(java.util.List.of(c.id,d.id,e.id),service.view().preview().productIds());
        api.perform(post(ITEMS+"/"+first).param("revision","0").header("Authorization",KEY).param("productId",a.id.toString())
                .param("sortOrder","0").param("enabled","false")).andExpect(status().isOk());
        a.published = true;
        assertEquals("已停用",service.view().items().get(0).status());
        a.published = false;
        api.perform(post(ITEMS+"/"+first).header("Authorization",KEY).param("revision","0")
                .param("productId",a.id.toString()).param("sortOrder","1").param("enabled","true"))
                .andExpect(status().isConflict());
        api.perform(delete(ITEMS+"/"+first).param("revision","0").header("Authorization",KEY))
                .andExpect(status().isConflict());
        api.perform(delete(ITEMS+"/"+first).param("revision","1").header("Authorization",KEY)).andExpect(status().isOk());
        assertTrue(products.existsById(a.id));
    }
}
