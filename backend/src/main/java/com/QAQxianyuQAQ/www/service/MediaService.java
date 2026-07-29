package com.QAQxianyuQAQ.www.service;

import com.QAQxianyuQAQ.www.config.AppProperties;
import com.QAQxianyuQAQ.www.exception.ApiException;
import com.QAQxianyuQAQ.www.util.HashUtils;
import com.QAQxianyuQAQ.www.entity.MediaAsset;
import com.QAQxianyuQAQ.www.mapper.MediaMapper;
import com.QAQxianyuQAQ.www.storage.ObjectStorage;
import com.QAQxianyuQAQ.www.security.CurrentUser;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import net.coobird.thumbnailator.Thumbnails;
import org.apache.tika.Tika;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class MediaService {
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final long MAX_PIXELS = 25_000_000L;
    private static final Set<String> ALLOWED = Set.of("image/jpeg", "image/png", "image/webp");
    private final MediaMapper mapper;
    private final ObjectStorage storage;
    private final AppProperties properties;
    private final IdempotencyService idempotency;
    private final Tika tika = new Tika();

    public MediaService(MediaMapper mapper, ObjectStorage storage, AppProperties properties,
                        IdempotencyService idempotency) {
        this.mapper = mapper;
        this.storage = storage;
        this.properties = properties;
        this.idempotency = idempotency;
    }

    @Transactional
    public Map<String, Object> upload(CurrentUser user, String idempotencyKey, MultipartFile file) {
        if (file == null || file.isEmpty()) throw ApiException.badRequest("请选择图片");
        if (file.getSize() > MAX_BYTES) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "FILE_TOO_LARGE", "单张图片不能超过 5 MiB");
        }
        byte[] original;
        try { original = file.getBytes(); }
        catch (Exception exception) { throw ApiException.badRequest("无法读取上传文件"); }
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("name", safeFilename(file.getOriginalFilename()));
        request.put("size", original.length);
        request.put("sha256", HashUtils.sha256(original));
        return idempotency.execute(user.id(), "media:image-upload", idempotencyKey,
                idempotency.fingerprint(request), () -> uploadOnce(user, file, original));
    }

    private Map<String, Object> uploadOnce(CurrentUser user, MultipartFile file, byte[] original) {
        String detected = tika.detect(original);
        if ("image/x-webp".equals(detected)) detected = "image/webp";
        if (!ALLOWED.contains(detected)) {
            throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "MEDIA_TYPE_UNSUPPORTED", "仅支持 jpg/png/webp 图片");
        }
        ProcessedImage processed = process(original, detected);
        String extension = "image/jpeg".equals(processed.mimeType()) ? "jpg" : "png";
        String objectKey = "temp/" + user.id() + "/" + UUID.randomUUID() + "." + extension;
        storage.put(objectKey, processed.bytes(), processed.mimeType());
        MediaAsset media = new MediaAsset();
        media.setOwnerId(user.id());
        media.setOssRegion(storage.region());
        media.setOssBucket(storage.bucket());
        media.setObjectKey(objectKey);
        media.setOriginalName(safeFilename(file.getOriginalFilename()));
        media.setMimeType(processed.mimeType());
        media.setSizeBytes(processed.bytes().length);
        media.setWidth(processed.width());
        media.setHeight(processed.height());
        media.setSha256(HashUtils.sha256(processed.bytes()));
        try {
            mapper.insert(media);
        } catch (RuntimeException exception) {
            storage.delete(objectKey);
            throw exception;
        }
        return view(media);
    }

    public URI contentUrl(CurrentUser user, long mediaId) {
        MediaAsset media = requireAccessible(user, mediaId);
        if (storage.local()) return URI.create(properties.baseUrl() + "/api/v1/media/" + mediaId + "/raw");
        return storage.readUrl(media.getObjectKey(), Duration.ofMinutes(5));
    }

    public LocalContent localContent(CurrentUser user, long mediaId) {
        if (!storage.local()) throw ApiException.notFound();
        MediaAsset media = requireAccessible(user, mediaId);
        return new LocalContent(storage.read(media.getObjectKey()), media.getMimeType());
    }

    @Transactional
    public void deleteTemporary(CurrentUser user, long mediaId) {
        MediaAsset media = mapper.find(mediaId);
        if (media == null || media.getOwnerId() != user.id()) throw ApiException.notFound();
        if ("DELETED".equals(media.getStatus())) return;
        if (!"TEMP".equals(media.getStatus()) || mapper.markDeleted(mediaId, user.id()) == 0) throw ApiException.notFound();
        storage.delete(media.getObjectKey());
    }

    private MediaAsset requireAccessible(CurrentUser user, long mediaId) {
        if (!mapper.canAccess(mediaId, user.id(), user.departmentId(), user.role())) throw ApiException.notFound();
        MediaAsset media = mapper.find(mediaId);
        if (media == null) throw ApiException.notFound();
        return media;
    }

    private ProcessedImage process(byte[] original, String mimeType) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(original));
            if (image == null || image.getWidth() <= 0 || image.getHeight() <= 0
                    || (long) image.getWidth() * image.getHeight() > MAX_PIXELS) {
                throw ApiException.badRequest("图片尺寸无效或像素数超过限制");
            }
            double scale = Math.min(1.0, 2400.0 / Math.max(image.getWidth(), image.getHeight()));
            String outputFormat = "image/jpeg".equals(mimeType) ? "jpg" : "png";
            String outputMime = "jpg".equals(outputFormat) ? "image/jpeg" : "image/png";
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            Thumbnails.of(image).scale(scale).outputFormat(outputFormat).outputQuality(0.86).toOutputStream(output);
            byte[] bytes = output.toByteArray();
            if (bytes.length == 0 || bytes.length > MAX_BYTES) throw ApiException.badRequest("图片压缩后仍超过 5 MiB");
            int width = Math.max(1, (int) Math.round(image.getWidth() * scale));
            int height = Math.max(1, (int) Math.round(image.getHeight() * scale));
            return new ProcessedImage(bytes, outputMime, width, height);
        } catch (ApiException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "MEDIA_DECODE_FAILED", "图片内容损坏或格式不支持");
        }
    }

    private Map<String, Object> view(MediaAsset media) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("id", media.getId().toString());
        value.put("url", properties.baseUrl() + "/api/v1/media/" + media.getId() + "/content");
        value.put("mimeType", media.getMimeType());
        value.put("sizeBytes", media.getSizeBytes());
        value.put("width", media.getWidth());
        value.put("height", media.getHeight());
        value.put("altText", null);
        return value;
    }

    private String safeFilename(String value) {
        if (value == null) return null;
        String clean = value.replaceAll("[\\r\\n\\u0000]", "");
        return clean.length() <= 255 ? clean : clean.substring(clean.length() - 255);
    }

    private record ProcessedImage(byte[] bytes, String mimeType, int width, int height) {}
    public record LocalContent(byte[] bytes, String mimeType) {}
}
