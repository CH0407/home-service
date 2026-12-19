package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.dto.response.PrivateDocumentResponse;
import com.homeservice.entity.PrivateDocument;
import com.homeservice.repository.PrivateDocumentRepository;
import com.homeservice.security.AuthUser;
import com.homeservice.security.PermissionCatalog;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** 私有证件文件：不暴露 /uploads 公共地址，读取必须使用短时签名或管理员鉴权。 */
@Service
@Profile("!standalone")
public class PrivateDocumentService {

    private static final Set<String> ALLOWED = Set.of("jpg", "jpeg", "png", "webp");
    private static final long MAX_SIZE = 2L * 1024 * 1024;
    private final Path root;
    private final String secret;
    private final PrivateDocumentRepository repository;

    public PrivateDocumentService(@Value("${app.upload.dir:uploads}") String uploadDir,
                                  @Value("${app.jwt.secret}") String secret,
                                  PrivateDocumentRepository repository) {
        this.root = Paths.get(uploadDir, "private").toAbsolutePath().normalize();
        this.secret = secret;
        this.repository = repository;
    }

    public PrivateDocumentResponse upload(AuthUser owner, MultipartFile file) {
        validate(file);
        String ext = extension(file.getOriginalFilename());
        String storageName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        try {
            Files.createDirectories(root);
            Files.copy(file.getInputStream(), root.resolve(storageName), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new BizException(50001, "私有文件保存失败", HttpStatus.INTERNAL_SERVER_ERROR);
        }
        PrivateDocument document = new PrivateDocument();
        document.setOwnerUserId(owner.id());
        document.setStorageName(storageName);
        document.setOriginalName(file.getOriginalFilename() == null ? storageName : file.getOriginalFilename());
        document.setContentType(file.getContentType() == null ? "application/octet-stream" : file.getContentType());
        document.setFileSize(file.getSize());
        repository.save(document);
        return response(document);
    }

    public PrivateDocumentResponse accessUrl(AuthUser viewer, Long id) {
        PrivateDocument document = find(id);
        boolean admin = viewer.role().name().equals("ADMIN") || viewer.role().name().equals("SUPER_ADMIN");
        if (!document.getOwnerUserId().equals(viewer.id()) && !admin) {
            throw new BizException(40400, "材料不存在", HttpStatus.NOT_FOUND);
        }
        return response(document);
    }

    public StoredFile readSigned(Long id, long expires, String signature) {
        if (expires < Instant.now().getEpochSecond()) {
            throw new BizException(40110, "材料访问链接已过期", HttpStatus.UNAUTHORIZED);
        }
        String expected = sign(id, expires);
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                (signature == null ? "" : signature.toLowerCase(Locale.ROOT)).getBytes(StandardCharsets.UTF_8))) {
            throw new BizException(40110, "材料访问签名无效", HttpStatus.UNAUTHORIZED);
        }
        PrivateDocument document = find(id);
        Path file = root.resolve(document.getStorageName()).normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file)) {
            throw new BizException(40400, "材料文件不存在", HttpStatus.NOT_FOUND);
        }
        return new StoredFile(file, document.getContentType(), document.getOriginalName());
    }

    public void validateOwnedDocuments(Long ownerId, String credentialFiles) {
        try {
            var ids = new tools.jackson.databind.ObjectMapper().readValue(credentialFiles,
                    new tools.jackson.core.type.TypeReference<java.util.List<Long>>() { });
            if (ids.isEmpty() || ids.size() > 3) {
                throw new BizException(10001, "请上传 1 到 3 张证件或资质材料");
            }
            for (Long id : ids) {
                PrivateDocument doc = find(id);
                if (!doc.getOwnerUserId().equals(ownerId)) {
                    throw new BizException(10001, "无权使用他人的私有材料");
                }
            }
        } catch (BizException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BizException(10001, "证件材料格式不正确");
        }
    }

    private PrivateDocumentResponse response(PrivateDocument document) {
        long expires = Instant.now().plusSeconds(300).getEpochSecond();
        String url = "/api/v1/private-files/" + document.getId() + "?expires=" + expires
                + "&signature=" + sign(document.getId(), expires);
        return new PrivateDocumentResponse(document.getId(), url, 300);
    }

    private String sign(Long id, long expires) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal((id + "|" + expires).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new BizException(50001, "文件签名失败", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private PrivateDocument find(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new BizException(40400, "材料不存在", HttpStatus.NOT_FOUND));
    }

    private void validate(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > MAX_SIZE || !ALLOWED.contains(extension(file.getOriginalFilename()))) {
            throw new BizException(10001, "仅支持不超过 2MB 的 jpg、jpeg、png、webp 材料");
        }
    }

    private String extension(String name) {
        if (name == null || name.lastIndexOf('.') < 0) return "";
        return name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }

    public record StoredFile(Path path, String contentType, String name) {
    }
}
