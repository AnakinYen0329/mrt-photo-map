package com.yensf.mrtmap.repository;

import com.yensf.mrtmap.model.RefreshToken;
import com.yensf.mrtmap.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /** 撤銷某用戶全部尚未撤銷的 refresh token（重設密碼、竊取偵測）。 */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update RefreshToken t set t.revokedAt = :now "
            + "where t.user = :user and t.revokedAt is null")
    int revokeAllByUser(@Param("user") User user, @Param("now") Instant now);

    /** 撤銷某用戶除指定 token 外的全部 refresh token（改密碼時保留目前裝置）。 */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update RefreshToken t set t.revokedAt = :now "
            + "where t.user = :user and t.revokedAt is null and t.tokenHash <> :keepTokenHash")
    int revokeAllByUserExcept(@Param("user") User user,
                              @Param("keepTokenHash") String keepTokenHash,
                              @Param("now") Instant now);
}
