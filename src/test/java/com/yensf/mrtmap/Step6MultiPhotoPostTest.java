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
 * 第 6 步：一篇貼文帶 1-2 張照片。
 * 2 張同一次上傳只產生一篇貼文（photos 陣列 2 筆）；一篇超過 2 張擋下；
 * 每人每站最多 2 張照照片總數算（一篇帶 2 張後，該站就不能再上傳）。
 * 用第 2 步測試沒用過的車站 id，避免互相干擾車站貼文清單的筆數斷言。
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
    void twoPhotosInOneUploadBecomeOnePost() throws Exception {
        String token = registerAndLogin();
        MvcResult result = mockMvc.perform(multipart("/api/posts")
                        .file(photo("photos", "one.jpg"))
                        .file(photo("photos", "two.jpg"))
                        .param("stationId", "30")
                        .param("caption", "兩張同一篇")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.photos", hasSize(2)))
                .andExpect(jsonPath("$.photos[0].photoUrl").exists())
                .andExpect(jsonPath("$.photos[1].photoUrl").exists())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        // 相容舊版的 photoUrl 固定是第一張。
        assertEquals(body.get("photos").get(0).get("photoUrl").asText(),
                body.get("photoUrl").asText());

        // 車站貼文清單只有一篇（不是兩篇），且帶 2 張照片。
        mockMvc.perform(get("/api/stations/30/posts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].photos", hasSize(2)));
    }

    @Test
    void moreThanTwoPhotosInOnePostReturns400() throws Exception {
        String token = registerAndLogin();
        mockMvc.perform(multipart("/api/posts")
                        .file(photo("photos", "one.jpg"))
                        .file(photo("photos", "two.jpg"))
                        .file(photo("photos", "three.jpg"))
                        .param("stationId", "31")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
        // 被擋下的上傳不能留下貼文。
        mockMvc.perform(get("/api/stations/31/posts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void perStationLimitCountsPhotosNotPosts() throws Exception {
        String token = registerAndLogin();
        // 一篇帶 2 張，額度用完。
        mockMvc.perform(multipart("/api/posts")
                        .file(photo("photos", "one.jpg"))
                        .file(photo("photos", "two.jpg"))
                        .param("stationId", "32")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());
        // 同站再上傳任何一張都擋下。
        mockMvc.perform(multipart("/api/posts")
                        .file(photo("photos", "three.jpg"))
                        .param("stationId", "32")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());

        // 先傳 1 張，再一次傳 2 張也會超過每站 2 張，一樣擋下。
        String tokenB = registerAndLogin();
        mockMvc.perform(multipart("/api/posts")
                        .file(photo("photos", "first.jpg"))
                        .param("stationId", "33")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isCreated());
        mockMvc.perform(multipart("/api/posts")
                        .file(photo("photos", "second.jpg"))
                        .file(photo("photos", "third.jpg"))
                        .param("stationId", "33")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isBadRequest());
        // 但再補 1 張（湊滿 2 張）可以。
        mockMvc.perform(multipart("/api/posts")
                        .file(photo("photos", "second.jpg"))
                        .param("stationId", "33")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isCreated());
    }

    @Test
    void invalidSecondPhotoRejectsWholePost() throws Exception {
        String token = registerAndLogin();
        MockMultipartFile text = new MockMultipartFile("photos", "notes.txt", "text/plain", "hello".getBytes());
        mockMvc.perform(multipart("/api/posts")
                        .file(photo("photos", "ok.jpg"))
                        .file(text)
                        .param("stationId", "34")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
        // 整篇被擋下，第一張也不能留下。
        mockMvc.perform(get("/api/stations/34/posts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }
}
