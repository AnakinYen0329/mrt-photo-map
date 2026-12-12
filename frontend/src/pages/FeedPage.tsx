import { useCallback, useEffect, useState } from 'react'
import type { Post } from '../api'
import { ApiError, getFeed } from '../api'
import PostCard from '../components/PostCard'

interface Props {
  onNeedLogin: () => void
}

/** 動態牆頁：最新貼文在前，分頁載入。 */
export default function FeedPage({ onNeedLogin }: Props) {
  const [posts, setPosts] = useState<Post[]>([])
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(1)
  const [totalElements, setTotalElements] = useState(0)
  const [loading, setLoading] = useState(true)
  const [loadingMore, setLoadingMore] = useState(false)
  const [error, setError] = useState('')

  const loadPage = useCallback(async (p: number, append: boolean) => {
    if (append) setLoadingMore(true)
    else setLoading(true)
    setError('')
    try {
      const res = await getFeed(p, 20)
      setPosts((prev) => (append ? [...prev, ...res.content] : res.content))
      setPage(res.page)
      setTotalPages(res.totalPages)
      setTotalElements(res.totalElements)
    } catch (e) {
      setError(e instanceof ApiError ? e.message : '載入動態牆失敗，請確認後端已啟動（Port 8083）')
    } finally {
      setLoading(false)
      setLoadingMore(false)
    }
  }, [])

  useEffect(() => {
    loadPage(0, false)
  }, [loadPage])

  function updatePost(updated: Post) {
    setPosts((prev) => prev.map((p) => (p.id === updated.id ? updated : p)))
  }

  if (loading) return <p>載入動態牆中…</p>
  if (error) return <p className="error">{error}</p>

  return (
    <div>
      <p className="page-hint">最新照片在前，共 {totalElements} 張。</p>
      {posts.length === 0 && <p>還沒有人上傳照片，快來當第一個！</p>}
      {posts.map((p) => (
        <PostCard key={p.id} post={p} onChanged={updatePost} onNeedLogin={onNeedLogin} />
      ))}
      {page + 1 < totalPages && (
        <button type="button" className="load-more" onClick={() => loadPage(page + 1, true)} disabled={loadingMore}>
          {loadingMore ? '載入中…' : '載入更多'}
        </button>
      )}
    </div>
  )
}
