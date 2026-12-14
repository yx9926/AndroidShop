package com.example.mall;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:catalog", "mall.seed=true"})
@AutoConfigureMockMvc
class CatalogTest {
    @Autowired MockMvc api;
    @Autowired DataInitializer seed;
    @Autowired UserRepository users;

    @Test
    void catalog() throws Exception {
        seed.run();
        assertEquals(1, users.count());
        api.perform(get("/api/products")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(16));
        api.perform(get("/api/products").param("category","数码").param("keyword","耳机"))
                .andExpect(jsonPath("$.data.length()").value(1));
        api.perform(get("/api/products/1")).andExpect(jsonPath("$.data.name").value("无线蓝牙耳机"));
        api.perform(get("/api/products/999")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
    }
}
