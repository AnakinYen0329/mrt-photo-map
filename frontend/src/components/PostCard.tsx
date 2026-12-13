import { useState } from 'react'
import type { Post } from '../api'
import { ApiError, getUsername, isLoggedIn, likePost, ratePost, resolvePhotoUrl } from '../api'

interface Props {
  post: Post
  onChanged: (post: Post) => void
  onNeedLogin: () => void
}

/** 一篇貼文的卡片：照片（既有 2 張舊貼文可切換）、車站、作者、按讚、評 1-10 分。 */
export default function PostCard({ post, onChanged, onNeedLogin }: Props) {
  const [photoIndex, setPhotoIndex] = useState(0)
  const [myScore, setMyScore] = useState<number | null>(null)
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
      onChanged({ ...post, likeCount: res.likeCount })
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
            {getUsername() === post.username && <span className="post-author-mine">你上傳的</span>}
          </span>
          <span className="post-handle">@{post.username}</span>
          <span className="post-time">· {timeLabel}</span>
        </div>
        <p className="post-station">
          <span className="station-tag">📍 {post.stationName}站</span>
        </p>
        {post.caption && <p className="post-caption">{post.caption}</p>}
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
          <button type="button" className="like-button" onClick={handleLike} disabled={busy} aria-label="按讚">
            <span aria-hidden="true">♥</span> 按讚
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
        {error && <p className="error">{error}</p>}
      </div>
    </article>
  )
}
