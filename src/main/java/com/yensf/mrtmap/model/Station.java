package com.yensf.mrtmap.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 台北捷運車站。座標來自臺北市資料大平臺「臺北捷運車站資料服務」
 * （data.taipei，政府資料開放授權條款-第1版），WGS84。
 * code 為官方車站代碼；原站的轉乘站以逗號連接多組代碼（如 "BR09,R05"），
 * line 為主要歸屬路線（取第一組代碼）。官方台北捷運採 118 站算法（109 個實體車站，9 個轉乘站另有一筆第二路線 entry），
 * 另加環狀線 Y07-Y20 共 14 筆（其中 4 站與既有站轉乘），總共 132 筆、119 個實體車站
 * （站名、經緯度相同，code 與 line 為第二條路線），其餘轉乘站（西門、
 * 中正紀念堂、古亭、東門）只列一筆；環狀線不含在內。
 */
@Entity
public class Station {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 官方車站代碼，轉乘站以逗號連接多組代碼。 */
    @NotBlank
    private String code;

    /** 主要歸屬路線，例如 文湖線、淡水信義線。 */
    @NotBlank
    private String line;

    /** 車站中文名，例如 動物園、台北車站。 */
    @NotBlank
    private String name;

    @NotNull
    @DecimalMin("-90.0")
    @DecimalMax("90.0")
    private Double latitude;

    @NotNull
    @DecimalMin("-180.0")
    @DecimalMax("180.0")
    private Double longitude;

    protected Station() {
    }

    public Station(String code, String line, String name, Double latitude, Double longitude) {
        this.code = code;
        this.line = line;
        this.name = name;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getLine() {
        return line;
    }

    public void setLine(String line) {
        this.line = line;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Double getLatitude() {
        return latitude;
    }

    public void setLatitude(Double latitude) {
        this.latitude = latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public void setLongitude(Double longitude) {
        this.longitude = longitude;
    }
}
