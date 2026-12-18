package com.example.mall;

import com.example.mall.service.OssCovers;
import com.example.mall.entity.ProductImage;
import com.example.mall.repository.ProductImageRepository;
import com.aliyun.oss.OSS;
import com.aliyun.oss.model.*;
import java.io.*;
import org.springframework.test.util.ReflectionTestUtils;
import static org.mockito.Mockito.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.awt.image.BufferedImage;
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
    @Autowired OssCovers covers;
    @Autowired com.example.mall.repository.OrderItemRepository orderItems;

    @Test
    void missingConfiguration() {
        var storage = new OssCovers("", "");
        var error = org.junit.jupiter.api.Assertions.assertThrows(
                org.springframework.web.server.ResponseStatusException.class,
                () -> storage.read("oss-" + java.util.UUID.randomUUID()));
        org.junit.jupiter.api.Assertions.assertEquals(503, error.getStatusCode().value());
    }
    @Autowired ProductImageRepository images;

    @Test
    void legacyCover() throws Exception {
        ProductImage legacy = new ProductImage();
        legacy.id = "legacy";
        legacy.mediaType = "image/png";
        legacy.content = new byte[]{1, 2};
        images.save(legacy);
        api.perform(get("/api/covers/legacy")).andExpect(content().bytes(legacy.content));
    }

    private MockHttpServletRequestBuilder form(String path, String price, byte[] image) {
        return multipart(path).file(new MockMultipartFile("image", image))
                .header("Authorization", KEY).param("name", "茉莉花茶").param("category", "茶饮")
                .param("price", price).param("stock", "8").param("published", "true");
    }

    @Test
    void lifecycle() throws Exception {
        api.perform(get("/api/products")).andExpect(jsonPath("$.data").isEmpty());
        api.perform(get(ADMIN)).andExpect(status().isUnauthorized());
        api.perform(post(ADMIN).header("Authorization", KEY).param("name","商品").param("category","测试")
                .param("price","10").param("stock","2147483647").param("published","true"))
                .andExpect(status().isBadRequest());
        api.perform(form(ADMIN, "-1", null)).andExpect(status().isBadRequest());
        api.perform(form(ADMIN, "23", new byte[]{1})).andExpect(status().isBadRequest());
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", out);
        OSS oss = mock(OSS.class);
        ReflectionTestUtils.setField(covers, "client", oss);
        var objects = new java.util.HashMap<String, byte[]>();
        when(oss.putObject(anyString(), anyString(), any(InputStream.class), any(ObjectMetadata.class)))
                .thenAnswer(call -> {
                    objects.put(call.getArgument(1), call.getArgument(2, InputStream.class).readAllBytes());
                    return new PutObjectResult();
                });
        when(oss.getObject(anyString(), anyString())).thenAnswer(call -> {
            byte[] bytes = objects.get(call.getArgument(1, String.class));
            if (bytes == null) {
                var error = mock(com.aliyun.oss.OSSException.class);
                when(error.getErrorCode()).thenReturn("NoSuchKey");
                throw error;
            }
            var object = new OSSObject();
            object.getObjectMetadata().setContentType("image/png");
            object.setObjectContent(new ByteArrayInputStream(bytes));
            return object;
        });
        doAnswer(call -> objects.remove(call.getArgument(1, String.class)))
                .when(oss).deleteObject(anyString(), anyString());
        var result = api.perform(form(ADMIN, "23.50", out.toByteArray())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        var product = json.readTree(result).get("data");
        String id = product.get("id").asText();
        String cover = product.get("cover").asText();
        org.junit.jupiter.api.Assertions.assertTrue(cover.startsWith("/api/covers/oss-"));
        api.perform(form(ADMIN + "/" + id, "19.99", out.toByteArray()).param("expectedStock", "9"))
                .andExpect(status().isConflict());
        org.junit.jupiter.api.Assertions.assertEquals(1, objects.size());
        api.perform(get(cover)).andExpect(content().bytes(out.toByteArray()));
        api.perform(get("/api/products").param("category","茶饮").param("keyword","花茶"))
                .andExpect(jsonPath("$.data.length()").value(1));
        api.perform(form(ADMIN + "/" + id, "19.99", null).param("expectedStock", "8"))
                .andExpect(jsonPath("$.data.cover").value(cover));
        api.perform(get("/api/products/" + id)).andExpect(jsonPath("$.data.price").value(19.99));
        api.perform(form(ADMIN + "/" + id, "19.99", out.toByteArray()).param("expectedStock", "8")).andExpect(status().isOk());
        var snapshot = new com.example.mall.entity.OrderItem();
        snapshot.orderId = 1L;
        snapshot.productId = Long.valueOf(id);
        snapshot.cover = json.readTree(api.perform(get("/api/products/" + id)).andReturn()
                .getResponse().getContentAsByteArray()).at("/data/cover").asText();
        snapshot.price = new java.math.BigDecimal("19.99");
        snapshot.name = "茉莉花茶";
        snapshot.quantity = 1;
        orderItems.save(snapshot);
        api.perform(form(ADMIN + "/" + id, "20", out.toByteArray()).param("expectedStock", "8"))
                .andExpect(status().isOk());
        api.perform(get(snapshot.cover)).andExpect(content().bytes(out.toByteArray()));
        doThrow(new com.aliyun.oss.ClientException("offline")).when(oss)
                .putObject(anyString(), anyString(), any(InputStream.class), any(ObjectMetadata.class));
        api.perform(form(ADMIN, "12", out.toByteArray())).andExpect(status().isBadGateway());
        api.perform(get(cover)).andExpect(status().isNotFound());
        api.perform(patch(ADMIN + "/" + id + "/publication").header("Authorization", KEY)
                .param("published", "false")).andExpect(status().isOk());
        api.perform(get("/api/products/" + id)).andExpect(status().isNotFound());
        api.perform(get("/api/products")).andExpect(jsonPath("$.data").isEmpty());
        api.perform(get(ADMIN).header("Authorization", KEY)).andExpect(jsonPath("$.data.length()").value(1));
    }
}
