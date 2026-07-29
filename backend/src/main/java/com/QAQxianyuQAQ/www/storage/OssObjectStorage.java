package com.QAQxianyuQAQ.www.storage;

import com.QAQxianyuQAQ.www.config.AppProperties;
import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.common.auth.EcsRamRoleCredentialsProvider;
import com.aliyun.oss.model.ObjectMetadata;
import jakarta.annotation.PreDestroy;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.time.Duration;
import java.util.Date;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.storage.type", havingValue = "oss")
public class OssObjectStorage implements ObjectStorage {
    private final OSS client;
    private final String bucket;
    private final String region;

    public OssObjectStorage(AppProperties properties) {
        AppProperties.Storage storage = properties.storage();
        if (blank(storage.ossEndpoint()) || blank(storage.ossBucket())) {
            throw new IllegalStateException("OSS configuration is incomplete");
        }
        if (!blank(storage.ossRamRole())) {
            this.client = new OSSClientBuilder().build(storage.ossEndpoint(),
                    new EcsRamRoleCredentialsProvider(storage.ossRamRole()));
        } else if (!blank(storage.ossAccessKeyId()) && !blank(storage.ossAccessKeySecret())) {
            this.client = new OSSClientBuilder().build(storage.ossEndpoint(), storage.ossAccessKeyId(),
                    storage.ossAccessKeySecret());
        } else {
            throw new IllegalStateException("OSS RAM role or development credentials must be configured");
        }
        this.bucket = storage.ossBucket();
        this.region = storage.ossRegion();
    }

    @Override
    public void put(String objectKey, byte[] content, String contentType) {
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentType(contentType);
        metadata.setContentLength(content.length);
        client.putObject(bucket, objectKey, new ByteArrayInputStream(content), metadata);
    }

    @Override
    public URI readUrl(String objectKey, Duration ttl) {
        Date expiration = new Date(System.currentTimeMillis() + ttl.toMillis());
        return URI.create(client.generatePresignedUrl(bucket, objectKey, expiration).toString());
    }

    @Override
    public byte[] read(String objectKey) {
        throw new UnsupportedOperationException("OSS media is read through a signed URL");
    }

    @Override public void delete(String objectKey) { client.deleteObject(bucket, objectKey); }
    @Override public String region() { return region; }
    @Override public String bucket() { return bucket; }
    @Override public boolean local() { return false; }

    @PreDestroy
    void shutdown() { client.shutdown(); }

    private boolean blank(String value) { return value == null || value.isBlank(); }
}
