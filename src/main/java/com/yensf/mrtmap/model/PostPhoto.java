package com.yensf.mrtmap.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * 貼文裡的一張照片（新貼文每篇 1 張；既有 2 張舊貼文相容）。
 * photoUrl 為對外存取網址（MinIO 公開網址，或退回本機時的 /uploads/...）。
 */
@Entity
@Table(name = "post_photos")
public class PostPhoto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "post_id", nullable = false)
    private Post post;

    /** 檔案的儲存鍵（物件名稱），例如 3f...a1.jpg；MinIO 存 bucket 內，本機備援存 uploads/ 下。 */
    @Column(nullable = false)
    private String photoPath;

    /** 對外存取網址：MinIO 公開網址，或退回本機時為 /uploads/3f...a1.jpg。 */
    @Column(nullable = false)
    private String photoUrl;

    /** 縮圖對外存取網址；無法產生縮圖時為 null。 */
    @Column
    private String thumbnailUrl;

    /** 在同一篇貼文裡的顯示順序（0 起），照上傳順序。 */
    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    protected PostPhoto() {
    }

    public PostPhoto(Post post, String photoPath, String photoUrl, String thumbnailUrl, int sortOrder) {
        this.post = post;
        this.photoPath = photoPath;
        this.photoUrl = photoUrl;
        this.thumbnailUrl = thumbnailUrl;
        this.sortOrder = sortOrder;
    }

    public Long getId() {
        return id;
    }

    public Post getPost() {
        return post;
    }

    public String getPhotoPath() {
        return photoPath;
    }

    public String getPhotoUrl() {
        return photoUrl;
    }

    public String getThumbnailUrl() {
        return thumbnailUrl;
    }

    public int getSortOrder() {
        return sortOrder;
    }
}
