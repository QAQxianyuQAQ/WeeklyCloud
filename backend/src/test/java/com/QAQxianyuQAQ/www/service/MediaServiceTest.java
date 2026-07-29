package com.QAQxianyuQAQ.www.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.QAQxianyuQAQ.www.entity.MediaAsset;
import com.QAQxianyuQAQ.www.mapper.IdempotencyMapper;
import com.QAQxianyuQAQ.www.mapper.MediaMapper;
import com.QAQxianyuQAQ.www.security.CurrentUser;
import com.QAQxianyuQAQ.www.storage.ObjectStorage;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class MediaServiceTest {
    static {
        System.setProperty("java.awt.headless", "true");
    }

    private FakeMediaMapper mapper;
    private FakeObjectStorage storage;
    private MediaService service;
    private CurrentUser user;

    @BeforeEach
    void setUp() {
        mapper = new FakeMediaMapper();
        storage = new FakeObjectStorage();
        service = new MediaService(mapper, storage, new ImmediateIdempotencyService());
        user = new CurrentUser(7L, 1L, "MEMBER", 0, Instant.now().plusSeconds(300));
    }

    @Test
    void uploadedMediaUsesADeploymentIndependentUrl() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "image.png", "image/png", pngBytes());

        Map<String, Object> uploaded = service.upload(
                user, "12345678-1234-4123-8123-123456789abc", file);

        assertThat(uploaded).containsEntry("id", "42");
        assertThat(uploaded).containsEntry("url", "/api/v1/media/42/content");
    }

    @Test
    void localContentRedirectUsesTheCurrentRequestHost() {
        MediaAsset media = new MediaAsset();
        media.setId(42L);
        mapper.assets.put(42L, media);

        URI location = service.contentUrl(user, 42L);

        assertThat(location).isEqualTo(URI.create("/api/v1/media/42/raw"));
    }

    private byte[] pngBytes() throws Exception {
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }

    private static final class FakeMediaMapper implements MediaMapper {
        private final Map<Long, MediaAsset> assets = new HashMap<>();

        @Override
        public int insert(MediaAsset media) {
            media.setId(42L);
            assets.put(media.getId(), media);
            return 1;
        }

        @Override public MediaAsset find(long id) { return assets.get(id); }
        @Override public boolean canAccess(long mediaId, long userId, long departmentId, String role) {
            return assets.containsKey(mediaId);
        }
        @Override public int markDeleted(long mediaId, long userId) { return assets.containsKey(mediaId) ? 1 : 0; }
    }

    private static final class FakeObjectStorage implements ObjectStorage {
        @Override public void put(String objectKey, byte[] content, String contentType) {}
        @Override public URI readUrl(String objectKey, Duration ttl) { return URI.create("https://example.test/object"); }
        @Override public byte[] read(String objectKey) { return new byte[0]; }
        @Override public void delete(String objectKey) {}
        @Override public String region() { return "local"; }
        @Override public String bucket() { return "local-private"; }
        @Override public boolean local() { return true; }
    }

    private static final class ImmediateIdempotencyService extends IdempotencyService {
        private ImmediateIdempotencyService() {
            super((IdempotencyMapper) null, new ObjectMapper());
        }

        @Override public String fingerprint(Object request) { return "fingerprint"; }

        @Override
        public Map<String, Object> execute(long userId, String operation, String key, String requestHash,
                                           Supplier<Map<String, Object>> action) {
            return action.get();
        }
    }
}
