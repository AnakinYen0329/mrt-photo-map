# 🚇 捷運拍照地圖 MRT Photo Map

**正式網站：https://mrt-photo-map.vercel.app**（免費方案部署，後端閒置會休眠，首次開啟約需等 1 分鐘喚醒）

台北捷運拍照地圖——作者的 Java 後端作品集主打作品。使用者註冊登入後，在台北捷運 119 個實體車站各上傳一張手機照片，大家在地圖與動態牆上看各站照片、按讚、評 1–10 分，一起推廣台北捷運。

- 車站：**132 筆資料、119 個實體車站**（台北捷運官方 118 筆／109 實體站 ＋ 環狀線第一階段 14 站，座標皆取自官方資料，未編造）
- 後端：Java 21 / Spring Boot 3.5.16 / Spring Security + JWT / Spring Data JPA / PostgreSQL / Redis / S3 相容物件儲存（正式環境 Cloudflare R2）
- 前端：React 19 + TypeScript + Vite + Leaflet，X（Twitter）風格、手機優先
- 測試：後端 72 個、前端 57 個；GitHub Actions 三個 job（後端、前端、Docker Compose 整合）驗證
- API 文件：Swagger UI（本機 http://localhost:5173/swagger-ui.html ，正式後端 https://mrt-photo-map.onrender.com/swagger-ui.html ）
- 部署：Vercel（前端）+ Render（後端）+ Neon（PostgreSQL）+ Upstash（Redis）+ Cloudflare R2（照片），全免費方案

## 網站畫面範例

網站跑起來的畫面（依實際 React 前端介面繪製的示意圖，非真實截圖；照片為作者實際上傳的範例照片，正式版地圖使用 Leaflet + OpenStreetMap 圖磚）：

| 地圖頁（搜尋車站、點站看照片） | 動態牆（含 1–10 分評分） |
| --- | --- |
| ![地圖頁畫面範例](docs/images/screens/map.jpg) | ![動態牆畫面範例](docs/images/screens/feed.jpg) |

| 上傳照片（登入後，每站 1 張） | 註冊／登入 |
| --- | --- |
| ![上傳頁畫面範例](docs/images/screens/upload.jpg) | ![註冊登入頁畫面範例](docs/images/screens/auth.jpg) |

## 範例照片

作者上傳的範例照片，依拍攝車站排列：

| 淡水站（R28） | 圓山站（R14） |
| --- | --- |
| ![淡水站範例照片](docs/images/examples/tamsui.jpg) | ![圓山站範例照片](docs/images/examples/yuanshan.jpg) |

| 台北101/世貿站（R03） | 國父紀念館站（BL17） |
| --- | --- |
| ![台北101/世貿站範例照片](docs/images/examples/taipei101.jpg) | ![國父紀念館站範例照片](docs/images/examples/sun-yat-sen-memorial-hall.jpg) |

## 功能

- **地圖看照片**：Leaflet 地圖顯示 119 個實體車站（6 條路線不同顏色），點車站看該站照片；可搜尋站名、路線名或代碼（例如「十四張」「環狀線」「Y08」），點結果地圖飛到該站。
- **動態牆**：最新／最高分／最多讚三種排序、分頁載入；每篇卡片明顯顯示上傳者帳號（「由 ○○○ 上傳」，自己的貼文另標「你上傳的」），也顯示平均分、評分人數、按讚數，既有 2 張照片的舊貼文可左右切換。地圖點車站的照片卡片同樣顯示上傳者；API 只回公開帳號，不回密碼或 email。
- **照片評分 1–10 分**（沒有留言）：一人一票，再評是改分數，不會重複計票。
- **按讚**：toggle 操作，按過再按一次取消（`DELETE /like` 亦可取消，冪等）；卡片顯示自己是否已按讚與給過的分數。
- **編輯／刪除自己的貼文**：可改說明（500 字上限）、可刪貼文（連同照片物件一起從 R2/MinIO 刪除，釋放該站上傳名額）；別人操作回 403。
- **檢舉與審核**：登入者可檢舉貼文（垃圾廣告／不當內容／侵犯版權／其他，同一人同貼文一次）；不同使用者檢舉達 3 人自動隱藏待審，公開動態牆與車站頁不再顯示（作者個人頁仍看得到並標示已隱藏）。管理員（環境變數 `ADMIN_USERNAME` 指定的帳號，程式不寫死帳號密碼）有審核頁可看檢舉清單、下架與恢復貼文。
- **分享預覽與喚醒提示**：index.html 有 OG／Twitter card meta，分享到 Threads／IG／LINE 有標題與淡水範例照預覽；後端免費方案休眠喚醒超過 3 秒時，前端顯示「伺服器喚醒中」提示。
- **上傳照片**：登入後選車站（有搜尋欄位，可搜站名、路線、代碼快速選站），一次上傳 1 張；手機可從相簿選照片或開後鏡頭直接拍。只收 JPG / PNG / WebP，單檔上限 10MB；每人每站最多 1 張。上傳後自動依 EXIF Orientation 轉正方向（直式照片不會變橫式）、壓縮（最長邊 1920px）並產生 400px 縮圖；上傳成功會直接顯示自己剛上傳的貼文與上傳者帳號，再按鈕前往動態牆。
- **帳號系統**：註冊需帳號＋email＋密碼（至少 8 個字元，帳號或 email 重複回 409），密碼以 BCrypt 雜湊儲存。註冊後寄 email 驗證信（Brevo 交易型郵件，驗證連結 24 小時有效、一次性、token 只存雜湊）；未驗證可登入瀏覽，但不能上傳、按讚、評分或追蹤（後端回 403，前端提示重寄驗證信，每小時限 3 次）。登入可用帳號或 email，取得 30 分鐘 access token（JWT）＋ 7 天 refresh token（存資料庫雜湊、每次使用輪替、登出即撤銷、已撤銷 token 再被使用會撤銷該帳號全部 refresh）。忘記密碼寄重設連結（1 小時、一次性，不論 email 是否存在都回相同訊息防列舉）；個人頁可改密碼、綁定／更換 email。登入頁有密碼顯示切換、強度提示與即時欄位錯誤。沒登入只能看地圖與動態牆（後端回 401）。
- **舊帳號相容**：email 欄位上線前註冊的帳號沒有 email，遷移時自動標記已驗證、不會被鎖死，之後可在個人頁綁定 email。
- **追蹤車站**：登入後在地圖點車站可追蹤／取消追蹤，狀態與帳號綁定存資料庫，重新登入仍保留；重複追蹤不產生重複紀錄（冪等），轉乘站同名多筆 entry 視為同一實體站。沒登入不能追蹤（後端回 401）。
- **個人頁**：登入後分三區顯示——我上傳的貼文（只顯示自己的）、我追蹤的車站（可直接取消追蹤）、追蹤車站的最新照片（最多 20 篇）；沒有貼文或沒追蹤車站時顯示空狀態說明。
- **快取與儲存降級**：Redis 快取車站、動態牆、讚數與評分統計，Redis 掛掉自動降級查資料庫；照片存 S3 相容物件儲存（正式環境 Cloudflare R2，本機 Docker 用 MinIO 相容 Silo），寫不進去自動退回本機 `uploads/`。
- **介面**：X（Twitter）風格——黑白主色、時間軸貼文、圓形頭像、手機底部導覽列；動態牆、地圖、上傳、個人頁四個分頁。

## 技術架構

```text
┌─────────────────────────────┐      ┌──────────────────────────────────────┐
│  frontend/                  │      │  後端 Spring Boot（Port 8083）        │
│  React + TypeScript + Vite  │ ───▶ │  Controller → Service → Repository   │
│  Leaflet 地圖（手機優先）    │ /api │  Spring Security + JWT               │
└─────────────────────────────┘      └──────┬──────────┬──────────┬─────────┘
                                            │          │          │
                                     PostgreSQL      Redis      S3 相容儲存
                                     （車站/貼文/    （快取，    （R2/Silo，照片，
                                      評分/按讚）     掛掉降級）   失敗退回本機）
```

| 層 | 技術 |
| --- | --- |
| 後端 | Java 21、Spring Boot 3.5.16、Spring Web、Spring Security + JWT（JJWT，access + refresh 輪替）、Spring Data JPA、Bean Validation、springdoc-openapi（Swagger UI）、Brevo 交易型郵件 API、Maven |
| 資料庫 | PostgreSQL 16（正式）；測試用 H2 in-memory |
| 快取 | Redis 7（TTL 300 秒，全部操作 try/catch 降級） |
| 照片儲存 | S3 相容物件儲存：正式環境 Cloudflare R2（bucket `mrt-photo-map`，公開讀取）；本機 Docker Compose 使用 MinIO 相容 Silo 映像（官方 MinIO 映像已從 Docker Hub 移除）；失敗退回本機 `uploads/` |
| 前端 | React 19、TypeScript、Vite 8、react-leaflet 5 + Leaflet 1.9、Vitest |
| 部署／CI | 正式環境 Vercel + Render + Neon + Upstash + Cloudflare R2（全免費方案）；本機 Docker Compose（app + PostgreSQL + Redis + MinIO 相容儲存，含 healthcheck）；GitHub Actions |

## 正式部署（免費方案）

| 層 | 平台 | 說明 |
| --- | --- | --- |
| 前端 | Vercel（Hobby） | https://mrt-photo-map.vercel.app ，push 到 `main` 自動部署 |
| 後端 | Render（Free，Docker） | https://mrt-photo-map.onrender.com ，閒置 15 分鐘休眠、喚醒約 1 分鐘 |
| 資料庫 | Neon（Free） | PostgreSQL，連線字串以環境變數注入 |
| 快取 | Upstash（Free） | Redis（TLS），掛掉自動降級查資料庫 |
| 照片 | Cloudflare R2（Free） | bucket `mrt-photo-map`，S3 API 寫入、r2.dev 公開讀取 |

所有密碼與金鑰只放在各平台後台的環境變數，不進 repo、不寫進 README。CORS 只允許正式前端網域。email 驗證信經 Brevo（免費 300 封/天）寄送，後端環境變數需設 `BREVO_API_KEY`、`MAIL_FROM`（Brevo 驗證過的寄件 email）、`FRONTEND_BASE_URL=https://mrt-photo-map.vercel.app` 與 `ADMIN_USERNAME`（站長自己的帳號，審核頁用；未設定則無人可審核）；未設定寄信時（本機開發／CI／正式尚未填 key 的過渡期）註冊自動視為已驗證、不寄信，填好 key 重新部署後即強制 email 驗證。本機想測驗證流程可設 `MAIL_LOG_LINKS=true`，驗證連結會印在後端 log（正式環境不要開，會把 token 寫進 log）。

## 如何啟動（本機）

### 方式一：Docker Compose（一鍵啟動完整網站，clone 重現推薦）

```bash
git clone https://github.com/AnakinYen0329/mrt-photo-map.git
cd mrt-photo-map
cp .env.example .env   # 全部換成自己的強密碼與 JWT_SECRET（openssl rand -base64 48），不要提交 .env
docker compose up --build
# 網站：http://localhost:5173（前端 nginx，/api 反向代理到後端）
# demo 帳號：demo / demo1234（本機示範密碼，含淡水/圓山/台北101/國父紀念館 4 張範例照片）
# API：http://localhost:8083 ，Swagger：http://localhost:5173/swagger-ui.html
# MinIO 控制台：http://localhost:9001
```

compose 會起 frontend + app + PostgreSQL + Redis + MinIO 相容儲存五個服務，
並自動種 demo 帳號與 4 張範例照片（`DEMO_SEED_ENABLED` 預設 true，冪等、重啟不重複）。
自己註冊的帳號想當管理員審核檢舉，在 `.env` 設 `ADMIN_USERNAME=你的帳號` 後重啟。
**對外公開部署務必設 `DEMO_SEED_ENABLED=false`**，不要留已知密碼的 demo 帳號。

> ✅ 已驗證：GitHub Actions 的 docker-integration job 已實跑 `docker compose up`，驗證 PostgreSQL / Redis / MinIO 相容儲存的真實連線（車站查詢、註冊登入、照片上傳存入物件儲存並讀回、評分）。註：MinIO 官方映像已從 Docker Hub 移除，compose 改用 S3 相容的社群 fork 映像 Silo，`MINIO_*` 設定不變。

### 方式二：本機開發（後端 + 前端分開跑）

後端（需要 Java 21、Maven；密碼與 JWT secret 沒有預設值，必須用環境變數提供，缺了會直接啟動失敗；測試則自動用 H2 與測試專用 secret）：

```bash
export SPRING_DATASOURCE_PASSWORD=你的資料庫密碼
export JWT_SECRET=$(openssl rand -base64 48)
export MINIO_ACCESS_KEY=... MINIO_SECRET_KEY=...   # 用本機儲存可改設 STORAGE_TYPE=local
mvn spring-boot:run    # Port 8083
```

前端（需要 Node.js；開發時 Vite proxy 把 `/api` 與 `/uploads` 轉到 `localhost:8083`，所以後端要先跑。正式部署時後端 CORS 只允許 `CORS_ALLOWED_ORIGINS` 白名單內的前端網域）：

```bash
cd frontend
npm install
npm run dev            # http://localhost:5173
```

開啟網站後的使用方式：

1. 點「登入／註冊」→「還沒有帳號？去註冊」，填帳號、email 與密碼（至少 8 個字元）完成註冊；有設定寄信時到信箱點驗證連結（沒收到看垃圾信件匣，可重寄）。
2. 用帳號或 email 登入（token 存於 localStorage，access token 過期會自動用 refresh token 續期；導覽列會顯示帳號與登出）。
3. 到「上傳照片」選車站、上傳 1 張手機照片；到「動態牆」或地圖點車站看照片、按讚、評 1–10 分。
4. 在地圖點車站可追蹤該站；到「個人頁」回看自己上傳的貼文、追蹤的車站與追蹤車站的最新照片。

## API 一覽

公開（不需登入）：

| 方法 | 路徑 | 說明 |
| --- | --- | --- |
| GET | `/api/stations` | 全部車站（132 筆） |
| GET | `/api/stations/{id}` | 單一車站，查不到回 404 |
| GET | `/api/stations/{id}/posts` | 某車站的貼文，最新在前 |
| GET | `/api/feed?page=0&size=20&sort=latest` | 動態牆，sort=latest 最新／top 最高分／likes 最多讚（排除隱藏貼文） |
| GET | `/api/posts/{id}/ratings` | 評分統計（平均分、評分人數） |
| GET | `/uploads/**` | 本機備援儲存的照片 |

需登入（Header 帶 `Authorization: Bearer <token>`）：

| 方法 | 路徑 | 說明 |
| --- | --- | --- |
| POST | `/api/auth/register` | 註冊（帳號+email+密碼），帳號/email 重複回 409，寄驗證信 |
| POST | `/api/auth/login` | 登入（帳號或 email）回 access+refresh token，帳密錯誤回 401 |
| POST | `/api/auth/refresh` | refresh token 輪替換新 token |
| POST | `/api/auth/logout` | 登出，撤銷 refresh token（204） |
| POST | `/api/auth/verify-email` | 以驗證信 token 完成 email 驗證 |
| POST | `/api/auth/forgot-password` | 寄密碼重設信（永遠回相同訊息防列舉） |
| POST | `/api/auth/reset-password` | 以重設 token 設定新密碼，撤銷全部 refresh |
| POST | `/api/auth/resend-verification` | 重寄驗證信（需登入，每小時 3 次） |
| POST | `/api/auth/email` | 綁定／更換 email（需登入，重新驗證） |
| POST | `/api/auth/change-password` | 改密碼（需登入，驗舊密碼，撤銷其他裝置 refresh） |
| GET | `/api/auth/me` | 我的帳號資料（需登入） |
| POST | `/api/posts` | 上傳貼文（multipart：`stationId`、`caption` 可選、`photos` 1 個檔案） |
| PATCH | `/api/posts/{id}` | 編輯自己的貼文說明（限作者，別人 403） |
| DELETE | `/api/posts/{id}` | 刪除自己的貼文連照片物件（限作者，204） |
| POST | `/api/posts/{id}/like` | 按讚 toggle（再按一次取消） |
| DELETE | `/api/posts/{id}/like` | 取消按讚（冪等） |
| POST | `/api/posts/{id}/rate` | 評分 `{"score":8}`，1–10 分 |
| POST | `/api/posts/{id}/report` | 檢舉貼文（理由代碼；重複檢舉 409，達 3 人自動隱藏） |
| GET | `/api/admin/reports` | 檢舉清單（管理員，非管理員 403） |
| POST | `/api/admin/posts/{id}/hide` | 下架貼文（管理員） |
| POST | `/api/admin/posts/{id}/restore` | 恢復貼文（管理員） |
| GET | `/api/me/profile` | 個人頁：自己的貼文、追蹤車站、追蹤車站最新貼文（最多 20 篇） |
| GET | `/api/me/follows` | 我追蹤的車站清單 |
| POST | `/api/me/follows/{stationId}` | 追蹤車站（冪等，車站不存在回 404） |
| DELETE | `/api/me/follows/{stationId}` | 取消追蹤車站（冪等，車站不存在回 404） |

範例：

```bash
# 註冊 + 登入（範例密碼僅供示範，正式使用請換自己的強密碼）
curl -X POST localhost:8083/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"username":"matthew","email":"matthew@example.com","password":"secret123"}'
curl -X POST localhost:8083/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"matthew","password":"secret123"}'
# 回應 200：{"token":"eyJhbGciOi...","refreshToken":"...","username":"matthew",
#  "email":"matthew@example.com","emailVerified":false}

# 上傳一篇 1 張照片的貼文
curl -X POST localhost:8083/api/posts \
  -H "Authorization: Bearer $TOKEN" \
  -F stationId=1 -F caption="動物園站的日落" \
  -F photos=@taipei101.jpg
# 回應 201：{"id":1,"username":"matthew","stationId":1,"stationName":"動物園",
#  "caption":"動物園站的日落","photos":[{"photoUrl":"...","thumbnailUrl":"..."}],
#  "likeCount":0,"averageRating":null,"ratingCount":0,"createdAt":"..."}

# 評分（再評一次是改分數）
curl -X POST localhost:8083/api/posts/1/rate \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"score":8}'
# 回應 200：{"postId":1,"username":"matthew","score":8,"averageRating":8.0,"ratingCount":1}
```

上傳規則細節：只收 JPG / PNG / WebP（其他格式回 400）；單檔上限 10MB（超過回 400）；一篇 1 張、每人每站最多 1 張（超過回 400）；任一張不合格整篇擋下；車站不存在回 404。舊版單張欄位 `photo` 仍相容。WebP 因標準 ImageIO 讀不到，跳過壓縮與縮圖，仍可正常上傳。

## 測試

```bash
mvn test               # 後端 72 個測試（H2 + 本機儲存，不需要 PostgreSQL/Redis/MinIO）
cd frontend && npm test   # 前端 57 個測試（Vitest + Testing Library）
cd frontend && npm run build
```

測試涵蓋：階段二功能完整（作者編輯/刪除貼文連照片物件、別人操作 403、取消按讚與 likedByMe、動態牆最高分/最多讚排序、檢舉重複 409/達 3 人自動隱藏/公開端點 404、管理員清單與下架恢復、非管理員 403、Swagger 文件、demo 種子冪等、前端編輯/刪除/檢舉/排序/審核頁/喚醒提示）、帳號專業化（email 驗證前上傳/按讚/評分/追蹤 403、驗證後放行、token 一次性、重寄限流、忘記密碼防列舉與重設、refresh 輪替與重用撤銷、登出撤銷、改密碼、舊帳號無 email 不鎖死、前端密碼強度/顯示切換/自動 refresh）、EXIF Orientation 轉正（直式 JPG/PNG 上傳後存檔為直式）、車站查詢與環狀線、註冊登入流程、重複註冊 409、密碼錯誤 401、未登入上傳／評分 401、上傳格式與大小檢查、每站每人上限、動態牆排序、重複按讚不重複計數、評分平均與一人一票改分、分數超出範圍 400、留言端點已移除、Redis 掛掉降級、MinIO 失敗退回本機、每人每站最多 1 張、貼文回應顯示上傳者帳號且不含密碼、前端搜尋、評分元件、上傳者顯示與註冊／登入頁（註冊成功、帳號重複 409、登入存 JWT、帳密錯誤 401、密碼太短擋下）、追蹤車站（未登入 401、冪等、重新登入保留、轉乘站同名去重、取消追蹤、車站不存在 404）、個人頁（只顯示自己的貼文、追蹤車站最新照片、空狀態）與前端追蹤按鈕／個人頁元件。

### CI（GitHub Actions）

push 到 `main`、Pull Request 或手動觸發時，`.github/workflows/ci.yml` 執行三個 job，三個 job 全部通過（2026-12-13）：

| Job | 內容 | 結果 |
| --- | --- | --- |
| `backend-tests` | Java 21，`mvn -B test`，後端 72 個測試 | ✅ 通過 |
| `frontend-tests` | Node 22，`npm ci`、`npm test`（前端 57 個測試）、`npm run build` | ✅ 通過 |
| `docker-integration` | `docker compose up --build` 起 app + PostgreSQL + Redis + MinIO 相容儲存（Silo），驗證車站查詢 132 筆、註冊登入、照片上傳存入物件儲存並讀回、評分（compose 含前端與 demo 種子，一併建置啟動） | ✅ 通過 |

Docker 真實連線（PostgreSQL / Redis / MinIO 相容儲存）已由 `docker-integration` job 實跑驗證，不是只靠本機單元測試推測。

## 車站資料來源

- 台北捷運：臺北市資料大平臺「臺北捷運車站資料服務」（data.taipei，政府資料開放授權條款-第1版）。118 筆、109 個實體車站：122 個路線車站代碼（文湖 24、淡水信義 28＋新北投支線 1、松山新店 19＋小碧潭 1、中和新蘆 26、板南 23），西門、中正紀念堂、古亭、東門 4 個轉乘站算 1 站，其餘轉乘站各有第二路線的 entry，122−4=118。
- 環狀線第一階段 Y07–Y20 共 14 站（不算在官方 118 裡）另外補入，座標取自臺北捷運公司車站資訊頁；補完總共 132 筆、119 個實體車站。沒有編造座標。

## 安全與部署前清單

部署前已做過一輪安全檢查（2026-12-12），重點如下：

**已內建的保護**
- **Secret 沒有預設值**：資料庫密碼、MinIO key、`JWT_SECRET` 必須用環境變數提供，缺了直接啟動失敗；`JWT_SECRET` 至少 32 bytes（`openssl rand -base64 48` 產生）。`.env.example` 只有佔位字串，docker compose 在變數未設定時直接報錯。repo 內沒有真實憑證（CI 用的是公開的測試值，正式環境不可沿用）。
- **認證授權**：密碼 BCrypt 雜湊；access token（JWT）30 分鐘、refresh token 7 天存資料庫雜湊並輪替、登出撤銷、重用已撤銷 token 撤銷全部 refresh；email 驗證/密碼重設 token 一次性、只存 SHA-256 雜湊、分別 24 小時/1 小時過期；未驗證 email 不能上傳、按讚、評分、追蹤（403）；公開端點只有查詢類 GET 與註冊/登入/驗證/忘記密碼等帳號入口，上傳、按讚、評分、追蹤、個人頁都需登入；個人頁/追蹤只用登入者身分查詢，沒有可竄改的 user id 參數（無 IDOR）。登入與忘記密碼失敗回統一訊息，不洩漏帳號/email 是否存在；帳號本身是公開顯示名稱，重複註冊回 409。
- **內容審核**：檢舉達 3 人自動隱藏、管理員下架/恢復；管理員帳號由 `ADMIN_USERNAME` 環境變數指定、未設定無人可審核（fail closed），程式不寫死帳號密碼。demo 種子只在 compose 本機開啟，正式環境預設關閉。
- **Rate limit**：註冊每 IP 每小時 30 次、登入失敗同 IP＋帳號 15 分鐘 10 次鎖定、上傳每帳號每小時 60 次、重寄驗證信與忘記密碼每小時 3 次（可用環境變數調整）。
- **上傳檢查**：格式以檔案內容 magic bytes 判定並實際解碼驗證，不信任副檔名/Content-Type；單檔 10MB、像素上限防解壓縮炸彈；存檔前先依 EXIF Orientation 轉正照片方向（手機直式照片不會變橫式），再重新編碼去除 EXIF（含 GPS 定位），WebP 移除 EXIF/XMP chunk；檔名由伺服器產生 UUID；caption 上限 500 字；動態牆分頁 size 上限 50。
- **Web 安全**：CORS 白名單（`CORS_ALLOWED_ORIGINS`，不要用 `*`）；CSP、`X-Content-Type-Options: nosniff`、Referrer-Policy、Permissions-Policy 標頭；錯誤回應不洩漏 stack trace 與內部訊息；JPA 參數化查詢（無字串拼接 SQL）；前端不用 `dangerouslySetInnerHTML`。
- **Docker**：app 以非 root 使用者執行、唯讀檔案系統、drop capabilities；PostgreSQL/Redis/MinIO 的 port 只綁 `127.0.0.1`，不對外公開。

**部署前必做（依序）**
1. 所有 secret 用部署平台的環境變數/secret 管理注入，全部換新值，不要沿用任何範例或 CI 測試值；`.env` 不要提交。
2. 全站 HTTPS（前端、後端 API、照片網址），`CORS_ALLOWED_ORIGINS` 只填正式前端網域。
3. 資料庫、Redis、物件儲存用託管服務並開認證與 TLS（Redis 例如設 `SPRING_DATA_REDIS_PASSWORD`、`SPRING_DATA_REDIS_SSL_ENABLED=true`）；物件儲存 key 只給該 bucket 的最小權限，不要用 root key。
4. 在可信反向代理（Render/Railway 等）後面時設 `SERVER_FORWARD_HEADERS_STRATEGY=framework`，rate limit 才能拿到真實 IP；直接對外時保持 `none`。
5. 資料庫備份與還原演練；schema 變更前先寫遷移（目前無 Flyway，`ddl-auto=update` 只做加法變更：新欄位帶 default、新表自動建立，不刪既有資料；email 欄位即以此方式上線，舊帳號自動已驗證）。
   另外在後端平台設 `BREVO_API_KEY`、`MAIL_FROM`、`FRONTEND_BASE_URL` 才會真的寄驗證信並強制驗證；未設定時註冊自動已驗證（過渡模式），正式上線務必填好。
6. 上線前跑一次 `mvn test`、`npm test` 與 GitHub Actions，確認三個 job 全過；之後定期更新依賴（Spring Boot、npm 套件）修補已知漏洞。
7. 設定 `ADMIN_USERNAME` 為站長帳號並確認審核頁可用；確認 `DEMO_SEED_ENABLED` 在正式環境為 false（未設定即 false）。

## 求職說明（Java 後端）

**面試一句話**：我用 Java 21 / Spring Boot 做了一個已上線的台北捷運拍照地圖——119 個實體站上傳照片、1–10 分評分、email 驗證帳號、檢舉審核，後端 PostgreSQL + Redis + S3 相容物件儲存，前端 React/TypeScript，Docker Compose 一鍵重現，GitHub Actions 三個 job 驗證，後端 72、前端 57 個測試。

### 技能對照表（職缺關鍵字 → 實作位置）

| 職缺關鍵字 | 本專案實作 | 位置 |
| --- | --- | --- |
| Java 21 / Spring Boot 3 | Spring Boot 3.5.16、分層架構 Controller→Service→Repository、DTO 隔離輸入 | `src/main/java/com/yensf/mrtmap/`、`dto/Dtos.java`、`pom.xml` |
| Spring Security / JWT | BCrypt、30 分鐘 access JWT + 7 天 refresh token（DB 存雜湊、輪替、登出撤銷、重用偵測撤銷全部） | `security/SecurityConfig.java`、`security/JwtService.java`、`security/JwtAuthenticationFilter.java`、`service/AuthService.java` |
| Email 驗證 / 交易型郵件 | Brevo API 寄驗證信與密碼重設信、token 一次性只存 SHA-256 雜湊、未驗證 403 守門、忘記密碼防列舉 | `service/BrevoMailService.java`、`service/MailService.java`、`service/VerifiedUserGuard.java`、`model/AuthToken.java` |
| Spring Data JPA / PostgreSQL | 11 個實體、唯一約束（評分/按讚/檢舉/追蹤一人一次）、參數化查詢防 SQL injection | `model/`、`repository/` |
| Redis 快取與降級 | 車站/動態牆/統計快取 TTL 300 秒，Redis 掛掉 try/catch 降級查資料庫不報錯 | `cache/CacheService.java` |
| S3 相容物件儲存 | 正式 Cloudflare R2、本機 MinIO 相容 Silo、寫入失敗退回本機 `uploads/`、刪貼文連物件刪除 | `storage/MinioPhotoStorage.java`、`storage/LocalPhotoStorage.java`、`storage/PhotoStorage.java` |
| REST API / Swagger | 分頁與排序參數、冪等 toggle、正確狀態碼（400/401/403/404/409）、springdoc-openapi Swagger UI | `controller/`、`config/OpenApiConfig.java` |
| Bean Validation / 全域例外處理 | DTO 驗證、統一錯誤格式、不洩漏 stack trace | `dto/Dtos.java`、`controller/GlobalExceptionHandler.java` |
| 安全（限流/標頭/CORS） | 註冊/登入/上傳/重寄限流、CORS 白名單、CSP 等安全標頭、上傳 magic bytes 驗證與去 EXIF/GPS、secret 無預設值 | `security/RateLimiter.java`、`security/SecurityConfig.java`、`service/PostService.java` |
| Docker Compose | frontend + app + PostgreSQL + Redis + 物件儲存五服務、healthcheck、demo 種子、非 root 執行 | `docker-compose.yml`、`Dockerfile` |
| GitHub Actions CI | 後端測試、前端測試+build、Docker Compose 整合（真實連線驗證）三 job | `.github/workflows/ci.yml` |
| 測試 JUnit / MockMvc / Vitest | 後端 72 個（帳號、安全、評分、檢舉審核、EXIF 方向等）、前端 57 個 | `src/test/java/com/yensf/mrtmap/`、`frontend/src/**/*.test.tsx` |
| React / TypeScript | X 風格手機優先介面、Leaflet 地圖、自動 refresh token、OG 分享預覽 | `frontend/src/` |

### 系統架構圖

```mermaid
flowchart LR
    U[使用者手機/瀏覽器] --> FE[React + TypeScript<br/>Vercel]
    FE -->|REST /api + JWT| BE[Spring Boot 3.5 / Java 21<br/>Render Docker]
    BE --> DB[(PostgreSQL<br/>Neon)]
    BE --> RD[(Redis 快取<br/>Upstash，掛掉降級)]
    BE --> S3[S3 相容物件儲存<br/>Cloudflare R2 照片]
    BE --> MAIL[Brevo<br/>驗證信/重設信]
    GH[GitHub Actions CI] -.後端/前端/Docker 整合.-> BE
```

### 資料模型（ER 圖）

```mermaid
erDiagram
    USER ||--o{ POST : 上傳
    STATION ||--o{ POST : 車站照片
    POST ||--|{ POST_PHOTO : 照片檔案
    USER ||--o{ RATING : 評分
    POST ||--o{ RATING : 被評分
    USER ||--o{ POST_LIKE : 按讚
    POST ||--o{ POST_LIKE : 被按讚
    USER ||--o{ POST_REPORT : 檢舉
    POST ||--o{ POST_REPORT : 被檢舉
    USER ||--o{ STATION_FOLLOW : 追蹤
    STATION ||--o{ STATION_FOLLOW : 被追蹤
    USER ||--o{ AUTH_TOKEN : 驗證/重設token雜湊
    USER ||--o{ REFRESH_TOKEN : refresh雜湊
```

唯一約束：`ratings(post_id,user_id)`、`post_likes(post_id,user_id)`、`post_reports(post_id,reporter_id)`、`station_follows(user_id,station_id)`，一人一票/一讚/一檢舉由資料庫做第二層保障；每人每站 1 張由 service 層計數檢查（超過回 400）。

### 設計決策與取捨

- **為什麼單體架構、不是微服務**：單一產品、免費部署、流量未知，單體部署與除錯成本最低；分散式是另一個秒殺電商作品的主題，不硬把這個作品講成微服務。模組邊界已用 package 分層（controller/service/repository/security/storage/cache），未來拆分有切點。
- **為什麼照片不存資料庫**：照片是大型二進位，存物件儲存（R2）便宜、可公開讀取走 CDN 式網址，DB 只存 URL 與 metadata；上傳失敗退回本機是可用性降級，但正式環境退回暫存會消失，所以儲存錯誤有 log 可查。
- **為什麼 Redis 掛掉降級而不是報錯**：快取是加速層、不是資料來源；Redis 不可用時查 PostgreSQL 仍正確，只是慢一點。可用性優先於效能。
- **為什麼評分不用留言**：產品定位是快速幫車站照片打分推廣捷運，1–10 分一人一票、再評改分，唯一約束防重複計票；也降低內容審核負擔。
- **Token 只存雜湊**：email 驗證、密碼重設、refresh token 的明文只出現在信件/回應一次，DB 存 SHA-256 雜湊，DB 外洩也無法直接拿 token 登入；refresh 輪替＋重用偵測是竊取防護。
- **JWT 存 localStorage 的取捨**：前後端不同網域（Vercel/Render）下實作簡單；風險是 XSS 可偷 token，緩解方式是 access 只活 30 分鐘、refresh 可撤銷、CSP 標頭、前端不用 `dangerouslySetInnerHTML`。更嚴格可改 httpOnly cookie + CSRF 防護，列為改善方向。
- **EXIF 轉正＋去 GPS**：手機直式照片靠 EXIF Orientation 標記方向，重新編碼前先旋轉像素再移除 EXIF，兼顧顯示正確與定位隱私。

### 真實除錯經驗

- **MinIO 官方映像從 Docker Hub 移除**：CI docker-integration 拉不到 `minio/minio:latest`，改用 S3 相容社群 fork Silo，`MINIO_*` 設定不變；測試斷言同步更新而不是弱化。
- **R2 不支援 PutBucketPolicy＋金鑰 401**：上傳先設 bucket 公開政策在 R2 失敗、整次儲存退回 Render 暫存造成破圖；改為 best-effort 不擋寫入、加 fallback log，再由 log 查出 R2 金鑰 401，重新產生最小權限 token 後照片網址確認為 r2.dev。
- **直式照片變橫式**：重新編碼移除 EXIF 時沒先套用 Orientation；修法是解析 JPG APP1/PNG eXIf 的 Orientation 1–8 先轉正像素，並加測試驗證存檔尺寸為直式。
- **OkHttp 版本衝突**：Spring Boot 3.5.16 管理的 OkHttp 5.1.0 空 jar 與 MinIO SDK 需要的 OkHttp 4 不相容、CI 編譯失敗；在 `pom.xml` 明確 pin OkHttp 4.12.0 覆寫管理版本。

### 面試追問答法

- 「為什麼用 Redis？」→ 快取車站清單與動態牆等讀多寫少資料，TTL 300 秒；掛掉降級查 DB，正確性不依賴快取。
- 「JWT 流程？」→ 登入發 30 分鐘 access + 7 天 refresh（雜湊存 DB）；前端 401 自動 refresh 輪替；登出撤銷 refresh；舊 refresh 被重用代表可能被偷，撤銷該帳號全部 refresh。
- 「怎麼防重複評分？」→ service 先查既有評分改分，DB 唯一約束 `(post_id,user_id)` 做第二層保障。
- 「上傳安全怎麼做？」→ magic bytes＋實際解碼驗證格式、10MB 與像素上限、UUID 檔名、EXIF 轉正後去 GPS、限流、未驗證 email 403。
- 「部署架構？」→ 前後端分離五平台免費方案（Vercel/Render/Neon/Upstash/R2），secret 只進平台環境變數；免費後端會休眠是已知取捨，前端有喚醒提示。

## 目前限制（誠實寫）

- Docker Compose 與 PostgreSQL / Redis / MinIO 相容儲存（Silo 映像，官方 MinIO 映像已從 Docker Hub 移除）真實連線已由 GitHub Actions docker-integration job 實跑驗證；本機開發沙箱本身無 Docker，未在本機實跑。
- 資料庫 `ddl-auto` 預設 `update`（重啟不刪資料），車站種子重跑不會重複；但 schema 變更沒有遷移腳本（Flyway/Liquibase），正式資料要保留時，改欄位前需自行規劃遷移。
- access/refresh token 存於瀏覽器 localStorage；access token 已縮短為 30 分鐘、refresh token 可撤銷與輪替，但前端若有 XSS，token 仍可能被偷。後端已加 CSP 等安全標頭，前端顯示使用者輸入一律走 React 跳脫（不用 `dangerouslySetInnerHTML`）。改/重設密碼只撤銷 refresh token，已發 access token 最多再活 30 分鐘。
- email 驗證信走 Brevo 免費方案、用驗證過的個人 email 寄件（尚無自有網域 SPF/DKIM），初期可能進垃圾信件匣；`BREVO_API_KEY` 未填入正式環境前，註冊自動已驗證、不寄信。
- 正式環境 Redis（Upstash）流程尚未實測驗證：CI 已驗證本機 compose 的 Redis 真實連線與降級邏輯，但正式站快取命中/降級行為未實際量測，不宣稱已驗證。
- Rate limit 是單機記憶體計數，多實例部署時需改用 Redis 或閘道層限制。
- 照片 bucket 為公開讀取（照片本來就公開顯示），寫入需 key；上傳時已去除 EXIF/GPS，但照片內容本身仍可能透露位置，公開前請自行確認。
- 內容審核為人工流程（檢舉達門檻自動隱藏＋管理員下架/恢復），沒有 AI 自動審核、封鎖帳號與申訴流程；檢舉門檻 3 人為寫死常數。

## 專案結構

```text
mrt-photo-map/
├── src/main/java/com/yensf/mrtmap/
│   ├── controller/   # Auth / Station / Post / Profile / Admin（審核）API
│   ├── service/      # 帳號（Auth/Mail/驗證守門）、車站、貼文、追蹤與個人頁邏輯
│   ├── model/        # Station / User / Post / PostPhoto / PostLike / Rating / PostReport / StationFollow / AuthToken / RefreshToken
│   ├── repository/   # Spring Data JPA
│   ├── security/     # JWT 產生驗證、Spring Security 設定
│   ├── cache/        # Redis 快取（降級查資料庫）
│   └── storage/      # MinIO / 本機照片儲存
├── src/main/resources/   # application.properties、data.sql（132 筆車站）
├── src/test/             # 後端 72 個測試
├── frontend/             # React + TypeScript + Leaflet（見 frontend/README.md）
├── docs/images/
│   ├── screens/          # README 網站畫面範例（地圖／動態牆／上傳／註冊登入示意圖）
│   └── examples/         # README 範例照片（淡水、圓山、台北101/世貿、國父紀念館）
├── .github/workflows/    # ci.yml（後端／前端測試 + Docker 整合驗證）
├── docker-compose.yml    # frontend + app + PostgreSQL + Redis + MinIO 相容儲存（Silo），含 demo 種子
├── Dockerfile
└── .env.example          # 環境變數範本（複製為 .env 後改值）
```
