package cn.example.growthagent.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);

    private final Path uploadDir;

    public FileStorageService(@Value("${agent.storage.upload-dir:./uploads}") String uploadDir) {
        this.uploadDir = Paths.get(uploadDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.uploadDir);
        } catch (IOException e) {
            log.error("Failed to create upload directory: {}", this.uploadDir, e);
        }
    }

    /**
     * 存储文件，返回相对路径
     */
    public String store(byte[] content, String originalFilename) throws IOException {
        String ext = getExtension(originalFilename);
        String storedName = UUID.randomUUID() + (ext.isEmpty() ? "" : "." + ext);
        Path target = uploadDir.resolve(storedName);
        Files.write(target, content);
        log.info("Stored file: {} -> {}", originalFilename, target);
        return storedName;
    }

    /**
     * 读取文件内容
     */
    public byte[] load(String storedName) throws IOException {
        Path file = uploadDir.resolve(storedName);
        if (!Files.exists(file)) {
            throw new IOException("文件不存在: " + storedName);
        }
        return Files.readAllBytes(file);
    }

    /**
     * 删除文件
     */
    public void delete(String storedName) {
        if (storedName == null || storedName.isBlank()) return;
        try {
            Path file = uploadDir.resolve(storedName);
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("Failed to delete file: {}", storedName, e);
        }
    }

    /**
     * 获取文件路径
     */
    public Path getPath(String storedName) {
        return uploadDir.resolve(storedName);
    }

    private String getExtension(String filename) {
        if (filename == null) return "";
        int dot = filename.lastIndexOf('.');
        return dot >= 0 ? filename.substring(dot + 1).toLowerCase() : "";
    }
}
