package com.yensf.mrtmap;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yensf.mrtmap.service.PostService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import java.util.UUID;
import java.util.zip.CRC32;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 照片方向修正（2026-12-13）：手機直式照片像素常為橫式、靠 EXIF Orientation 標記轉正。
 * 後端重新編碼移除 EXIF 前必須先套用 Orientation，否則直式照片上傳後變橫式。
 */
@SpringBootTest
@AutoConfigureMockMvc
class Step9PhotoOrientationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String registerAndLogin() throws Exception {
        String username = "ori-" + UUID.randomUUID().toString().substring(0, 8);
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

    /** 最小 TIFF：little-endian，IFD0 只有 Orientation tag。 */
    private static byte[] tiffWithOrientation(int orientation) {
        ByteArrayOutputStream tiff = new ByteArrayOutputStream();
        tiff.writeBytes(new byte[]{'I', 'I', 42, 0, 8, 0, 0, 0}); // header, IFD0 at offset 8
        tiff.writeBytes(new byte[]{1, 0}); // 1 entry
        // tag 0x0112, type SHORT(3), count 1, value
        tiff.writeBytes(new byte[]{0x12, 0x01, 3, 0, 1, 0, 0, 0, (byte) orientation, 0, 0, 0});
        tiff.writeBytes(new byte[]{0, 0, 0, 0}); // next IFD: none
        return tiff.toByteArray();
    }

    /** 造一張像素橫式（40x20）、帶 EXIF Orientation 的 JPG，模擬手機直拍。 */
    private static byte[] jpegWithOrientation(int orientation) throws Exception {
        BufferedImage image = new BufferedImage(40, 20, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", jpeg);
        byte[] base = jpeg.toByteArray();

        byte[] tiff = tiffWithOrientation(orientation);
        int app1Length = 2 + 6 + tiff.length; // length 欄位本身 + "Exif\0\0" + TIFF
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(base, 0, 2); // SOI
        out.write(0xFF);
        out.write(0xE1); // APP1
        out.write((app1Length >> 8) & 0xFF);
        out.write(app1Length & 0xFF);
        out.writeBytes(new byte[]{'E', 'x', 'i', 'f', 0, 0});
        out.write(tiff);
        out.write(base, 2, base.length - 2);
        return out.toByteArray();
    }

    /** 造一張像素橫式（40x20）、帶 eXIf Orientation 的 PNG。 */
    private static byte[] pngWithOrientation(int orientation) throws Exception {
        BufferedImage image = new BufferedImage(40, 20, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(image, "png", png);
        byte[] base = png.toByteArray();
        byte[] tiff = tiffWithOrientation(orientation);

        ByteArrayOutputStream chunk = new ByteArrayOutputStream();
        chunk.writeBytes(new byte[]{'e', 'X', 'I', 'f'});
        chunk.write(tiff);
        CRC32 crc = new CRC32();
        crc.update(chunk.toByteArray());

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int iendStart = base.length - 12; // IEND chunk 固定 12 bytes
        out.write(base, 0, iendStart);
        out.write((tiff.length >> 24) & 0xFF);
        out.write((tiff.length >> 16) & 0xFF);
        out.write((tiff.length >> 8) & 0xFF);
        out.write(tiff.length & 0xFF);
        out.write(chunk.toByteArray());
        long crcValue = crc.getValue();
        out.write((int) (crcValue >> 24) & 0xFF);
        out.write((int) (crcValue >> 16) & 0xFF);
        out.write((int) (crcValue >> 8) & 0xFF);
        out.write((int) crcValue & 0xFF);
        out.write(base, iendStart, 12);
        return out.toByteArray();
    }

    private BufferedImage uploadAndReadStored(String token, MockMultipartFile file) throws Exception {
        MvcResult result = mockMvc.perform(multipart("/api/posts").file(file)
                        .param("stationId", "1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn();
        String photoUrl = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("photoUrl").asText();
        String objectName = photoUrl.substring(photoUrl.lastIndexOf('/') + 1);
        BufferedImage stored = ImageIO.read(Path.of("uploads", objectName).toFile());
        assertTrue(stored != null, "stored photo should be readable");
        return stored;
    }

    @Test
    void portraitJpegOrientation6IsStoredUpright() throws Exception {
        byte[] jpeg = jpegWithOrientation(6);
        assertEquals(6, PostService.readExifOrientation(jpeg, "jpg"));

        String token = registerAndLogin();
        BufferedImage stored = uploadAndReadStored(token,
                new MockMultipartFile("photos", "portrait.jpg", "image/jpeg", jpeg));
        // 像素 40x20 + Orientation=6（順時針 90 度）→ 存檔應為直式 20x40。
        assertEquals(20, stored.getWidth());
        assertEquals(40, stored.getHeight());
        assertTrue(stored.getHeight() > stored.getWidth());
    }

    @Test
    void portraitPngOrientation8IsStoredUpright() throws Exception {
        byte[] png = pngWithOrientation(8);
        assertEquals(8, PostService.readExifOrientation(png, "png"));

        String token = registerAndLogin();
        BufferedImage stored = uploadAndReadStored(token,
                new MockMultipartFile("photos", "portrait.png", "image/png", png));
        assertEquals(20, stored.getWidth());
        assertEquals(40, stored.getHeight());
    }

    @Test
    void noExifOrientationDefaultsToOne() throws Exception {
        BufferedImage image = new BufferedImage(40, 20, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", jpeg);
        assertEquals(1, PostService.readExifOrientation(jpeg.toByteArray(), "jpg"));
    }
}
