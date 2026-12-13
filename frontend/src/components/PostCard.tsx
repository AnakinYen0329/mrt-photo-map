import { useState } from 'react'
import type { Post } from '../api'
import { ApiError, getUsername, isLoggedIn, likePost, ratePost, resolvePhotoUrl } from '../api'

interface Props {
  post: Post
  onChanged: (post: Post) => void
  onNeedLogin: () => void
}

/** 一篇貼文的卡片：照片（1-2 張可切換）、車站、作者、按讚、評 1-10 分。 */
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

  // 第 6 步起一篇可帶 1-2 張；舊資料沒有 photos 時退回單張 photoUrl。
  const photos =
    post.photos && post.photos.length > 0
      ? post.photos
      : [{ photoUrl: post.photoUrl, thumbnailUrl: post.thumbnailUrl }]
  const index = Math.min(photoIndex, photos.length - 1)
  const current = photos[index]
  const img = resolvePhotoUrl(current.thumbnailUrl ?? current.photoUrl)

  return (
    <article className="post-card">
      {img ? (
        <a href={resolvePhotoUrl(current.photoUrl)} target="_blank" rel="noreferrer">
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
      <div className="post-body">
        <div className="post-author">
          <span className="post-author-avatar" aria-hidden="true">
            {post.username.charAt(0).toUpperCase()}
          </span>
          <span>
            由 <strong>{post.username}</strong> 上傳
            {getUsername() === post.username && <span className="post-author-mine">你上傳的</span>}
          </span>
        </div>
        <div className="post-meta">
          <strong>{post.stationName}</strong>
          <span className="post-time"> · {new Date(post.createdAt).toLocaleString('zh-TW')}</span>
        </div>
        {post.caption && <p className="post-caption">{post.caption}</p>}
        <div className="post-stats">
          <span>★ {post.averageRating === null ? '尚未評分' : `${post.averageRating.toFixed(1)} 分`}</span>
          <span>（{post.ratingCount} 人評分）</span>
          <span> · ♥ {post.likeCount}</span>
        </div>
        <div className="post-actions">
          <button type="button" onClick={handleLike} disabled={busy}>
            ♥ 按讚
          </button>
          <span className="rate-label">評分：</span>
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
