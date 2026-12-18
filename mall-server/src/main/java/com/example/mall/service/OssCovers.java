package com.example.mall.service;

import com.aliyun.oss.*;
import com.aliyun.oss.common.auth.EnvironmentVariableCredentialsProvider;
import com.aliyun.oss.common.comm.SignVersion;
import com.aliyun.oss.model.ObjectMetadata;
import com.example.mall.entity.ProductImage;
import jakarta.annotation.PreDestroy;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Set;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OssCovers {
    private static final int LIMIT = 3 * 1024 * 1024;
    private final String bucket;
    private final String region;
    private OSS client;

    public OssCovers(@Value("${OSS_BUCKET:}") String bucket, @Value("${OSS_REGION:}") String region) {
        this.bucket = bucket;
        this.region = region;
    }

    synchronized OSS client() {
        if (client != null) return client;
        if (!region.matches("[a-z0-9-]+") || !bucket.matches("[a-z0-9-]{3,63}")
                || missing("OSS_ACCESS_KEY_ID") || missing("OSS_ACCESS_KEY_SECRET")) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "请先配置后端 OSS 地域、Bucket 和访问凭证");
        }
        var config = new ClientBuilderConfiguration();
        config.setSignatureVersion(SignVersion.V4);
        config.setConnectionTimeout(5000);
        config.setSocketTimeout(10000);
        config.setMaxErrorRetry(1);
        client = OSSClientBuilder.create().endpoint("https://oss-" + region + ".aliyuncs.com")
                .region(region).credentialsProvider(new EnvironmentVariableCredentialsProvider())
                .clientConfiguration(config).build();
        return client;
    }

    private static boolean missing(String name) {
        return System.getenv(name) == null || System.getenv(name).isBlank();
    }

    @PreDestroy
    synchronized void shutdown() {
        if (client != null) client.shutdown();
    }

    private static String key(String id) {
        if (!id.matches("oss-[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}"))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return "androidshop/covers/" + id;
    }

    public void upload(ProductImage image) {
        var meta = new ObjectMetadata();
        meta.setContentType(image.mediaType);
        meta.setContentLength(image.content.length);
        try {
            client().putObject(bucket, key(image.id), new ByteArrayInputStream(image.content), meta);
        } catch (OSSException | ClientException e) {
            throw failure(e);
        }
        cleanupAfter(image.id, TransactionSynchronization.STATUS_ROLLED_BACK);
    }

    public void deleteAfterCommit(String id) {
        cleanupAfter(id, TransactionSynchronization.STATUS_COMMITTED);
    }

    private void cleanupAfter(String id, int outcome) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCompletion(int status) {
                if (status != outcome) return;
                try {
                    client().deleteObject(bucket, key(id));
                } catch (RuntimeException e) {
                    LoggerFactory.getLogger(OssCovers.class).warn("OSS 封面清理失败，需核查 {}", id);
                }
            }
        });
    }

    public ProductImage read(String id) {
        String path = key(id);
        try (var object = client().getObject(bucket, path)) {
            var image = new ProductImage();
            image.id = id;
            image.mediaType = object.getObjectMetadata().getContentType();
            if (!Set.of("image/png", "image/jpeg").contains(image.mediaType))
                throw new IOException("Unexpected cover format");
            image.content = object.getObjectContent().readNBytes(LIMIT + 1);
            if (image.content.length > LIMIT) throw new IOException("Oversized cover");
            return image;
        } catch (OSSException e) {
            if ("NoSuchKey".equals(e.getErrorCode())) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            throw failure(e);
        } catch (ClientException | IOException e) {
            throw failure(e);
        }
    }

    private static ResponseStatusException failure(Exception e) {
        LoggerFactory.getLogger(OssCovers.class).warn("OSS 封面访问失败，错误码 {}",
                e instanceof OSSException ex ? ex.getErrorCode() : e.getClass().getSimpleName());
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "OSS 封面访问失败，请检查存储配置或稍后重试");
    }
}
