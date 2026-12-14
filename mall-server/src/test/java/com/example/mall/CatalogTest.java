package com.example.mall;

import com.example.mall.bootstrap.DataInitializer;
import com.example.mall.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:catalog", "mall.admin-key=test-key"})
@AutoConfigureMockMvc
class CatalogTest {
    static final String ADMIN = "/api/admin/products";
    static final String KEY = "Bearer test-key";
    @Autowired MockMvc api;
    @Autowired ObjectMapper json;

    private MockHttpServletRequestBuilder form(String path, String price, byte[] image) {
        return multipart(path).file(new MockMultipartFile("image", image))
                .header("Authorization", KEY).param("name", "茉莉花茶").param("category", "茶饮")
                .param("price", price).param("stock", "8").param("published", "true");
    }

    @Test
    void lifecycle() throws Exception {
        api.perform(get("/api/products")).andExpect(jsonPath("$.data").isEmpty());
        api.perform(get(ADMIN)).andExpect(status().isUnauthorized());
        api.perform(form(ADMIN, "-1", null)).andExpect(status().isBadRequest());
        api.perform(form(ADMIN, "23", new byte[]{1})).andExpect(status().isBadRequest());
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", out);
        var result = api.perform(form(ADMIN, "23.50", out.toByteArray())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        var product = json.readTree(result).get("data");
        String id = product.get("id").asText();
        String cover = product.get("cover").asText();
        api.perform(get(cover)).andExpect(content().bytes(out.toByteArray()));
        api.perform(get("/api/products").param("category","茶饮").param("keyword","花茶"))
                .andExpect(jsonPath("$.data.length()").value(1));
        api.perform(form(ADMIN + "/" + id, "19.99", null))
                .andExpect(jsonPath("$.data.cover").value(cover));
        api.perform(get("/api/products/" + id)).andExpect(jsonPath("$.data.price").value(19.99));
        api.perform(form(ADMIN + "/" + id, "19.99", out.toByteArray())).andExpect(status().isOk());
        api.perform(get(cover)).andExpect(status().isNotFound());
        api.perform(patch(ADMIN + "/" + id + "/publication").header("Authorization", KEY)
                .param("published", "false")).andExpect(status().isOk());
        api.perform(get("/api/products/" + id)).andExpect(status().isNotFound());
        api.perform(get("/api/products")).andExpect(jsonPath("$.data").isEmpty());
        api.perform(get(ADMIN).header("Authorization", KEY)).andExpect(jsonPath("$.data.length()").value(1));
    }
}
