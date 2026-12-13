package com.yensf.mrtmap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 每個車站只能上傳一張照片：每人每站最多 1 張，一篇也只收 1 張。
 * 既有 2 張照片的舊貼文顯示相容由前端 PostCard 測試涵蓋。
 */
@SpringBootTest
@AutoConfigureMockMvc
class Step6MultiPhotoPostTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String registerAndLogin() throws Exception {
        String username = "user-" + UUID.randomUUID().toString().substring(0, 8);
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isCreated());
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(login.getResponse().getContentAsString()).get("token").asText();
    }

    private MockMultipartFile photo(String field, String name) {
        return new MockMultipartFile(field, name, "image/jpeg",
                java.util.Base64.getDecoder().decode("/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/2wBDAQkJCQwLDBgNDRgyIRwhMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjL/wAARCAACAAIDASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwDi6KKK+ZP3E//Z"));
    }

    @Test
    void onePhotoUploadCreatesOnePost() throws Exception {
        String token = registerAndLogin();
        MvcResult result = mockMvc.perform(multipart("/api/posts")
                        .file(photo("photos", "one.jpg"))
                        .param("stationId", "30")
                        .param("caption", "一張就好")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.photos", hasSize(1)))
                .andExpect(jsonPath("$.photos[0].photoUrl").exists())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        assertEquals(body.get("photos").get(0).get("photoUrl").asText(),
                body.get("photoUrl").asText());
        mockMvc.perform(get("/api/stations/30/posts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].photos", hasSize(1)));
    }

    @Test
    void twoPhotosInOnePostReturns400() throws Exception {
        String token = registerAndLogin();
        mockMvc.perform(multipart("/api/posts")
                        .file(photo("photos", "one.jpg"))
                        .file(photo("photos", "two.jpg"))
                        .param("stationId", "31")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/stations/31/posts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void secondUploadToSameStationReturns400() throws Exception {
        String token = registerAndLogin();
        mockMvc.perform(multipart("/api/posts")
                        .file(photo("photos", "one.jpg"))
                        .param("stationId", "32")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());
        // 每人每站最多 1 張：同站再上傳擋下。
        mockMvc.perform(multipart("/api/posts")
                        .file(photo("photos", "two.jpg"))
                        .param("stationId", "32")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
        // 不同車站可以再上傳。
        mockMvc.perform(multipart("/api/posts")
                        .file(photo("photos", "other.jpg"))
                        .param("stationId", "33")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());
    }

    @Test
    void invalidPhotoRejectsWholePost() throws Exception {
        String token = registerAndLogin();
        MockMultipartFile text = new MockMultipartFile("photos", "notes.txt", "text/plain", "hello".getBytes());
        mockMvc.perform(multipart("/api/posts")
                        .file(text)
                        .param("stationId", "34")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/stations/34/posts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }
}
