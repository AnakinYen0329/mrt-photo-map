# mrt-photo-map 前端 — 捷運拍照地圖

React + TypeScript + Vite + Leaflet，手機優先，X（Twitter）風格。
後端 API 以上一層 repo 的 Controller 為準，不呼叫後端沒有的端點。
正式網站：https://mrt-photo-map.vercel.app（Vercel 部署，`VITE_API_BASE_URL`
指向 Render 後端，後端 CORS 白名單只允許正式前端網域）。

## 功能

- **地圖頁**：Leaflet 地圖顯示車站（`GET /api/stations`，132 筆以站名去重後 119 個點，含環狀線 Y07–Y20），點車站看該站照片（`GET /api/stations/{id}/posts`；轉乘站有多個 station id 時全部查再合併）。可搜尋站名、路線名或代碼（例如「十四張」「環狀線」「Y08」），點結果地圖飛到該站。登入後可追蹤／取消追蹤車站。
- **動態牆頁**：`GET /api/feed?sort=latest|top|likes` 最新／最高分／最多讚三種排序，分頁載入更多。照片卡片顯示上傳者、平均分、評分人數、按讚數、自己是否已按讚與給過的分數；既有 2 張照片的舊貼文可左右切換（1/2、2/2）。
- **上傳頁**：登入後選車站（搜尋欄位可搜站名、路線、代碼）、選 1 張手機照片（從相簿選或拍照）、寫一句話，`POST /api/posts` 送出（每人每站最多 1 張、只收 JPG/PNG/WebP、單張上限 10MB）。
- **貼文管理**：自己的貼文可編輯說明、刪除（連照片物件一起刪）；別人的貼文可檢舉（理由選單，達 3 人自動隱藏待審）。按讚為 toggle，再按一次取消。
- **登入／註冊頁**：帳號＋email＋密碼註冊、email 驗證信提示與重寄、忘記密碼、密碼顯示切換與強度提示；access token 30 分鐘過期自動用 refresh token 續期，登出撤銷 refresh。
- **個人頁**：自己上傳的貼文（含被審核隱藏的標示）、追蹤的車站（可取消）、追蹤車站最新照片、帳號設定（email 驗證狀態、綁定 email、改密碼）。
- **審核頁**（管理員限定）：`ADMIN_USERNAME` 指定的帳號登入後導覽列多「審核」，可看檢舉清單、下架與恢復貼文；非管理員看不到入口，後端也會回 403。
- **喚醒提示與分享預覽**：API 請求超過 3 秒（後端免費方案休眠喚醒）顯示「伺服器喚醒中」提示；index.html 有 OG／Twitter card meta，分享有預覽圖。

## 啟動方式

### 方式一：Docker Compose 一鍵完整網站（推薦，clone 重現）

在 repo 根目錄 `cp .env.example .env` 改好密碼後 `docker compose up --build`，
開 http://localhost:5173 即可（前端 nginx 靜態站 + `/api` 反向代理到後端，
demo 帳號 `demo` / `demo1234` 含 4 張範例照片）。詳見上一層 README。

### 方式二：本機開發（Vite dev server）

後端要先跑（Port 8083），前端開發時用 Vite proxy 轉發 `/api` 與 `/uploads`
到後端，同源所以不需要 CORS 設定。

```bash
# 1. 後端（repo 根目錄）：docker compose up app，或本機 mvn spring-boot:run，見上一層 README
# 2. 前端
cd frontend
npm install
npm run dev            # http://localhost:5173
npm run build          # 產出 dist/
npm test               # Vitest 前端測試 57 個
```

正式部署（Vercel）建置時設 `VITE_API_BASE_URL=https://mrt-photo-map.onrender.com`，
前端直接打後端網域，後端以 `CORS_ALLOWED_ORIGINS` 白名單放行前端網域；
照片為 R2 公開網址直接載入，本機備援的相對路徑 `/uploads/...` 會自動補後端網域。

## 技術

- React 19 + TypeScript + Vite 8
- react-leaflet 5 + Leaflet 1.9（OpenStreetMap 圖磚）
- 不用 react-router，頁面用 state 切換（動態牆／地圖／上傳／個人頁／登入／審核）
- Vitest + Testing Library（57 個測試）

## 目前缺什麼

- 轉乘站的照片是按站名合併顯示，但上傳時選的是第一筆 station id。
- 沒有通知、頭像上傳與 PWA（階段三再評估）。
