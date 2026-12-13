package com.yensf.mrtmap.storage;

import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.SetBucketPolicyArgs;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;

/** MinIO 設定與儲存實作：只有 app.storage.type=minio 時才建立 MinioClient。 */
@Configuration
@ConditionalOnProperty(name = "app.storage.type", havingValue = "minio", matchIfMissing = true)
class MinioConfig {

    @Bean
    MinioClient minioClient(@Value("${app.minio.endpoint}") String endpoint,
                            @Value("${app.minio.access-key}") String accessKey,
                            @Value("${app.minio.secret-key}") String secretKey) {
        // 只建立 client，不連線；連線失敗發生在第一次上傳時，由 PostService 退回本機儲存。
        // Cloudflare R2 的 S3 API 要求 region=auto，endpoint 是 R2 時自動帶上，
        // 不然簽章/查 bucket location 可能失敗，照片就寫不進 R2。
        MinioClient.Builder builder = MinioClient.builder().endpoint(endpoint).credentials(accessKey, secretKey);
        if (endpoint.contains("r2.cloudflarestorage.com")) {
            builder.region("auto");
        }
        return builder.build();
    }
}

/** MinIO（S3 兼容）儲存：寫入 bucket，回傳公開網址 {publicUrl}/{檔名}。 */
@Component
@Primary
@ConditionalOnProperty(name = "app.storage.type", havingValue = "minio", matchIfMissing = true)
public class MinioPhotoStorage implements PhotoStorage {

    private final MinioClient minioClient;
    private final String bucket;
    private final String publicUrl;
    private volatile boolean bucketChecked;

    public MinioPhotoStorage(MinioClient minioClient,
                             @Value("${app.minio.bucket:mrt-photos}") String bucket,
                             @Value("${app.minio.public-url}") String publicUrl) {
        this.minioClient = minioClient;
        this.bucket = bucket;
        this.publicUrl = publicUrl.replaceAll("/+$", "");
    }

    @Override
    public String store(String objectName, byte[] bytes, String contentType) throws Exception {
        ensureBucket();
        minioClient.putObject(PutObjectArgs.builder()
                .bucket(bucket)
                .object(objectName)
                .stream(new ByteArrayInputStream(bytes), bytes.length, -1)
                .contentType(contentType)
                .build());
        return publicUrl + "/" + objectName;
    }

    @Override
    public void delete(String objectName) throws Exception {
        // S3 DeleteObject 本身冪等：物件不存在也回成功。
        minioClient.removeObject(RemoveObjectArgs.builder()
                .bucket(bucket)
                .object(objectName)
                .build());
    }

    /**
     * 第一次上傳時才檢查 bucket，不存在就建立並設為公開讀取（照片要能直接用公開網址看）；
     * MinIO 連不上時拋出例外，由上層退回本機儲存。
     */
    private synchronized void ensureBucket() {
        if (bucketChecked) {
            return;
        }
        bucketChecked = true;
        // 建 bucket 與設公開讀取政策都是 best-effort，失敗不能擋下 putObject：
        // Cloudflare R2 不支援 S3 PutBucketPolicy（公開讀取走 r2.dev 設定），
        // 且限定單一 bucket 的 API token 也可能沒有建 bucket/查 bucket 的權限。
        // 正式環境 bucket 已預先建好，這裡失敗就直接往下寫物件。
        try {
            if (!minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
                minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
            }
        } catch (Exception e) {
            System.err.println("ensureBucket check/create failed (continuing to putObject): " + e.getMessage());
        }
        try {
            // 公開讀取政策：任何人可用 GET 讀 bucket 內的物件，寫入仍需 access key。
            String policy = "{\"Version\":\"2012-10-17\",\"Statement\":[{\"Effect\":\"Allow\","
                    + "\"Principal\":{\"AWS\":[\"*\"]},\"Action\":[\"s3:GetObject\"],"
                    + "\"Resource\":[\"arn:aws:s3:::" + bucket + "/*\"]}]}";
            minioClient.setBucketPolicy(SetBucketPolicyArgs.builder().bucket(bucket).config(policy).build());
        } catch (Exception e) {
            System.err.println("setBucketPolicy failed (continuing; R2 uses r2.dev public access): " + e.getMessage());
        }
    }
}
