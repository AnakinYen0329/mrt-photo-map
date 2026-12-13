import { useCallback, useEffect, useState } from 'react'
import type { FeedSort, Post } from '../api'
import { ApiError, getFeed } from '../api'
import PostCard from '../components/PostCard'

interface Props {
  onNeedLogin: () => void
}

/** 動態牆頁：最新/最高分/最多讚排序，分頁載入。 */
export default function FeedPage({ onNeedLogin }: Props) {
  const [posts, setPosts] = useState<Post[]>([])
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(1)
  const [totalElements, setTotalElements] = useState(0)
  const [loading, setLoading] = useState(true)
  const [loadingMore, setLoadingMore] = useState(false)
  const [error, setError] = useState('')
  const [sort, setSort] = useState<FeedSort>('latest')

  const loadPage = useCallback(async (p: number, append: boolean, sortBy: FeedSort = sort) => {
    if (append) setLoadingMore(true)
    else setLoading(true)
    setError('')
    try {
      const res = await getFeed(p, 20, sortBy)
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
  }, [sort])

  useEffect(() => {
    loadPage(0, false)
  }, [loadPage])

  function updatePost(updated: Post) {
    setPosts((prev) => prev.map((p) => (p.id === updated.id ? updated : p)))
  }

  function removePost(postId: number) {
    setPosts((prev) => prev.filter((p) => p.id !== postId))
    setTotalElements((n) => Math.max(0, n - 1))
  }

  function changeSort(next: FeedSort) {
    if (next === sort) return
    setSort(next)
    setPosts([])
    void loadPage(0, false, next)
  }

  if (loading) return <p>載入動態牆中…</p>
  if (error) return <p className="error">{error}</p>

  return (
    <div>
      <div className="feed-sort" role="tablist" aria-label="動態牆排序">
        {(
          [
            { value: 'latest', label: '最新' },
            { value: 'top', label: '最高分' },
            { value: 'likes', label: '最多讚' },
          ] as { value: FeedSort; label: string }[]
        ).map((option) => (
          <button
            key={option.value}
            type="button"
            role="tab"
            aria-selected={sort === option.value}
            className={sort === option.value ? 'sort-tab active' : 'sort-tab'}
            onClick={() => changeSort(option.value)}
          >
            {option.label}
          </button>
        ))}
      </div>
      <p className="page-hint">共 {totalElements} 張照片。</p>
      {posts.length === 0 && <p>還沒有人上傳照片，快來當第一個！</p>}
      {posts.map((p) => (
        <PostCard key={p.id} post={p} onChanged={updatePost} onNeedLogin={onNeedLogin} onDeleted={removePost} />
      ))}
      {page + 1 < totalPages && (
        <button type="button" className="load-more" onClick={() => loadPage(page + 1, true)} disabled={loadingMore}>
          {loadingMore ? '載入中…' : '載入更多'}
        </button>
      )}
    </div>
  )
}
