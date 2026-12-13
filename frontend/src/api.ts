// 對後端 API 的型別與呼叫，端點以
// ~/workspace/java-portfolio/mrt-photo-map/src/main/java/com/yensf/mrtmap/
// 的 Controller 為準，不虛構後端沒有的 API。
//
// 後端一覽（Port 8083）：
//   POST /api/auth/register  {username, email, password>=8} -> 201 {id, username, email, emailVerified}，帳號/email 重複 409
//   POST /api/auth/login     {username（帳號或 email）, password} -> {token, refreshToken, username, email, emailVerified}，錯誤 401
//   POST /api/auth/refresh   {refreshToken}           -> 同 login 回應（refresh token 輪替）
//   POST /api/auth/logout    {refreshToken}           -> 204（撤銷 refresh token）
//   POST /api/auth/verify-email {token}               -> {username, emailVerified}
//   POST /api/auth/resend-verification（需登入）      -> {message}，太頻繁 429
//   POST /api/auth/email（需登入）{email}             -> {id, username, email, emailVerified}（綁定/更換 email）
//   POST /api/auth/forgot-password {email}            -> 200 {message}（永遠 generic，不洩漏帳號是否存在）
//   POST /api/auth/reset-password {token, newPassword} -> 200 {message}
//   POST /api/auth/change-password（需登入）{currentPassword, newPassword, refreshToken?} -> 200 {message}，舊密碼錯 401
//   GET  /api/auth/me（需登入）                       -> {id, username, email, emailVerified, createdAt}
//   未驗證 email 的帳號上傳/按讚/評分/追蹤回 403（error 含 "Email not verified"，前端轉繁中提示）
//   驗證/重設連結指向前端：/?verifyToken=XXX、/?resetToken=XXX
//   GET  /api/stations                            -> Station[]（132 筆，119 個實體站；官方台北捷運 118 筆不含環狀線，另加環狀線 14 筆）
//   GET  /api/stations/{id}                       -> Station，查不到 404
//   GET  /api/stations/{id}/posts                 -> Post[]，最新在前
//   GET  /api/feed?page=0&size=20&sort=latest|top|likes -> {content, page, size, totalElements, totalPages}
//   POST /api/posts  (需登入，multipart: stationId, caption?, photos x1；舊欄位 photo 仍相容) -> 201 Post
//   PATCH /api/posts/{id}      (需登入，限作者)   -> Post（編輯說明）
//   DELETE /api/posts/{id}     (需登入，限作者)   -> 204（刪貼文連照片物件）
//   POST /api/posts/{id}/like  (需登入，toggle)   -> {postId, liked, likeCount}
//   DELETE /api/posts/{id}/like (需登入，冪等)    -> {postId, liked:false, likeCount}
//   POST /api/posts/{id}/report (需登入) {reason, details?} -> {postId, reportCount, hidden}，重複檢舉 409、達 3 人自動隱藏
//   GET  /api/admin/reports    (管理員)           -> AdminReport[]，非管理員 403
//   POST /api/admin/posts/{id}/hide|restore (管理員) -> Post
//   POST /api/posts/{id}/rate  (需登入，{score: 1-10}) -> {postId, username, score, averageRating, ratingCount}
//   GET  /api/posts/{id}/ratings                 -> {postId, averageRating, ratingCount}
//   GET  /api/me/profile        (需登入)          -> {username, myPosts, followedStations, followedStationPosts}
//   GET  /api/me/follows        (需登入)          -> FollowedStation[]
//   POST /api/me/follows/{stationId}   (需登入，冪等) -> {stationId, stationName, code, line, following}
//   DELETE /api/me/follows/{stationId} (需登入，冪等) -> 同上，following=false

export interface Station {
  id: number
  code: string
  line: string
  name: string
  latitude: number
  longitude: number
}

export interface Post {
  id: number
  username: string
  stationId: number
  stationName: string
  caption: string | null
  /** 相容舊版：固定是第一張照片；完整清單看 photos。 */
  photoUrl: string
  thumbnailUrl: string | null
  /** 這篇貼文的照片（新貼文 1 張；既有 2 張舊貼文相容）。 */
  photos: PostPhoto[]
  likeCount: number
  averageRating: number | null
  ratingCount: number
  createdAt: string
  /** 階段二：被審核隱藏（公開清單不出現，作者個人頁看得到）。 */
  hidden?: boolean
  /** 目前登入者是否已按讚。 */
  likedByMe?: boolean
  /** 目前登入者給過的分數，沒評過 null。 */
  myScore?: number | null
}

export type FeedSort = 'latest' | 'top' | 'likes'

export interface ReportResponse {
  postId: number
  reportCount: number
  hidden: boolean
}

export interface AdminReport {
  reportId: number
  postId: number
  authorUsername: string
  stationName: string
  caption: string | null
  photoUrl: string | null
  reporterUsername: string
  reason: string
  details: string | null
  status: string
  reportCount: number
  postHidden: boolean
  createdAt: string
}

export interface PostPhoto {
  photoUrl: string
  thumbnailUrl: string | null
}

export interface FeedResponse {
  content: Post[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface LikeResponse {
  postId: number
  liked: boolean
  likeCount: number
}

export interface RatingResponse {
  postId: number
  username: string
  score: number
  averageRating: number | null
  ratingCount: number
}

export interface FollowedStation {
  stationId: number
  stationName: string
  code: string
  line: string
  followedAt: string
}

export interface StationFollowResponse {
  stationId: number
  stationName: string
  code: string
  line: string
  following: boolean
}

export interface Profile {
  username: string
  myPosts: Post[]
  followedStations: FollowedStation[]
  followedStationPosts: Post[]
}

export class ApiError extends Error {
  status: number
  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

export interface AuthUser {
  id: number
  username: string
  email: string | null
  emailVerified: boolean
}

export interface LoginResponse {
  token: string
  refreshToken: string | null
  username: string
  email: string | null
  emailVerified: boolean
}

export interface MeResponse extends AuthUser {
  createdAt: string
  /** 是否為 ADMIN_USERNAME 指定的管理員（顯示審核頁用）。 */
  admin?: boolean
}

export interface MessageResponse {
  message: string
}

const TOKEN_KEY = 'mrt_token'
const REFRESH_TOKEN_KEY = 'mrt_refresh_token'
const USER_KEY = 'mrt_username'
const EMAIL_KEY = 'mrt_email'
const EMAIL_VERIFIED_KEY = 'mrt_email_verified'

export function getToken(): string | null {
  return localStorage.getItem(TOKEN_KEY)
}

export function getRefreshToken(): string | null {
  return localStorage.getItem(REFRESH_TOKEN_KEY)
}

export function getUsername(): string | null {
  return localStorage.getItem(USER_KEY)
}

export function getEmail(): string | null {
  return localStorage.getItem(EMAIL_KEY)
}

/** email 是否已驗證；null 表示未知（舊 session 還沒跟後端校正過）。 */
export function getEmailVerified(): boolean | null {
  const value = localStorage.getItem(EMAIL_VERIFIED_KEY)
  if (value === 'true') return true
  if (value === 'false') return false
  return null
}

export function isLoggedIn(): boolean {
  return getToken() !== null
}

export interface SessionOptions {
  refreshToken?: string | null
  email?: string | null
  emailVerified?: boolean
}

/**
 * 存登入 session。兩參數呼叫（舊用法/測試）只存 access token 與帳號，
 * 並清掉前一個帳號殘留的 refresh token / email / 驗證旗標，避免串帳號。
 */
export function setSession(token: string, username: string, options?: SessionOptions): void {
  localStorage.setItem(TOKEN_KEY, token)
  localStorage.setItem(USER_KEY, username)
  if (options?.refreshToken) localStorage.setItem(REFRESH_TOKEN_KEY, options.refreshToken)
  else localStorage.removeItem(REFRESH_TOKEN_KEY)
  if (options?.email) localStorage.setItem(EMAIL_KEY, options.email)
  else localStorage.removeItem(EMAIL_KEY)
  if (options?.emailVerified === undefined) localStorage.removeItem(EMAIL_VERIFIED_KEY)
  else localStorage.setItem(EMAIL_VERIFIED_KEY, String(options.emailVerified))
}

/** 只更新 email / 驗證旗標（getMe 校正、驗證信連結、綁定 email 後用），不動 token。 */
export function setEmailVerified(emailVerified: boolean, email?: string | null): void {
  localStorage.setItem(EMAIL_VERIFIED_KEY, String(emailVerified))
  if (email !== undefined) {
    if (email) localStorage.setItem(EMAIL_KEY, email)
    else localStorage.removeItem(EMAIL_KEY)
  }
}

export function clearSession(): void {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(REFRESH_TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
  localStorage.removeItem(EMAIL_KEY)
  localStorage.removeItem(EMAIL_VERIFIED_KEY)
}

// 正式部署前後端不同網域時，用 VITE_API_BASE_URL 指定後端網址（例如 https://api.example.com），
// 後端 CORS_ALLOWED_ORIGINS 需包含前端網域；未設定時走同源相對路徑（開發 Vite proxy）。
const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL ?? '').replace(/\/$/, '')

// 後端免費方案休眠喚醒約需 1 分鐘：請求超過 3 秒就通知 App 顯示「伺服器喚醒中」提示，
// 完成（成功或失敗）再通知收起。用 window 事件避免 api.ts 與 React 元件耦合。
let slowRequestCount = 0

function notifySlowRequest(delta: number) {
  slowRequestCount = Math.max(0, slowRequestCount + delta)
  window.dispatchEvent(new CustomEvent('mrt:api-slow', { detail: slowRequestCount > 0 }))
}

async function rawRequest<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers: Record<string, string> = { ...(init.headers as Record<string, string>) }
  const token = getToken()
  if (token) headers['Authorization'] = `Bearer ${token}`
  let slowNotified = false
  const slowTimer = window.setTimeout(() => {
    slowNotified = true
    notifySlowRequest(1)
  }, 3000)
  let res: Response
  try {
    res = await fetch(`${API_BASE_URL}${path}`, { ...init, headers })
  } finally {
    window.clearTimeout(slowTimer)
    if (slowNotified) notifySlowRequest(-1)
  }
  if (!res.ok) {
    let message = `請求失敗（${res.status}）`
    try {
      const body = await res.json()
      if (body?.message) message = String(body.message)
      else if (body?.error) message = String(body.error)
    } catch {
      // 回應不是 JSON 時用預設訊息
    }
    // 未驗證 email 就上傳/按讚/評分/追蹤，後端回 403；轉成使用者看得懂的繁中提示。
    if (res.status === 403 && message.includes('Email not verified')) {
      message = '請先驗證 email 後再使用此功能'
    }
    throw new ApiError(res.status, message)
  }
  if (res.status === 204) return undefined as T
  return (await res.json()) as T
}

// 並行請求同時 401 時共用同一次 refresh，避免 refresh token 輪替互相打架。
let refreshInFlight: Promise<void> | null = null

function refreshSession(): Promise<void> {
  if (!refreshInFlight) {
    refreshInFlight = (async () => {
      const refreshToken = getRefreshToken()
      if (!refreshToken) throw new ApiError(401, '尚未登入')
      const res = await rawRequest<LoginResponse>('/api/auth/refresh', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ refreshToken }),
      })
      setSession(res.token, res.username, {
        refreshToken: res.refreshToken,
        email: res.email,
        emailVerified: res.emailVerified,
      })
    })().finally(() => {
      refreshInFlight = null
    })
  }
  return refreshInFlight
}

/**
 * 一般 API 請求：access token 過期（401）且有 refresh token 時，
 * 自動 refresh 一次並重試原請求；/api/auth/ 端點本身不走這條（避免登入失敗也去 refresh）。
 * refresh 失敗代表 session 已失效，清掉 session 並拋出原本的 401 錯誤。
 */
async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  try {
    return await rawRequest<T>(path, init)
  } catch (err) {
    const canRefresh =
      err instanceof ApiError &&
      err.status === 401 &&
      !path.startsWith('/api/auth/') &&
      getRefreshToken() !== null
    if (!canRefresh) throw err
    try {
      await refreshSession()
    } catch {
      clearSession()
      throw err
    }
    return rawRequest<T>(path, init)
  }
}

export function listStations(): Promise<Station[]> {
  return request<Station[]>('/api/stations')
}

export function getFeed(page = 0, size = 20, sort: FeedSort = 'latest'): Promise<FeedResponse> {
  return request<FeedResponse>(`/api/feed?page=${page}&size=${size}&sort=${sort}`)
}

export function postsByStation(stationId: number): Promise<Post[]> {
  return request<Post[]>(`/api/stations/${stationId}/posts`)
}

/** 註冊（帳號 + email + 密碼）。成功不自動登入，由呼叫端決定下一步。 */
export function register(username: string, email: string, password: string): Promise<AuthUser> {
  return request<AuthUser>('/api/auth/register', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, email, password }),
  })
}

/** 登入（username 可填帳號或 email）；成功存 access/refresh token 與驗證旗標。 */
export async function login(username: string, password: string): Promise<LoginResponse> {
  const res = await request<LoginResponse>('/api/auth/login', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password }),
  })
  setSession(res.token, res.username, {
    refreshToken: res.refreshToken,
    email: res.email,
    emailVerified: res.emailVerified,
  })
  return res
}

/** 登出：先請後端撤銷 refresh token，再清本機 session；API 失敗也照樣清。 */
export async function logout(): Promise<void> {
  const refreshToken = getRefreshToken()
  try {
    if (refreshToken) {
      await request<void>('/api/auth/logout', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ refreshToken }),
      })
    }
  } catch {
    // 撤銷失敗（例如 token 已失效）不擋登出
  } finally {
    clearSession()
  }
}

/** 用驗證信連結的 token 驗證 email；若正登入同一個帳號，同步更新本機旗標。 */
export async function verifyEmail(token: string): Promise<{ username: string; emailVerified: boolean }> {
  const res = await request<{ username: string; emailVerified: boolean }>('/api/auth/verify-email', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ token }),
  })
  if (isLoggedIn() && getUsername() === res.username) setEmailVerified(res.emailVerified)
  return res
}

/** 重寄驗證信（需登入）；太頻繁後端回 429。 */
export function resendVerification(): Promise<MessageResponse> {
  return request<MessageResponse>('/api/auth/resend-verification', { method: 'POST' })
}

/** 綁定/更換 email（需登入，舊帳號補 email 用）；同步更新本機 email 與驗證旗標。 */
export async function bindEmail(email: string): Promise<AuthUser> {
  const res = await request<AuthUser>('/api/auth/email', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email }),
  })
  setEmailVerified(res.emailVerified, res.email)
  return res
}

/** 忘記密碼：後端永遠回 generic 訊息，不洩漏 email 是否有註冊。 */
export function forgotPassword(email: string): Promise<MessageResponse> {
  return request<MessageResponse>('/api/auth/forgot-password', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email }),
  })
}

/** 用重設信連結的 token 設定新密碼。 */
export function resetPassword(token: string, newPassword: string): Promise<MessageResponse> {
  return request<MessageResponse>('/api/auth/reset-password', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ token, newPassword }),
  })
}

/** 改密碼（需登入）；帶上目前的 refresh token，讓後端保留這台裝置、撤銷其他裝置。 */
export function changePassword(currentPassword: string, newPassword: string): Promise<MessageResponse> {
  const refreshToken = getRefreshToken()
  return request<MessageResponse>('/api/auth/change-password', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      currentPassword,
      newPassword,
      ...(refreshToken ? { refreshToken } : {}),
    }),
  })
}

/** 目前帳號資料（需登入）；順便校正本機 email / 驗證旗標。 */
export async function getMe(): Promise<MeResponse> {
  const res = await request<MeResponse>('/api/auth/me')
  if (res.emailVerified !== undefined) setEmailVerified(res.emailVerified, res.email ?? null)
  return res
}

/** 上傳一篇貼文，帶 1 張照片。 */
export function uploadPost(stationId: number, caption: string, photos: File[]): Promise<Post> {
  const form = new FormData()
  form.append('stationId', String(stationId))
  if (caption) form.append('caption', caption)
  for (const photo of photos) form.append('photos', photo)
  return request<Post>('/api/posts', { method: 'POST', body: form })
}

export function likePost(postId: number): Promise<LikeResponse> {
  return request<LikeResponse>(`/api/posts/${postId}/like`, { method: 'POST' })
}

export function unlikePost(postId: number): Promise<LikeResponse> {
  return request<LikeResponse>(`/api/posts/${postId}/like`, { method: 'DELETE' })
}

/** 編輯自己的貼文說明（限作者）。 */
export function updateCaption(postId: number, caption: string): Promise<Post> {
  return request<Post>(`/api/posts/${postId}`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ caption }),
  })
}

/** 刪除自己的貼文（限作者，連照片物件一起刪）。 */
export function deletePost(postId: number): Promise<void> {
  return request<void>(`/api/posts/${postId}`, { method: 'DELETE' })
}

/** 檢舉貼文；同一人重複檢舉後端回 409，達 3 人自動隱藏。 */
export function reportPost(postId: number, reason: string, details?: string): Promise<ReportResponse> {
  return request<ReportResponse>(`/api/posts/${postId}/report`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ reason, ...(details ? { details } : {}) }),
  })
}

/** 管理員檢舉清單（非管理員後端回 403）。 */
export function listAdminReports(): Promise<AdminReport[]> {
  return request<AdminReport[]>('/api/admin/reports')
}

export function adminHidePost(postId: number): Promise<Post> {
  return request<Post>(`/api/admin/posts/${postId}/hide`, { method: 'POST' })
}

export function adminRestorePost(postId: number): Promise<Post> {
  return request<Post>(`/api/admin/posts/${postId}/restore`, { method: 'POST' })
}

export function ratePost(postId: number, score: number): Promise<RatingResponse> {
  return request<RatingResponse>(`/api/posts/${postId}/rate`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ score }),
  })
}


/** 個人頁：自己的貼文、追蹤車站、追蹤車站的最新照片（需登入）。 */
export function getProfile(): Promise<Profile> {
  return request<Profile>('/api/me/profile')
}

/** 我追蹤的車站清單（需登入）。 */
export function listFollows(): Promise<FollowedStation[]> {
  return request<FollowedStation[]>('/api/me/follows')
}

/** 追蹤車站（需登入，冪等：重複追蹤不產生重複紀錄）。 */
export function followStation(stationId: number): Promise<StationFollowResponse> {
  return request<StationFollowResponse>(`/api/me/follows/${stationId}`, { method: 'POST' })
}

/** 取消追蹤車站（需登入，冪等）。 */
export function unfollowStation(stationId: number): Promise<StationFollowResponse> {
  return request<StationFollowResponse>(`/api/me/follows/${stationId}`, { method: 'DELETE' })
}

/**
 * 照片網址：後端回傳的 photoUrl 可能是 MinIO 的絕對網址
 * （http://localhost:9000/...），或是本機退回的相對路徑（/uploads/...）。
 * 絕對網址直接用；相對路徑走 Vite proxy（開發時）或同源部署。
 */
export function resolvePhotoUrl(url: string | null): string {
  if (!url) return ''
  // 絕對網址（R2/MinIO 公開網址）直接用；相對路徑（/uploads/... 本機備援）
  // 在正式部署時要補上後端網域，不然會去前端網域找照片而破圖。
  return url.startsWith('http') ? url : `${API_BASE_URL}${url}`
}

/**
 * 132 筆車站對應 119 個實體站：9 個轉乘站另有一筆第二路線的 entry，
 * 環狀線 14 筆中有 4 站（大坪林、景安、板橋、頭前庄）與既有站同名轉乘。
 * 地圖上以站名去重，只畫一個點，避免同一位置重疊。
 * 回傳每組的第一筆，並附上該站名對應的全部 station id（取照片時都要查）
 * 與全部路線／代碼（顯示與搜尋用）。
 */
export interface StationGroup {
  name: string
  line: string
  code: string
  lines: string[]
  codes: string[]
  latitude: number
  longitude: number
  ids: number[]
}

export function groupStationsByName(stations: Station[]): StationGroup[] {
  const map = new Map<string, StationGroup>()
  for (const s of stations) {
    const g = map.get(s.name)
    if (g) {
      g.ids.push(s.id)
      if (!g.lines.includes(s.line)) g.lines.push(s.line)
      if (!g.codes.includes(s.code)) g.codes.push(s.code)
    } else {
      map.set(s.name, {
        name: s.name,
        line: s.line,
        code: s.code,
        lines: [s.line],
        codes: [s.code],
        latitude: s.latitude,
        longitude: s.longitude,
        ids: [s.id],
      })
    }
  }
  return [...map.values()]
}

/**
 * 搜尋車站（前端本機過濾，不打後端）：站名、路線名、車站代碼都可比對，
 * 例如「十四」「環狀」「Y08」「y08」都找得到十四張。空白查詢回傳空陣列
 * （地圖頁不顯示結果清單）。結果上限 10 筆，避免清單太長。
 */
export function searchStations(stations: StationGroup[], query: string): StationGroup[] {
  const q = query.trim().toLowerCase()
  if (!q) return []
  return stations
    .filter(
      (s) =>
        s.name.toLowerCase().includes(q) ||
        s.lines.some((line) => line.toLowerCase().includes(q)) ||
        s.codes.some((code) => code.toLowerCase().includes(q)),
    )
    .slice(0, 10)
}
