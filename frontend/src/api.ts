// 對後端 API 的型別與呼叫，端點以
// ~/workspace/java-portfolio/mrt-photo-map/src/main/java/com/yensf/mrtmap/
// 的 Controller 為準，不虛構後端沒有的 API。
//
// 後端一覽（Port 8083）：
//   POST /api/auth/register  {username, password>=8}  -> 201 {id, username}，帳號重複 409
//   POST /api/auth/login     {username, password}     -> {token, username}，錯誤 401
//   GET  /api/stations                            -> Station[]（132 筆，119 個實體站；官方台北捷運 118 筆不含環狀線，另加環狀線 14 筆）
//   GET  /api/stations/{id}                       -> Station，查不到 404
//   GET  /api/stations/{id}/posts                 -> Post[]，最新在前
//   GET  /api/feed?page=0&size=20                 -> {content, page, size, totalElements, totalPages}
//   POST /api/posts  (需登入，multipart: stationId, caption?, photos x1；舊欄位 photo 仍相容) -> 201 Post
//   POST /api/posts/{id}/like  (需登入，冪等)     -> {postId, liked, likeCount}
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

const TOKEN_KEY = 'mrt_token'
const USER_KEY = 'mrt_username'

export function getToken(): string | null {
  return localStorage.getItem(TOKEN_KEY)
}

export function getUsername(): string | null {
  return localStorage.getItem(USER_KEY)
}

export function isLoggedIn(): boolean {
  return getToken() !== null
}

export function setSession(token: string, username: string): void {
  localStorage.setItem(TOKEN_KEY, token)
  localStorage.setItem(USER_KEY, username)
}

export function clearSession(): void {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

// 正式部署前後端不同網域時，用 VITE_API_BASE_URL 指定後端網址（例如 https://api.example.com），
// 後端 CORS_ALLOWED_ORIGINS 需包含前端網域；未設定時走同源相對路徑（開發 Vite proxy）。
const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL ?? '').replace(/\/$/, '')

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers: Record<string, string> = { ...(init.headers as Record<string, string>) }
  const token = getToken()
  if (token) headers['Authorization'] = `Bearer ${token}`
  const res = await fetch(`${API_BASE_URL}${path}`, { ...init, headers })
  if (!res.ok) {
    let message = `請求失敗（${res.status}）`
    try {
      const body = await res.json()
      if (body?.message) message = String(body.message)
      else if (body?.error) message = String(body.error)
    } catch {
      // 回應不是 JSON 時用預設訊息
    }
    throw new ApiError(res.status, message)
  }
  if (res.status === 204) return undefined as T
  return (await res.json()) as T
}

export function listStations(): Promise<Station[]> {
  return request<Station[]>('/api/stations')
}

export function getFeed(page = 0, size = 20): Promise<FeedResponse> {
  return request<FeedResponse>(`/api/feed?page=${page}&size=${size}`)
}

export function postsByStation(stationId: number): Promise<Post[]> {
  return request<Post[]>(`/api/stations/${stationId}/posts`)
}

export async function register(username: string, password: string): Promise<void> {
  await request<{ id: number; username: string }>('/api/auth/register', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password }),
  })
}

export async function login(username: string, password: string): Promise<void> {
  const res = await request<{ token: string; username: string }>('/api/auth/login', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password }),
  })
  setSession(res.token, res.username)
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
