import { useEffect, useRef, useState } from 'react'
import type { Post, Station } from '../api'
import { ApiError, isLoggedIn, listStations, uploadPost } from '../api'
import PostCard from '../components/PostCard'

interface Props {
  onNeedLogin: () => void
  onUploaded: () => void
}

const ACCEPTED_TYPES = ['image/jpeg', 'image/png', 'image/webp']
const MAX_FILE_SIZE = 10 * 1024 * 1024

/**
 * 上傳頁：登入後選車站、選 1 張手機照片、寫一句話。
 * 後端 POST /api/posts 一次收 1 張；每人每站最多 1 張，超過回 400。
 */
export default function UploadPage({ onNeedLogin, onUploaded }: Props) {
  const [stations, setStations] = useState<Station[]>([])
  const [stationId, setStationId] = useState('')
  const [stationQuery, setStationQuery] = useState('')
  const [caption, setCaption] = useState('')
  const [files, setFiles] = useState<File[]>([])
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [done, setDone] = useState('')
  const [uploadedPost, setUploadedPost] = useState<Post | null>(null)
  const albumInputRef = useRef<HTMLInputElement>(null)
  const cameraInputRef = useRef<HTMLInputElement>(null)

  useEffect(() => {
    listStations()
      .then(setStations)
      .catch((e) => setError(e instanceof ApiError ? e.message : '載入車站失敗，請確認後端已啟動（Port 8083）'))
  }, [])

  function handleFiles(list: FileList | null) {
    if (!list) return
    const picked = [...list]
    if (picked.length > 1) {
      setError('每個車站只能上傳一張照片，請重新選擇')
      return
    }
    const bad = picked.find((f) => !ACCEPTED_TYPES.includes(f.type) || f.size > MAX_FILE_SIZE)
    if (bad) {
      setError('只收 JPG、PNG、WebP，單張上限 10MB')
      return
    }
    setError('')
    setFiles(picked)
  }

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    if (!isLoggedIn()) {
      onNeedLogin()
      return
    }
    if (!stationId) {
      setError('請先選一個車站')
      return
    }
    if (files.length === 0) {
      setError('請選一張照片')
      return
    }
    setBusy(true)
    setError('')
    setDone('')
    setUploadedPost(null)
    try {
      const post = await uploadPost(Number(stationId), caption, files)
      setUploadedPost(post)
      setDone(`上傳成功！一篇貼文共 ${files.length} 張照片，會以「${post.username}」的名義顯示：`)
      setFiles([])
      setCaption('')
    } catch (err) {
      setError(err instanceof ApiError ? err.message : '上傳失敗，請再試一次')
    } finally {
      setBusy(false)
    }
  }

  if (!isLoggedIn()) {
    return (
      <div>
        <p>上傳照片要先登入。</p>
        <button type="button" onClick={onNeedLogin}>
          去登入
        </button>
      </div>
    )
  }

  return (
    <form className="upload-form" onSubmit={handleSubmit}>
      <h2>上傳照片</h2>
      <label>
        車站
        <input
          type="search"
          value={stationQuery}
          placeholder="搜尋車站：站名、路線或代碼（例如 101、淡水、R03）"
          aria-label="搜尋車站"
          onChange={(e) => setStationQuery(e.target.value)}
        />
        <select value={stationId} onChange={(e) => setStationId(e.target.value)} aria-label="選擇車站">
          <option value="">請選擇車站</option>
          {stations
            .filter((s) => {
              const q = stationQuery.trim().toLowerCase()
              if (!q) return true
              return (
                s.name.toLowerCase().includes(q) ||
                s.line.toLowerCase().includes(q) ||
                s.code.toLowerCase().includes(q)
              )
            })
            .map((s) => (
              <option key={s.id} value={s.id}>
                {s.name}（{s.line} {s.code}）
              </option>
            ))}
        </select>
      </label>
      <div className="photo-picker">
        <span className="field-label">照片（1 張，JPG / PNG / WebP，單張上限 10MB）</span>
        {/* 相簿：不帶 capture，手機會開相簿選圖；拍照：capture 強制後鏡頭。分開兩個入口。 */}
        <input
          ref={albumInputRef}
          className="visually-hidden"
          type="file"
          accept="image/jpeg,image/png,image/webp"
          aria-label="從相簿選照片"
          onChange={(e) => {
            handleFiles(e.target.files)
            e.target.value = ''
          }}
        />
        <input
          ref={cameraInputRef}
          className="visually-hidden"
          type="file"
          accept="image/jpeg,image/png,image/webp"
          capture="environment"
          aria-label="拍照上傳"
          onChange={(e) => {
            handleFiles(e.target.files)
            e.target.value = ''
          }}
        />
        <div className="photo-picker-buttons">
          <button type="button" className="picker-button primary" onClick={() => albumInputRef.current?.click()}>
            🖼 從相簿選
          </button>
          <button type="button" className="picker-button" onClick={() => cameraInputRef.current?.click()}>
            📷 拍照
          </button>
        </div>
      </div>
      {files.length > 0 && (
        <div className="photo-previews">
          {files.map((f) => (
            <img key={f.name} src={URL.createObjectURL(f)} alt={f.name} />
          ))}
        </div>
      )}
      {files.length > 0 && (
        <ul className="file-list">
          {files.map((f) => (
            <li key={f.name}>
              {f.name}（{(f.size / 1024 / 1024).toFixed(1)} MB）
            </li>
          ))}
        </ul>
      )}
      <label>
        一句話（可不填）
        <input
          type="text"
          value={caption}
          maxLength={200}
          placeholder="例如：台北車站的黃昏"
          onChange={(e) => setCaption(e.target.value)}
        />
      </label>
      <p className="page-hint">每個車站只能上傳一張照片；每人每站最多 1 張，超過後端會擋下。貼文會顯示你的帳號，讓大家知道是誰上傳的。</p>
      <button type="submit" className="submit-button" disabled={busy}>
        {busy ? '上傳中…' : '上傳'}
      </button>
      {error && <p className="error">{error}</p>}
      {done && <p className="success">{done}</p>}
      {uploadedPost && (
        <>
          <PostCard post={uploadedPost} onChanged={setUploadedPost} onNeedLogin={onNeedLogin} />
          <button type="button" onClick={onUploaded}>
            去動態牆看
          </button>
        </>
      )}
    </form>
  )
}
