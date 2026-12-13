import { useState } from 'react'
import type { Post } from '../api'
import {
  ApiError,
  deletePost,
  getUsername,
  isLoggedIn,
  likePost,
  ratePost,
  reportPost,
  resolvePhotoUrl,
  updateCaption,
} from '../api'

interface Props {
  post: Post
  onChanged: (post: Post) => void
  onNeedLogin: () => void
  /** 刪除成功後通知上層把卡片從清單移除（沒傳就只顯示已刪除訊息）。 */
  onDeleted?: (postId: number) => void
}

const REPORT_REASONS = [
  { value: 'SPAM', label: '垃圾廣告' },
  { value: 'INAPPROPRIATE', label: '不當內容' },
  { value: 'COPYRIGHT', label: '侵犯版權' },
  { value: 'OTHER', label: '其他' },
]

/** 一篇貼文的卡片：照片（既有 2 張舊貼文可切換）、車站、作者、按讚、評 1-10 分。 */
export default function PostCard({ post, onChanged, onNeedLogin, onDeleted }: Props) {
  const [photoIndex, setPhotoIndex] = useState(0)
  const [myScore, setMyScore] = useState<number | null>(post.myScore ?? null)
  const [editing, setEditing] = useState(false)
  const [captionDraft, setCaptionDraft] = useState(post.caption ?? '')
  const [reporting, setReporting] = useState(false)
  const [reportReason, setReportReason] = useState('SPAM')
  const [notice, setNotice] = useState('')
  const [deleted, setDeleted] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function handleLike() {
    if (!isLoggedIn()) {
      onNeedLogin()
      return
    }
    setBusy(true)
    setError('')
    try {
      const res = await likePost(post.id)
      onChanged({ ...post, likeCount: res.likeCount, likedByMe: res.liked })
    } catch (e) {
      setError(e instanceof ApiError ? e.message : '按讚失敗，請再試一次')
    } finally {
      setBusy(false)
    }
  }

  async function handleRate(score: number) {
    if (!isLoggedIn()) {
      onNeedLogin()
      return
    }
    setBusy(true)
    setError('')
    try {
      const res = await ratePost(post.id, score)
      setMyScore(score)
      onChanged({ ...post, averageRating: res.averageRating, ratingCount: res.ratingCount })
    } catch (e) {
      setError(e instanceof ApiError ? e.message : '評分失敗，請再試一次')
    } finally {
      setBusy(false)
    }
  }

  const isMine = getUsername() === post.username

  async function handleSaveCaption() {
    setBusy(true)
    setError('')
    try {
      const updated = await updateCaption(post.id, captionDraft.trim())
      onChanged(updated)
      setEditing(false)
    } catch (e) {
      setError(e instanceof ApiError ? e.message : '編輯失敗，請再試一次')
    } finally {
      setBusy(false)
    }
  }

  async function handleDelete() {
    if (!window.confirm('確定要刪除這篇貼文嗎？照片也會一起刪除，無法復原。')) return
    setBusy(true)
    setError('')
    try {
      await deletePost(post.id)
      setDeleted(true)
      onDeleted?.(post.id)
    } catch (e) {
      setError(e instanceof ApiError ? e.message : '刪除失敗，請再試一次')
    } finally {
      setBusy(false)
    }
  }

  async function handleReport() {
    setBusy(true)
    setError('')
    try {
      const res = await reportPost(post.id, reportReason)
      setReporting(false)
      setNotice(res.hidden ? '已檢舉，這篇貼文已被隱藏待審核' : '已檢舉，管理員會審核')
    } catch (e) {
      if (e instanceof ApiError && e.status === 409) {
        setReporting(false)
        setNotice('你已經檢舉過這篇貼文了')
      } else {
        setError(e instanceof ApiError ? e.message : '檢舉失敗，請再試一次')
      }
    } finally {
      setBusy(false)
    }
  }

  if (deleted) return <p className="post-hint">貼文已刪除。</p>

  // 新貼文 1 張，既有 2 張舊貼文相容；舊資料沒有 photos 時退回單張 photoUrl。
  const photos =
    post.photos && post.photos.length > 0
      ? post.photos
      : [{ photoUrl: post.photoUrl, thumbnailUrl: post.thumbnailUrl }]
  const index = Math.min(photoIndex, photos.length - 1)
  const current = photos[index]
  const img = resolvePhotoUrl(current.thumbnailUrl ?? current.photoUrl)

  const timeLabel = new Date(post.createdAt).toLocaleString('zh-TW', {
    month: 'numeric',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  })

  return (
    <article className="post-card">
      <span className="post-author-avatar" aria-hidden="true">
        {post.username.charAt(0).toUpperCase()}
      </span>
      <div className="post-main">
        <div className="post-head">
          <span className="post-author-line">
            由 <strong>{post.username}</strong> 上傳
            {isMine && <span className="post-author-mine">你上傳的</span>}
            {post.hidden && <span className="post-hidden-badge">已被審核隱藏</span>}
          </span>
          <span className="post-handle">@{post.username}</span>
          <span className="post-time">· {timeLabel}</span>
        </div>
        <p className="post-station">
          <span className="station-tag">📍 {post.stationName}站</span>
        </p>
        {editing ? (
          <div className="caption-editor">
            <label>
              貼文說明
              <textarea
                value={captionDraft}
                onChange={(e) => setCaptionDraft(e.target.value)}
                maxLength={500}
                rows={2}
              />
            </label>
            <div className="caption-editor-actions">
              <button type="button" onClick={handleSaveCaption} disabled={busy}>
                儲存說明
              </button>
              <button
                type="button"
                onClick={() => {
                  setCaptionDraft(post.caption ?? '')
                  setEditing(false)
                }}
                disabled={busy}
              >
                取消
              </button>
            </div>
          </div>
        ) : (
          post.caption && <p className="post-caption">{post.caption}</p>
        )}
        {img ? (
          <a className="post-photo" href={resolvePhotoUrl(current.photoUrl)} target="_blank" rel="noreferrer">
            <img src={img} alt={post.caption ?? post.stationName} loading="lazy" />
          </a>
        ) : (
          <div className="post-no-photo">照片無法顯示</div>
        )}
        {photos.length > 1 && (
          <div className="photo-switcher">
            <button
              type="button"
              aria-label="上一張照片"
              onClick={() => setPhotoIndex((index - 1 + photos.length) % photos.length)}
            >
              ‹
            </button>
            <span>
              {index + 1} / {photos.length}
            </span>
            <button
              type="button"
              aria-label="下一張照片"
              onClick={() => setPhotoIndex((index + 1) % photos.length)}
            >
              ›
            </button>
          </div>
        )}
        <div className="post-stats">
          <span className="stat-rating">
            ★ {post.averageRating === null ? '尚未評分' : `${post.averageRating.toFixed(1)} 分`}
          </span>
          <span>（{post.ratingCount} 人評分）</span>
          <span className="stat-likes">♥ {post.likeCount}</span>
        </div>
        <div className="post-actions">
          <button
            type="button"
            className={post.likedByMe ? 'like-button liked' : 'like-button'}
            onClick={handleLike}
            disabled={busy}
            aria-label={post.likedByMe ? '取消按讚' : '按讚'}
            aria-pressed={Boolean(post.likedByMe)}
          >
            <span aria-hidden="true">♥</span> {post.likedByMe ? '已按讚' : '按讚'}
          </button>
          <span className="rate-label">評分</span>
          <span className="rate-buttons">
            {[1, 2, 3, 4, 5, 6, 7, 8, 9, 10].map((n) => (
              <button
                key={n}
                type="button"
                className={myScore === n ? 'selected' : ''}
                onClick={() => handleRate(n)}
                disabled={busy}
              >
                {n}
              </button>
            ))}
          </span>
        </div>
        {myScore !== null && <p className="post-hint">你給了 {myScore} 分（再評一次可改分數）</p>}
        <div className="post-manage">
          {isMine ? (
            <>
              <button type="button" onClick={() => setEditing(true)} disabled={busy || editing}>
                編輯說明
              </button>
              <button type="button" className="danger-button" onClick={handleDelete} disabled={busy}>
                刪除貼文
              </button>
            </>
          ) : (
            <button
              type="button"
              onClick={() => {
                if (!isLoggedIn()) onNeedLogin()
                else setReporting((v) => !v)
              }}
              disabled={busy}
            >
              檢舉
            </button>
          )}
        </div>
        {reporting && (
          <div className="report-form">
            <label>
              檢舉理由
              <select value={reportReason} onChange={(e) => setReportReason(e.target.value)}>
                {REPORT_REASONS.map((r) => (
                  <option key={r.value} value={r.value}>
                    {r.label}
                  </option>
                ))}
              </select>
            </label>
            <button type="button" onClick={handleReport} disabled={busy}>
              送出檢舉
            </button>
          </div>
        )}
        {notice && <p className="post-hint">{notice}</p>}
        {error && <p className="error">{error}</p>}
      </div>
    </article>
  )
}
