package com.yensf.mrtmap.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 使用者在某車站上傳的一篇照片貼文（每篇 1 張照片，見 {@link PostPhoto}；既有 2 張舊貼文顯示相容）。
 * 按讚與評分都是對整篇貼文，不是對單張照片。
 */
@Entity
@Table(name = "posts")
public class Post {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "station_id", nullable = false)
    private Station station;

    @Column(length = 500)
    private String caption;

    /** 這篇貼文的照片（新貼文 1 張；既有 2 張舊貼文相容），照上傳順序；隨貼文一起存刪。 */
    @OneToMany(mappedBy = "post", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<PostPhoto> photos = new ArrayList<>();

    /**
     * 是否被審核隱藏（檢舉達門檻自動隱藏，或管理員下架）。
     * 隱藏貼文不進公開動態牆/車站頁，作者個人頁仍看得到（標示已隱藏）。
     * default false 為 additive schema：新增欄位時既有列自動未隱藏。
     */
    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean hidden = false;

    @Column(nullable = false)
    private Instant createdAt;

    protected Post() {
    }

    public Post(User user, Station station, String caption) {
        this.user = user;
        this.station = station;
        this.caption = caption;
    }

    /** 加一張照片到這篇貼文，順序照加入先後。 */
    public void addPhoto(String photoPath, String photoUrl, String thumbnailUrl) {
        photos.add(new PostPhoto(this, photoPath, photoUrl, thumbnailUrl, photos.size()));
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public Station getStation() {
        return station;
    }

    public String getCaption() {
        return caption;
    }

    public void setCaption(String caption) {
        this.caption = caption;
    }

    public boolean isHidden() {
        return hidden;
    }

    public void setHidden(boolean hidden) {
        this.hidden = hidden;
    }

    public List<PostPhoto> getPhotos() {
        return photos;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
