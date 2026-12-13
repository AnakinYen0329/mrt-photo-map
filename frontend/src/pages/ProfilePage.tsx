import { useEffect, useState } from 'react'
import type { MeResponse, Post, Profile } from '../api'
import {
  ApiError,
  bindEmail,
  changePassword,
  getMe,
  getProfile,
  getUsername,
  isLoggedIn,
  resendVerification,
} from '../api'
import FollowButton from '../components/FollowButton'
import PasswordField from '../components/PasswordField'
import PostCard from '../components/PostCard'

interface Props {
  onNeedLogin: () => void
}

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

/**
 * 個人頁（需登入）：帳號設定（email/驗證狀態/綁定/改密碼）＋
 * 自己的貼文、追蹤的車站、追蹤車站的最新照片，三區分清楚。
 * 帳號資料載入失敗不影響原三區；沒有貼文或沒追蹤車站時顯示空狀態說明，不是錯誤畫面。
 */
export default function ProfilePage({ onNeedLogin }: Props) {
  const [profile, setProfile] = useState<Profile | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [me, setMe] = useState<MeResponse | null>(null)
  const [meError, setMeError] = useState('')

  // 綁定 email
  const [bindEmailValue, setBindEmailValue] = useState('')
  const [bindTouched, setBindTouched] = useState(false)
  const [bindMessage, setBindMessage] = useState('')
  const [bindBusy, setBindBusy] = useState(false)

  // 重寄驗證信
  const [resendMessage, setResendMessage] = useState('')

  // 改密碼
  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [passwordTouched, setPasswordTouched] = useState(false)
  const [passwordMessage, setPasswordMessage] = useState('')
  const [passwordError, setPasswordError] = useState('')
  const [passwordBusy, setPasswordBusy] = useState(false)

  useEffect(() => {
    if (!isLoggedIn()) {
      setLoading(false)
      return
    }
    getProfile()
      .then(setProfile)
      .catch((e) => setError(e instanceof ApiError ? e.message : '載入個人頁失敗，請確認後端已啟動（Port 8083）'))
      .finally(() => setLoading(false))
    // 帳號資料獨立載入，失敗只影響帳號設定區
    getMe()
      .then(setMe)
      .catch(() => setMeError('帳號資料載入失敗，請稍後再試'))
  }, [])

  function updateMyPost(updated: Post) {
    setProfile((prev) =>
      prev ? { ...prev, myPosts: prev.myPosts.map((p) => (p.id === updated.id ? updated : p)) } : prev,
    )
  }

  function updateFollowedPost(updated: Post) {
    setProfile((prev) =>
      prev
        ? {
            ...prev,
            followedStationPosts: prev.followedStationPosts.map((p) => (p.id === updated.id ? updated : p)),
          }
        : prev,
    )
  }

  function removeMyPost(postId: number) {
    setProfile((prev) =>
      prev ? { ...prev, myPosts: prev.myPosts.filter((p) => p.id !== postId) } : prev,
    )
  }

  function removeFollowedPost(postId: number) {
    setProfile((prev) =>
      prev
        ? { ...prev, followedStationPosts: prev.followedStationPosts.filter((p) => p.id !== postId) }
        : prev,
    )
  }

  function handleUnfollowed(stationName: string) {
    setProfile((prev) =>
      prev
        ? {
            ...prev,
            followedStations: prev.followedStations.filter((s) => s.stationName !== stationName),
            followedStationPosts: prev.followedStationPosts.filter((p) => p.stationName !== stationName),
          }
        : prev,
    )
  }

  async function handleResend() {
    setResendMessage('')
    try {
      await resendVerification()
      setResendMessage('驗證信已重寄，請去信箱查看（沒收到請看垃圾信件匣）')
    } catch (err) {
      if (err instanceof ApiError && err.status === 429) setResendMessage('重寄太頻繁，請稍後再試')
      else setResendMessage(err instanceof ApiError ? err.message : '重寄失敗，請再試一次')
    }
  }

  const bindEmailError = EMAIL_PATTERN.test(bindEmailValue.trim()) ? '' : '請輸入正確的 email 格式'

  async function handleBindEmail(e: React.FormEvent) {
    e.preventDefault()
    setBindTouched(true)
    if (bindEmailError) return
    setBindBusy(true)
    setBindMessage('')
    try {
      const updated = await bindEmail(bindEmailValue.trim())
      setMe((prev) => (prev ? { ...prev, email: updated.email, emailVerified: updated.emailVerified } : prev))
      setBindEmailValue('')
      setBindTouched(false)
      setBindMessage(
        updated.emailVerified
          ? 'Email 已綁定並驗證完成'
          : '驗證信已寄出，請去信箱點連結完成驗證（沒收到請看垃圾信件匣）',
      )
    } catch (err) {
      if (err instanceof ApiError && err.status === 409) setBindMessage('這個 email 已經有人用了，換一個試試')
      else setBindMessage(err instanceof ApiError ? err.message : '綁定失敗，請再試一次')
    } finally {
      setBindBusy(false)
    }
  }

  const newPasswordError = newPassword.length < 8 ? '密碼至少 8 個字元' : ''

  async function handleChangePassword(e: React.FormEvent) {
    e.preventDefault()
    setPasswordTouched(true)
    setPasswordMessage('')
    setPasswordError('')
    if (!currentPassword) {
      setPasswordError('請輸入目前密碼')
      return
    }
    if (newPasswordError) return
    setPasswordBusy(true)
    try {
      await changePassword(currentPassword, newPassword)
      setCurrentPassword('')
      setNewPassword('')
      setPasswordTouched(false)
      setPasswordMessage('密碼已更新')
    } catch (err) {
      if (err instanceof ApiError && err.status === 401) setPasswordError('目前密碼錯誤')
      else setPasswordError(err instanceof ApiError ? err.message : '改密碼失敗，請再試一次')
    } finally {
      setPasswordBusy(false)
    }
  }

  if (!isLoggedIn()) {
    return (
      <div className="profile-page">
        <h2>個人頁</h2>
        <p>登入後可以在這裡回看自己上傳的貼文，和追蹤車站的最新照片。</p>
        <button type="button" onClick={onNeedLogin}>
          去登入／註冊
        </button>
      </div>
    )
  }

  const displayName = profile?.username ?? me?.username ?? getUsername() ?? ''

  return (
    <div className="profile-page">
      <h2>{displayName} 的個人頁</h2>

      <section className="profile-section account-settings">
        <h3>帳號設定</h3>
        {meError && <p className="error account-error">{meError}</p>}
        {!me && !meError && <p className="auth-note">載入帳號資料中…</p>}
        {me && (
          <div className="account-rows">
            <p className="account-row">
              <span className="account-label">Email</span>
              {me.email ? (
                <>
                  <span>{me.email}</span>
                  <span className={me.emailVerified ? 'badge badge-verified' : 'badge badge-unverified'}>
                    {me.emailVerified ? '已驗證' : '尚未驗證'}
                  </span>
                </>
              ) : (
                <span>尚未綁定 email</span>
              )}
            </p>
            {me.email && !me.emailVerified && (
              <div className="account-action">
                <button type="button" className="secondary-button" onClick={handleResend}>
                  重寄驗證信
                </button>
                {resendMessage && <p className="auth-note">{resendMessage}</p>}
              </div>
            )}
            {!me.email && (
              <form className="account-form" onSubmit={handleBindEmail} noValidate>
                <p className="auth-note">綁定 email 後才能驗證帳號，使用上傳、按讚、評分與追蹤功能。</p>
                <div className="field">
                  <label htmlFor="bind-email">Email</label>
                  <input
                    id="bind-email"
                    type="email"
                    value={bindEmailValue}
                    onChange={(e) => setBindEmailValue(e.target.value)}
                    onBlur={() => setBindTouched(true)}
                    autoComplete="email"
                    aria-invalid={bindTouched && bindEmailError ? true : undefined}
                    aria-describedby={bindTouched && bindEmailError ? 'bind-email-error' : undefined}
                  />
                  {bindTouched && bindEmailError && (
                    <p className="field-error" id="bind-email-error" role="alert">
                      {bindEmailError}
                    </p>
                  )}
                </div>
                <button type="submit" className="secondary-button" disabled={bindBusy}>
                  {bindBusy ? '處理中…' : '綁定 email'}
                </button>
              </form>
            )}
            {bindMessage && <p className="auth-note">{bindMessage}</p>}
          </div>
        )}

        <form className="account-form" onSubmit={handleChangePassword} noValidate>
          <h4>改密碼</h4>
          <PasswordField
            id="current-password"
            label="目前密碼"
            value={currentPassword}
            onChange={setCurrentPassword}
            autoComplete="current-password"
          />
          <PasswordField
            id="new-password"
            label="新密碼（至少 8 個字元）"
            value={newPassword}
            onChange={setNewPassword}
            onBlur={() => setPasswordTouched(true)}
            error={passwordTouched ? newPasswordError : ''}
            autoComplete="new-password"
            showStrength
          />
          <button type="submit" className="secondary-button" disabled={passwordBusy}>
            {passwordBusy ? '處理中…' : '更新密碼'}
          </button>
          {passwordMessage && <p className="success">{passwordMessage}</p>}
          {passwordError && (
            <p className="error account-error" role="alert">
              {passwordError}
            </p>
          )}
        </form>
      </section>

      {loading && <p>載入個人頁中…</p>}
      {!loading && error && <p className="error">{error}</p>}
      {!loading && !error && !profile && <p className="error">載入個人頁失敗</p>}

      {profile && (
        <>
          <section className="profile-section">
            <h3>我上傳的貼文</h3>
            {profile.myPosts.length === 0 ? (
              <p className="empty-state">你還沒有上傳過照片，到「上傳照片」分享第一張吧。</p>
            ) : (
              profile.myPosts.map((p) => (
                <PostCard key={p.id} post={p} onChanged={updateMyPost} onNeedLogin={onNeedLogin} onDeleted={removeMyPost} />
              ))
            )}
          </section>

          <section className="profile-section">
            <h3>我追蹤的車站</h3>
            {profile.followedStations.length === 0 ? (
              <p className="empty-state">你還沒有追蹤任何車站，到地圖點一個車站，按「追蹤」就會出現在這裡。</p>
            ) : (
              <ul className="followed-stations">
                {profile.followedStations.map((s) => (
                  <li key={s.stationId}>
                    <strong>{s.stationName}</strong>
                    <span>
                      {' '}
                      · {s.line} · {s.code}
                    </span>{' '}
                    <FollowButton
                      stationId={s.stationId}
                      stationName={s.stationName}
                      following
                      onChanged={(following) => {
                        if (!following) handleUnfollowed(s.stationName)
                      }}
                      onNeedLogin={onNeedLogin}
                    />
                  </li>
                ))}
              </ul>
            )}
          </section>

          <section className="profile-section">
            <h3>追蹤車站的最新照片</h3>
            {profile.followedStations.length === 0 ? (
              <p className="empty-state">追蹤車站後，這裡會顯示那些車站的最新照片。</p>
            ) : profile.followedStationPosts.length === 0 ? (
              <p className="empty-state">你追蹤的車站還沒有人上傳照片。</p>
            ) : (
              profile.followedStationPosts.map((p) => (
                <PostCard key={p.id} post={p} onChanged={updateFollowedPost} onNeedLogin={onNeedLogin} onDeleted={removeFollowedPost} />
              ))
            )}
          </section>
        </>
      )}
    </div>
  )
}
