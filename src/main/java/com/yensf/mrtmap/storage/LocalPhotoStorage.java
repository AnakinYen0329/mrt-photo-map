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
        // objectName 由伺服器產生（UUID），仍做路徑檢查，避免 ../ 穿越到 uploads/ 之外。
        Path base = uploadDir.toAbsolutePath().normalize();
        Path target = base.resolve(objectName).normalize();
        if (!target.startsWith(base) || target.equals(base)) {
            throw new IllegalArgumentException("Invalid object name");
        }
        Files.createDirectories(base);
        Files.write(target, bytes);
        return "/uploads/" + objectName;
    }

    @Override
    public void delete(String objectName) throws Exception {
        Path base = uploadDir.toAbsolutePath().normalize();
        Path target = base.resolve(objectName).normalize();
        if (!target.startsWith(base) || target.equals(base)) {
            throw new IllegalArgumentException("Invalid object name");
        }
        Files.deleteIfExists(target);
    }
}
