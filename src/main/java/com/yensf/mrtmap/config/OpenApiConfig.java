package com.yensf.mrtmap.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger / OpenAPI 文件（springdoc）：/swagger-ui.html 可互動試 API，
 * /v3/api-docs 為 OpenAPI JSON。需登入的端點在 Swagger UI 右上 Authorize
 * 貼上登入取得的 access token（Bearer）即可試。
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI mrtPhotoMapOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("捷運拍照地圖 API")
                        .description("台北捷運 119 站照片地圖：註冊/email 驗證、上傳照片、"
                                + "1-10 分評分、按讚、追蹤車站、檢舉與管理員審核。"
                                + "公開查詢不需登入；上傳/按讚/評分/檢舉需登入且 email 已驗證。")
                        .version("1.0.0"))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
