package com.homeservice.controller;

import com.homeservice.support.ItemWorkflowMockDataInitializer;
import com.homeservice.support.ItemWorkflowMockDataInitializer.Fixtures;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Comparator;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 图片上传接口：格式、魔数、大小与鉴权。 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@TestPropertySource(properties = "app.upload.dir=target/test-uploads")
class ImageUploadApiTest {

    private static final String AUTH = "Authorization";
    private static final Path UPLOAD_DIR = Paths.get("target/test-uploads").toAbsolutePath();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ItemWorkflowMockDataInitializer mockDataInitializer;

    private Fixtures data;

    @BeforeEach
    void setUp() {
        data = mockDataInitializer.initialize();
    }

    @AfterEach
    void cleanUploadedFiles() throws IOException {
        if (Files.exists(UPLOAD_DIR)) {
            try (var paths = Files.walk(UPLOAD_DIR)) {
                paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException ignored) {
                        // 测试清理失败不掩盖用例结果
                    }
                });
            }
        }
    }

    @Test
    @DisplayName("上传 PNG：通过后缀与魔数校验并返回访问路径")
    void uploadPng_shouldReturnUrl() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "cover.png", "image/png", pngBytes());

        mockMvc.perform(multipart("/api/uploads/image")
                        .file(file)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.url").value(org.hamcrest.Matchers.matchesPattern(
                        "/uploads/[0-9a-f]{32}\\.png")));

        try (var files = Files.list(UPLOAD_DIR)) {
            long count = files.filter(path -> path.getFileName().toString().endsWith(".png")).count();
            org.assertj.core.api.Assertions.assertThat(count).isEqualTo(1);
        }
    }

    @Test
    @DisplayName("上传 JPG：通过校验并返回访问路径")
    void uploadJpg_shouldReturnUrl() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "cover.jpg", "image/jpeg", jpgBytes());

        mockMvc.perform(multipart("/api/uploads/image")
                        .file(file)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.url").value(org.hamcrest.Matchers.matchesPattern(
                        "/uploads/[0-9a-f]{32}\\.jpg")));
    }

    @Test
    @DisplayName("上传 WEBP：通过校验并返回访问路径")
    void uploadWebp_shouldReturnUrl() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "cover.webp", "image/webp", webpBytes());

        mockMvc.perform(multipart("/api/uploads/image")
                        .file(file)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.url").value(org.hamcrest.Matchers.matchesPattern(
                        "/uploads/[0-9a-f]{32}\\.webp")));
    }

    @Test
    @DisplayName("上传 GIF：后缀不在白名单，返回参数错误 10001")
    void uploadGif_shouldReturn10001() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "cover.gif", "image/gif", pngBytes());

        mockMvc.perform(multipart("/api/uploads/image")
                        .file(file)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("后缀与文件头不一致：返回参数错误 10001")
    void uploadMismatchedMagic_shouldReturn10001() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "fake.png", "image/png", jpgBytes());

        mockMvc.perform(multipart("/api/uploads/image")
                        .file(file)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("图片超过 2MB：返回参数错误 10001")
    void uploadOversize_shouldReturn10001() throws Exception {
        byte[] oversize = new byte[2 * 1024 * 1024 + 1];
        MockMultipartFile file = new MockMultipartFile("file", "big.png", "image/png", oversize);

        mockMvc.perform(multipart("/api/uploads/image")
                        .file(file)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("上传图片：未登录返回 401 + 1002")
    void uploadAnonymous_shouldReturn401() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "cover.png", "image/png", pngBytes());

        mockMvc.perform(multipart("/api/uploads/image").file(file))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1002));
    }

    private byte[] pngBytes() {
        return new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
    }

    private byte[] jpgBytes() {
        return new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0, 0, 0};
    }

    private byte[] webpBytes() {
        byte[] bytes = new byte[16];
        byte[] header = "RIFF".getBytes(StandardCharsets.US_ASCII);
        byte[] webp = "WEBP".getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(header, 0, bytes, 0, 4);
        System.arraycopy(webp, 0, bytes, 8, 4);
        return bytes;
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
