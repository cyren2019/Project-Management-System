package com.company.pms.attachment.service;

import com.company.pms.common.BizException;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@ConditionalOnProperty(name = "app.storage.type", havingValue = "local")
public class LocalFileStorage implements FileStorage {

    @Value("${app.storage.local-dir:/data/attachments}")
    private String localDir;

    private Path root;

    @PostConstruct
    public void init() {
        root = Paths.get(localDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
            log.info("Local attachment storage ready at {}", root);
        } catch (IOException ex) {
            throw new IllegalStateException("无法创建附件目录: " + root, ex);
        }
    }

    @Override
    public void put(String objectKey, InputStream stream, long size, String contentType) {
        Path target = resolve(objectKey);
        try {
            Files.createDirectories(target.getParent());
            Files.copy(stream, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new BizException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE, "STORAGE_UNAVAILABLE",
                    "文件存储暂不可用，请稍后重试");
        }
    }

    @Override
    public InputStream get(String objectKey) {
        Path target = resolve(objectKey);
        if (!Files.isRegularFile(target)) {
            throw BizException.notFound("附件文件不存在或已被清理");
        }
        try {
            return Files.newInputStream(target);
        } catch (IOException ex) {
            throw BizException.notFound("附件文件不存在或已被清理");
        }
    }

    @Override
    public void remove(String objectKey) {
        try {
            Files.deleteIfExists(resolve(objectKey));
        } catch (IOException ex) {
            log.warn("Failed to remove local object {}: {}", objectKey, ex.getMessage());
        }
    }

    private Path resolve(String objectKey) {
        Path target = root.resolve(objectKey).normalize();
        if (!target.startsWith(root)) {
            throw BizException.badRequest("非法的附件路径");
        }
        return target;
    }
}
