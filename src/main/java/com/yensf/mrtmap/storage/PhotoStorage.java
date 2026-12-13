package com.yensf.mrtmap.storage;

/**
 * 照片儲存抽象。第 3 步預設走 MinIO（S3 兼容），本機 uploads/ 只做備援：
 * MinIO 寫入失敗時 PostService 會退回本機儲存，API 不會因此掛掉。
 */
public interface PhotoStorage {

    /**
     * 存一張照片，回傳對外可讀的網址。
     *
     * @param objectName  物件名稱，例如 3f8a....jpg（不含 bucket / 目錄前綴）
     * @param bytes       照片內容（已壓縮過）
     * @param contentType 例如 image/jpeg
     */
    String store(String objectName, byte[] bytes, String contentType) throws Exception;

    /**
     * 刪一張照片（刪貼文時連同物件一起刪，避免 R2/MinIO 留孤兒檔案）。
     * 物件不存在視為成功（冪等）；實作失敗拋例外，由呼叫端 best-effort 處理。
     */
    default void delete(String objectName) throws Exception {
        // 預設不做事（測試替身用）；正式實作（MinIO/本機）皆覆寫真正刪除。
    }
}
