# mrt-photo-map 前端 — 捷運拍照地圖

React + TypeScript + Vite + Leaflet，手機優先。後端 API 以
`~/workspace/java-portfolio/mrt-photo-map/src/main/java/com/yensf/mrtmap/`
的 Controller 為準，不呼叫後端沒有的端點。

## 功能

- **地圖頁**：Leaflet 地圖顯示車站（`GET /api/stations`，132 筆以站名去重後 119 個點，含環狀線 Y07–Y20），點車站看該站照片（`GET /api/stations/{id}/posts`；轉乘站有多個 station id 時，全部都查再合併）。可搜尋站名、路線名或代碼（例如「十四張」「環狀線」「Y08」），點搜尋結果地圖會飛到該站並顯示照片。
- **動態牆頁**：`GET /api/feed?page=0&size=20`，最新在前，可載入更多；照片卡片顯示平均分、評分人數、按讚數，一篇帶 2 張時可左右切換（顯示「1 / 2」）。地圖頁的車站照片卡片同樣可切換。
- **上傳頁**：登入後選車站、選 1-2 張手機照片（`capture="environment"` 開後鏡頭）、寫一句話，一次呼叫 `POST /api/posts` 送出（`photos` 欄位重複帶，同一篇貼文帶 1-2 張；選超過 2 張會提示重選。每人每站最多 2 張照照片總數算、超過回 400；只收 JPG/PNG/WebP、單張上限 10MB）。
- **登入／註冊頁**：`POST /api/auth/register`、`POST /api/auth/login`，JWT 存在 localStorage，沒登入不能發文、按讚、評分（按了會跳去登入頁）。
- **個人頁**：登入後看自己上傳的貼文、追蹤的車站（可取消追蹤）、追蹤車站的最新照片（`GET /api/me/profile`），沒貼文或沒追蹤時顯示空狀態；沒登入時提示去登入／註冊。地圖頁點車站有追蹤／取消追蹤按鈕（`POST`／`DELETE /api/me/follows/{stationId}`，冪等；沒登入按了跳登入頁）。
- **照片卡片**：顯示上傳者（「由 {帳號} 上傳」，自己的標示「你上傳的」）；按讚（`POST /api/posts/{id}/like`，冪等）、評 1-10 分（`POST /api/posts/{id}/rate`，一人一票、再評是改分數）。

## 啟動方式

後端要先跑（Port 8083），前端開發時用 Vite proxy 轉發 `/api` 與 `/uploads`
到後端——後端沒有開 CORS，不走 proxy 會被瀏覽器擋下。

```bash
# 1. 後端（mrt-photo-map 目錄）：測試用 H2 跑測試，或用 docker compose 起
#    PostgreSQL + Redis + MinIO 後跑後端，見上一層 README
cd ~/workspace/java-portfolio/mrt-photo-map
./run-tests.sh mrt-photo-map        # 後端測試（會重裝 JDK/Maven，若 VM 重啟過）

# 2. 前端
cd frontend
npm install
npm run dev                          # http://localhost:5173
npm run build                        # 產出 dist/（已驗證通過）
npm test                             # Vitest 前端測試 26 個（API 封裝＋評分/追蹤元件＋註冊/登入頁＋個人頁）
```

正式部署時把 `dist/` 靜態檔案與後端放同一域名下即可（相對路徑 `/api`、
`/uploads` 直接走同源；MinIO 的照片是絕對網址，直接連 MinIO）。

## 技術

- React 19 + TypeScript + Vite 8
- react-leaflet 5 + Leaflet 1.9（OpenStreetMap 圖磚）
- 不用 react-router，頁面用 state 切換（地圖／動態牆／上傳／個人頁／登入）

## 目前缺什麼

- 轉乘站的照片是按站名合併顯示，但上傳時選的是第一筆 station id。
