import { useState } from 'react'
import './index.css'
import { clearSession, getUsername, isLoggedIn } from './api'
import AuthPage from './pages/AuthPage'
import FeedPage from './pages/FeedPage'
import MapPage from './pages/MapPage'
import ProfilePage from './pages/ProfilePage'
import UploadPage from './pages/UploadPage'

type View = 'map' | 'feed' | 'upload' | 'profile' | 'auth'

const VIEW_TITLES: Record<View, string> = {
  map: '地圖',
  feed: '動態牆',
  upload: '上傳照片',
  profile: '個人頁',
  auth: '登入／註冊',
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
}

export default function App() {
  const [view, setView] = useState<View>('map')
  const [username, setUsername] = useState<string | null>(getUsername())

  function goAuth() {
    setView('auth')
  }

  function handleAuthDone() {
    setUsername(getUsername())
    setView('feed')
  }

  function handleLogout() {
    clearSession()
    setUsername(null)
    setView('map')
  }

  const navItems: { view: View; label: string; icon: string }[] = [
    { view: 'feed', label: '動態牆', icon: ICONS.feed },
    { view: 'map', label: '地圖', icon: ICONS.map },
    { view: 'upload', label: '上傳照片', icon: ICONS.upload },
    { view: 'profile', label: '個人頁', icon: ICONS.profile },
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
        <main className="app-main">
          {view === 'map' && <MapPage onNeedLogin={goAuth} />}
          {view === 'feed' && <FeedPage onNeedLogin={goAuth} />}
          {view === 'upload' && <UploadPage onNeedLogin={goAuth} onUploaded={() => setView('feed')} />}
          {view === 'profile' && <ProfilePage onNeedLogin={goAuth} />}
          {view === 'auth' && <AuthPage onDone={handleAuthDone} />}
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
