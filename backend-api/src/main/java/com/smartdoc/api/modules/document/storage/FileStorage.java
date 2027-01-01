package com.smartdoc.api.modules.document.storage;

import org.springframework.core.io.Resource;

import java.io.InputStream;

public interface FileStorage {
    String save(InputStream content);   // trả về key
    Resource open(String key);
    void delete(String key);
}