package com.homeservice.controller;

import com.homeservice.support.ServiceOrderMockDataInitializer;
import com.homeservice.support.ServiceOrderMockDataInitializer.Fixtures;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PrivateDocumentSecurityApiTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ServiceOrderMockDataInitializer initializer;
    private Fixtures data;

    @BeforeEach
    void setUp() {
        data = initializer.initialize();
    }

    @Test
    @DisplayName("私有证件材料：非本人不可访问，签名地址可预览且篡改后拒绝")
    void privateDocumentRequiresOwnerAndValidSignature() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "id.jpg", "image/jpeg",
                new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3});
        String body = mockMvc.perform(multipart("/api/v1/documents").file(file)
                        .header("Authorization", bearer(data.tokenCustomer1())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(body, "$.data.id");
        String url = JsonPath.read(body, "$.data.accessUrl");

        mockMvc.perform(get("/api/v1/documents/{id}/access-url", id.longValue())
                        .header("Authorization", bearer(data.tokenCustomer2())))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"))
                .andExpect(header().string("Content-Security-Policy", "default-src 'none'; sandbox"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        mockMvc.perform(get(url + "0")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("私有证件材料：拒绝伪装成图片的 HTML 文件（防存储型 XSS）")
    void privateDocumentRejectsDisguisedHtml() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "fake-id.png", "image/png",
                "<html><body><script>alert(document.cookie)</script></body></html>"
                        .getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/v1/documents").file(file)
                        .header("Authorization", bearer(data.tokenCustomer1())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("私有证件材料：拒绝扩展名与文件头不一致的上传")
    void privateDocumentRejectsExtensionMismatch() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "fake-id.jpg", "image/jpeg",
                new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4});

        mockMvc.perform(multipart("/api/v1/documents").file(file)
                        .header("Authorization", bearer(data.tokenCustomer1())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
