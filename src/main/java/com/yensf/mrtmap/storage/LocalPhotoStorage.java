package com.yensf.mrtmap.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;

/** 本機檔案儲存：寫入 uploads/，對外路徑為 /uploads/{檔名}（由 WebConfig 公開讀取）。 */
@Component
public class LocalPhotoStorage implements PhotoStorage {

    private final Path uploadDir;

    public LocalPhotoStorage(@Value("${app.storage.upload-dir:uploads}") String uploadDir) {
        this.uploadDir = Path.of(uploadDir);
    }

    @Override
    public String store(String objectName, byte[] bytes, String contentType) throws Exception {
        Files.createDirectories(uploadDir);
        Files.write(uploadDir.resolve(objectName), bytes);
        return "/uploads/" + objectName;
    }
}
