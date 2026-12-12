package com.yensf.mrtmap;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class StationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void listStationsReturnsAllSeededStations() throws Exception {
        mockMvc.perform(get("/api/stations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(132)))
                .andExpect(jsonPath("$[0].name").value("動物園"))
                .andExpect(jsonPath("$[0].line").value("文湖線"))
                .andExpect(jsonPath("$[0].latitude").value(24.998205))
                .andExpect(jsonPath("$[0].longitude").value(121.579501))
                .andExpect(jsonPath("$[*].name", hasItem("台北車站")));
    }

    @Test
    void getStationReturnsSingleStation() throws Exception {
        mockMvc.perform(get("/api/stations/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("BR01"))
                .andExpect(jsonPath("$.name").value("動物園"))
                .andExpect(jsonPath("$.line").value("文湖線"));
    }

    @Test
    void getStationReturnsTransferStationWithCombinedCode() throws Exception {
        // 大安站：文湖線 BR09 與淡水信義線 R05 的轉乘站，原站保留合併代碼。
        mockMvc.perform(get("/api/stations/9"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("BR09,R05"))
                .andExpect(jsonPath("$.name").value("大安"));
    }

    @Test
    void transferStationHasSecondLineEntry() throws Exception {
        // 中山站：原站 R11（淡水信義線，id 33）另有一筆 G14（松山新店線，id 114），
        // 站名與經緯度相同；全清單中「中山」共出現 2 次。
        // 注意：用 jsonPath 篩選而不用 getContentAsString() 解析，因為後者在
        // 本機測試環境會把中文解碼成問號，無法比對站名。
        mockMvc.perform(get("/api/stations/114"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("G14"))
                .andExpect(jsonPath("$.line").value("松山新店線"))
                .andExpect(jsonPath("$.name").value("中山"))
                .andExpect(jsonPath("$.latitude").value(25.052621))
                .andExpect(jsonPath("$.longitude").value(121.520364));

        mockMvc.perform(get("/api/stations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == '中山')]", hasSize(2)))
                .andExpect(jsonPath("$[?(@.code == 'G14')].name", hasItem("中山")))
                .andExpect(jsonPath("$[?(@.code == 'R11,G14')].name", hasItem("中山")));
    }

    @Test
    void circularLineStationsAreSeeded() throws Exception {
        // 環狀線 Y07-Y20 共 14 筆（id 119-132）；官方 118 不含環狀線，總數 132。
        // 十四張（Y08）座標來自臺北捷運公司車站頁；大坪林另有一筆 Y07 與 G04 同名轉乘。
        mockMvc.perform(get("/api/stations/120"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("Y08"))
                .andExpect(jsonPath("$.line").value("環狀線"))
                .andExpect(jsonPath("$.name").value("十四張"))
                .andExpect(jsonPath("$.latitude").value(24.984333))
                .andExpect(jsonPath("$.longitude").value(121.527698));
        mockMvc.perform(get("/api/stations/132"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("Y20"))
                .andExpect(jsonPath("$.name").value("新北產業園區"));
        mockMvc.perform(get("/api/stations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.line == '環狀線')]", hasSize(14)))
                .andExpect(jsonPath("$[?(@.name == '大坪林')]", hasSize(2)));
    }

    @Test
    void getUnknownStationReturns404() throws Exception {
        mockMvc.perform(get("/api/stations/99999"))
                .andExpect(status().isNotFound());
    }
}
