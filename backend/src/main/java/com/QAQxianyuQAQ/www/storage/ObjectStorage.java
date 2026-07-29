package com.QAQxianyuQAQ.www.storage;

import java.net.URI;
import java.time.Duration;

public interface ObjectStorage {
    void put(String objectKey, byte[] content, String contentType);
    URI readUrl(String objectKey, Duration ttl);
    byte[] read(String objectKey);
    void delete(String objectKey);
    String region();
    String bucket();
    boolean local();
}
