import { useCallback, useEffect, useState } from 'react'
import './index.css'
import {
  ApiError,
  getEmailVerified,
  getMe,
  getUsername,
  isLoggedIn,
  logout,
  resendVerification,
} from './api'
import AdminPage from './pages/AdminPage'
import AuthPage from './pages/AuthPage'
import FeedPage from './pages/FeedPage'
import MapPage from './pages/MapPage'
import ProfilePage from './pages/ProfilePage'
import UploadPage from './pages/UploadPage'

type View = 'map' | 'feed' | 'upload' | 'profile' | 'auth' | 'admin'

const VIEW_TITLES: Record<View, string> = {
  map: '地圖',
  feed: '動態牆',
  upload: '上傳照片',
  profile: '個人頁',
  auth: '登入／註冊',
  admin: '審核',
}

function NavIcon({ path }: { path: string }) {
  return (
    <svg viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d={path} />
    </svg>
  )
}

const ICONS = {
  map: 'M9 4 3 6v14l6-2 6 2 6-2V4l-6 2-6-2Zm0 0v14m6-12v14',
  feed: 'M3 10.5 12 3l9 7.5V21h-6v-6H9v6H3z',
  upload: 'M12 5v14M5 12h14',
  profile: 'M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2M12 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8Z',
  auth: 'M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4M10 17l5-5-5-5M15 12H3',
  admin: 'M12 3l7 3v5c0 5-3.5 8-7 10-3.5-2-7-5-7-10V6z',
}

export default function App() {
  // 驗證/重設信連結（/?verifyToken=XXX、/?resetToken=XXX）：一進站就導到帳號頁處理
  const [authTokens] = useState(() => {
    const params = new URLSearchParams(window.location.search)
    return { verifyToken: params.get('verifyToken'), resetToken: params.get('resetToken') }
  })
  const [pendingAuthToken, setPendingAuthToken] = useState(authTokens)
  const [view, setView] = useState<View>(
    authTokens.verifyToken || authTokens.resetToken ? 'auth' : 'map',
  )
  const [username, setUsername] = useState<string | null>(getUsername())
  const [emailVerified, setEmailVerified] = useState<boolean | null>(getEmailVerified())
  const [resendMessage, setResendMessage] = useState('')
  const [isAdmin, setIsAdmin] = useState(false)
  const [serverWaking, setServerWaking] = useState(false)

  // token 已交給 AuthPage 後清掉網址參數，避免重新整理或分享網址時重複使用
  useEffect(() => {
    if (authTokens.verifyToken || authTokens.resetToken) {
      window.history.replaceState(null, '', window.location.pathname)
    }
  }, [authTokens])

  // 登入後跟後端校正 email 驗證狀態（失敗不擋使用；session 失效時同步登出狀態）
  const refreshMe = useCallback(() => {
    if (!isLoggedIn()) return
    getMe()
      .then((me) => {
        setUsername(me.username)
        setEmailVerified(me.emailVerified)
        setIsAdmin(Boolean(me.admin))
      })
      .catch(() => {
        if (!isLoggedIn()) {
          setUsername(null)
          setEmailVerified(null)
          setIsAdmin(false)
        }
      })
  }, [])

  useEffect(() => {
    refreshMe()
  }, [refreshMe])

  // 後端免費方案休眠喚醒提示：api.ts 請求超過 3 秒會發 mrt:api-slow 事件。
  useEffect(() => {
    function onSlow(event: Event) {
      setServerWaking(Boolean((event as CustomEvent<boolean>).detail))
    }
    window.addEventListener('mrt:api-slow', onSlow)
    return () => window.removeEventListener('mrt:api-slow', onSlow)
  }, [])

  function goAuth() {
    setPendingAuthToken({ verifyToken: null, resetToken: null })
    setView('auth')
  }

  function handleAuthDone() {
    setPendingAuthToken({ verifyToken: null, resetToken: null })
    setUsername(getUsername())
    setEmailVerified(getEmailVerified())
    setResendMessage('')
    setView('feed')
    refreshMe()
  }

  async function handleLogout() {
    await logout()
    setUsername(null)
    setEmailVerified(null)
    setIsAdmin(false)
    setResendMessage('')
    setView('map')
  }

  async function handleResendVerification() {
    setResendMessage('')
    try {
      await resendVerification()
      setResendMessage('驗證信已重寄，請去信箱查看（沒收到請看垃圾信件匣）')
    } catch (err) {
      if (err instanceof ApiError && err.status === 429) setResendMessage('重寄太頻繁，請稍後再試')
      else setResendMessage(err instanceof ApiError ? err.message : '重寄失敗，請再試一次')
    }
  }

  const navItems: { view: View; label: string; icon: string }[] = [
    { view: 'feed', label: '動態牆', icon: ICONS.feed },
    { view: 'map', label: '地圖', icon: ICONS.map },
    { view: 'upload', label: '上傳照片', icon: ICONS.upload },
    { view: 'profile', label: '個人頁', icon: ICONS.profile },
    ...(isAdmin ? [{ view: 'admin' as View, label: '審核', icon: ICONS.admin }] : []),
  ]

  return (
    <div className="app">
      <aside className="sidebar">
        <div className="brand" aria-label="捷運拍照地圖">
          <span className="brand-mark">M</span>
          <span className="brand-text">
            <strong>捷運拍照地圖</strong>
            <small>台北捷運 · 119 站</small>
          </span>
        </div>
        <nav className="side-nav" aria-label="主要導覽">
          {navItems.map((item) => (
            <button
              key={item.view}
              type="button"
              className={view === item.view ? 'nav-item active' : 'nav-item'}
              onClick={() => setView(item.view)}
              aria-current={view === item.view ? 'page' : undefined}
            >
              <NavIcon path={item.icon} />
              <span>{item.label}</span>
            </button>
          ))}
          {isLoggedIn() && username ? (
            <button type="button" className="nav-item" onClick={handleLogout}>
              <span className="nav-avatar" aria-hidden="true">{username.charAt(0).toUpperCase()}</span>
              <span>{username} · 登出</span>
            </button>
          ) : (
            <button
              type="button"
              className={view === 'auth' ? 'nav-item active' : 'nav-item'}
              onClick={goAuth}
            >
              <NavIcon path={ICONS.auth} />
              <span>登入／註冊</span>
            </button>
          )}
        </nav>
        <button type="button" className="compose-button" onClick={() => setView('upload')}>
          發照片
        </button>
        <p className="sidebar-note">在台北捷運每一站，拍一張照片，推廣台北捷運。</p>
      </aside>

      <div className="timeline">
        <header className="topbar">
          <span className="topbar-mark" aria-hidden="true">M</span>
          <div>
            <h1>{VIEW_TITLES[view]}</h1>
            <p>捷運拍照地圖</p>
          </div>
          {isLoggedIn() && username ? (
            <button type="button" className="topbar-user" onClick={handleLogout} title="登出">
              <span className="nav-avatar" aria-hidden="true">{username.charAt(0).toUpperCase()}</span>
              <span className="topbar-username">{username}</span>
            </button>
          ) : (
            <button type="button" className="topbar-login" onClick={goAuth}>
              登入
            </button>
          )}
        </header>
        {serverWaking && (
          <div className="wake-banner" role="status">
            <p>伺服器喚醒中…免費後端閒置後會休眠，首次開啟約需等 1 分鐘，請稍候。</p>
          </div>
        )}
        {isLoggedIn() && username && emailVerified === false && (
          <div className="verify-banner" role="status">
            <p>
              你的 email 尚未驗證，驗證信已寄出，請去信箱點連結完成驗證（沒收到請看垃圾信件匣）。
              上傳、按讚、評分與追蹤需先完成驗證。
            </p>
            <button type="button" className="secondary-button" onClick={handleResendVerification}>
              重寄驗證信
            </button>
            {resendMessage && <p className="verify-banner-message">{resendMessage}</p>}
          </div>
        )}
        <main className="app-main">
          {view === 'map' && <MapPage onNeedLogin={goAuth} />}
          {view === 'feed' && <FeedPage onNeedLogin={goAuth} />}
          {view === 'upload' && <UploadPage onNeedLogin={goAuth} onUploaded={() => setView('feed')} />}
          {view === 'profile' && <ProfilePage onNeedLogin={goAuth} />}
          {view === 'admin' && isAdmin && <AdminPage />}
          {view === 'auth' && (
            <AuthPage
              onDone={handleAuthDone}
              initialVerifyToken={pendingAuthToken.verifyToken}
              initialResetToken={pendingAuthToken.resetToken}
            />
          )}
        </main>
        <footer className="app-footer">
          <p>車站資料：臺北市資料大平臺「臺北捷運車站資料服務」。每人每站最多上傳 1 張照片，單張上限 10MB。</p>
        </footer>
      </div>

      <nav className="bottom-nav" aria-label="主要導覽">
        {navItems.map((item) => (
          <button
            key={item.view}
            type="button"
            className={view === item.view ? 'bottom-item active' : 'bottom-item'}
            onClick={() => setView(item.view)}
            aria-current={view === item.view ? 'page' : undefined}
            aria-label={item.label}
          >
            <NavIcon path={item.icon} />
            <span>{item.label}</span>
          </button>
        ))}
        {!isLoggedIn() && (
          <button
            type="button"
            className={view === 'auth' ? 'bottom-item active' : 'bottom-item'}
            onClick={goAuth}
            aria-label="登入／註冊"
          >
            <NavIcon path={ICONS.auth} />
            <span>登入</span>
          </button>
        )}
      </nav>
    </div>
  )
}
