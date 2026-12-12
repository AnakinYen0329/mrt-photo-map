package com.yensf.mrtmap.storage;

import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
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
        return MinioClient.builder().endpoint(endpoint).credentials(accessKey, secretKey).build();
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
        this.publicUrl = publicUrl;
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

    /**
     * 第一次上傳時才檢查 bucket，不存在就建立並設為公開讀取（照片要能直接用公開網址看）；
     * MinIO 連不上時拋出例外，由上層退回本機儲存。
     */
    private synchronized void ensureBucket() throws Exception {
        if (bucketChecked) {
            return;
        }
        if (!minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
            minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
        }
        // 公開讀取政策：任何人可用 GET 讀 bucket 內的物件，寫入仍需 access key。
        String policy = "{\"Version\":\"2012-10-17\",\"Statement\":[{\"Effect\":\"Allow\","
                + "\"Principal\":{\"AWS\":[\"*\"]},\"Action\":[\"s3:GetObject\"],"
                + "\"Resource\":[\"arn:aws:s3:::" + bucket + "/*\"]}]}";
        minioClient.setBucketPolicy(SetBucketPolicyArgs.builder().bucket(bucket).config(policy).build());
        bucketChecked = true;
    }
}
