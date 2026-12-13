import { useState } from 'react'
import './index.css'
import { clearSession, getUsername, isLoggedIn } from './api'
import AuthPage from './pages/AuthPage'
import FeedPage from './pages/FeedPage'
import MapPage from './pages/MapPage'
import ProfilePage from './pages/ProfilePage'
import UploadPage from './pages/UploadPage'

type View = 'map' | 'feed' | 'upload' | 'profile' | 'auth'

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

  return (
    <div className="app">
      <header className="app-header">
        <h1>🚇 捷運拍照地圖</h1>
        <p className="app-subtitle">在台北捷運每一站，拍一張照片，推廣台北捷運</p>
        <nav className="app-nav">
          <button type="button" className={view === 'map' ? 'active' : ''} onClick={() => setView('map')}>
            地圖
          </button>
          <button type="button" className={view === 'feed' ? 'active' : ''} onClick={() => setView('feed')}>
            動態牆
          </button>
          <button type="button" className={view === 'upload' ? 'active' : ''} onClick={() => setView('upload')}>
            上傳照片
          </button>
          <button type="button" className={view === 'profile' ? 'active' : ''} onClick={() => setView('profile')}>
            個人頁
          </button>
          {isLoggedIn() && username ? (
            <button type="button" onClick={handleLogout}>
              {username} · 登出
            </button>
          ) : (
            <button type="button" className={view === 'auth' ? 'active' : ''} onClick={goAuth}>
              登入／註冊
            </button>
          )}
        </nav>
      </header>
      <main className="app-main">
        {view === 'map' && <MapPage onNeedLogin={goAuth} />}
        {view === 'feed' && <FeedPage onNeedLogin={goAuth} />}
        {view === 'upload' && <UploadPage onNeedLogin={goAuth} onUploaded={() => setView('feed')} />}
        {view === 'profile' && <ProfilePage onNeedLogin={goAuth} />}
        {view === 'auth' && <AuthPage onDone={handleAuthDone} />}
      </main>
      <footer className="app-footer">
        <p>車站資料：臺北市資料大平臺「臺北捷運車站資料服務」。每人每站最多上傳 2 張照片，單張上限 10MB。</p>
      </footer>
    </div>
  )
}
