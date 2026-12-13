package com.yensf.mrtmap.repository;

import com.yensf.mrtmap.model.AuthToken;
import com.yensf.mrtmap.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface AuthTokenRepository extends JpaRepository<AuthToken, Long> {

    Optional<AuthToken> findByTokenHashAndType(String tokenHash, AuthToken.Type type);

    /**
     * 作廢某用戶同類型尚未使用的 token（新發 token 前呼叫，舊連結立即失效）。
     * bulk update 繞過 persistence context，flushAutomatically 先把待寫入變更送出，
     * clearAutomatically 避免之後讀到舊的 entity 狀態。
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update AuthToken t set t.usedAt = :now "
            + "where t.user = :user and t.type = :type and t.usedAt is null")
    int invalidateUnused(@Param("user") User user,
                         @Param("type") AuthToken.Type type,
                         @Param("now") Instant now);
}
