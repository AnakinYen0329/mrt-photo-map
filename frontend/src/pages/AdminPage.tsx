import { useCallback, useEffect, useState } from 'react'
import type { AdminReport } from '../api'
import { ApiError, adminHidePost, adminRestorePost, listAdminReports, resolvePhotoUrl } from '../api'

const REASON_LABELS: Record<string, string> = {
  SPAM: '垃圾廣告',
  INAPPROPRIATE: '不當內容',
  COPYRIGHT: '侵犯版權',
  OTHER: '其他',
}

const STATUS_LABELS: Record<string, string> = {
  PENDING: '待審核',
  DISMISSED: '已駁回',
  ACTIONED: '已下架處理',
}

/**
 * 管理員審核頁（階段二）：檢舉清單、下架、恢復。
 * 只有 ADMIN_USERNAME 指定的管理員帳號看得到入口；後端也會擋（非管理員 403）。
 */
export default function AdminPage() {
  const [reports, setReports] = useState<AdminReport[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [busyPostId, setBusyPostId] = useState<number | null>(null)

  const load = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      setReports(await listAdminReports())
    } catch (e) {
      setError(
        e instanceof ApiError && e.status === 403
          ? '這個帳號不是管理員，無法查看審核清單。'
          : e instanceof ApiError
            ? e.message
            : '載入檢舉清單失敗，請稍後再試',
      )
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    void load()
  }, [load])

  async function handleAction(postId: number, action: 'hide' | 'restore') {
    setBusyPostId(postId)
    setError('')
    try {
      if (action === 'hide') await adminHidePost(postId)
      else await adminRestorePost(postId)
      await load()
    } catch (e) {
      setError(e instanceof ApiError ? e.message : '操作失敗，請再試一次')
    } finally {
      setBusyPostId(null)
    }
  }

  if (loading) return <p>載入檢舉清單中…</p>
  if (error) return <p className="error">{error}</p>

  return (
    <div className="admin-page">
      <p className="page-hint">
        檢舉達 3 人會自動隱藏貼文待審核；下架會隱藏貼文，恢復會重新公開並駁回待審檢舉。
      </p>
      {reports.length === 0 && <p>目前沒有檢舉紀錄。</p>}
      {reports.map((report) => (
        <article key={report.reportId} className="admin-report">
          {report.photoUrl && (
            <img
              className="admin-report-photo"
              src={resolvePhotoUrl(report.photoUrl)}
              alt={report.caption ?? report.stationName}
              loading="lazy"
            />
          )}
          <div className="admin-report-main">
            <p>
              <strong>{report.stationName}站</strong> · 由 {report.authorUsername} 上傳
              {report.postHidden && <span className="post-hidden-badge">已被審核隱藏</span>}
            </p>
            {report.caption && <p>{report.caption}</p>}
            <p className="admin-report-meta">
              {report.reporterUsername} 檢舉：{REASON_LABELS[report.reason] ?? report.reason}
              {report.details && `（${report.details}）`} · 共 {report.reportCount} 人檢舉 ·{' '}
              {STATUS_LABELS[report.status] ?? report.status}
            </p>
            <div className="admin-report-actions">
              {report.postHidden ? (
                <button
                  type="button"
                  onClick={() => handleAction(report.postId, 'restore')}
                  disabled={busyPostId === report.postId}
                >
                  恢復貼文
                </button>
              ) : (
                <button
                  type="button"
                  className="danger-button"
                  onClick={() => handleAction(report.postId, 'hide')}
                  disabled={busyPostId === report.postId}
                >
                  下架貼文
                </button>
              )}
            </div>
          </div>
        </article>
      ))}
    </div>
  )
}
