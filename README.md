# 🚇 捷運拍照地圖 MRT Photo Map

台北捷運照片地圖，小型 Twitter：在台北捷運每一站用手機拍一張照片上傳，大家在地圖上看各站的照片、按讚、評 1–10 分，一起推廣台北捷運。

- 車站：**132 筆資料、119 個實體車站**（台北捷運 118 筆／109 實體站 ＋ 環狀線第一階段 14 站）
- 後端：Java 21 / Spring Boot 3.3.5 / Spring Security + JWT / Spring Data JPA / PostgreSQL / Redis / MinIO
- 前端：React 19 + TypeScript + Vite + Leaflet（手機優先）
- 測試：後端 29 個、前端 12 個，皆已實測通過（2026-12-12）

## 畫面範例

以下為作者實際拍攝、上傳到對應車站的照片，示範照片在地圖車站詳情與動態牆貼文中的樣子：

| 淡水站（R28）— 淡水河橋景 | 台北101/世貿站（R03）— 台北101夜景 |
| --- | --- |
| ![淡水站畫面範例](docs/images/examples/tamsui.jpg) | ![台北101/世貿站畫面範例](docs/images/examples/taipei101.jpg) |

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
- **動態牆**：最新貼文在前、分頁載入；照片卡片顯示平均分、評分人數、按讚數，一篇 2 張照片可左右切換。
- **照片評分 1–10 分**（沒有留言）：一人一票，再評是改分數，不會重複計票。
- **按讚**：冪等操作，重複按讚不重複計數。
- **上傳照片**：登入後選車站，一次上傳 1–2 張（同一篇貼文），手機可開後鏡頭直接拍。只收 JPG / PNG / WebP，單檔上限 10MB；每人每站最多 2 張（照照片總數算）。上傳後自動壓縮（最長邊 1920px）並產生 400px 縮圖。
- **登入／註冊**：JWT 認證（效期 24 小時），密碼以 BCrypt 雜湊儲存；沒登入不能發文、按讚、評分。
- **快取與儲存降級**：Redis 快取車站、動態牆、讚數與評分統計，Redis 掛掉自動降級查資料庫；照片存 MinIO（S3 相容），寫不進去自動退回本機 `uploads/`。

## 技術架構

```text
┌─────────────────────────────┐      ┌──────────────────────────────────────┐
│  frontend/                  │      │  後端 Spring Boot（Port 8083）        │
│  React + TypeScript + Vite  │ ───▶ │  Controller → Service → Repository   │
│  Leaflet 地圖（手機優先）    │ /api │  Spring Security + JWT               │
└─────────────────────────────┘      └──────┬──────────┬──────────┬─────────┘
                                            │          │          │
                                     PostgreSQL      Redis      MinIO 相容
                                     （車站/貼文/    （快取，    （Silo，照片，
                                      評分/按讚）     掛掉降級）   失敗退回本機）
```

| 層 | 技術 |
| --- | --- |
| 後端 | Java 21、Spring Boot 3.3.5、Spring Web、Spring Security + JWT（JJWT）、Spring Data JPA、Bean Validation、Maven |
| 資料庫 | PostgreSQL 16（正式）；測試用 H2 in-memory |
| 快取 | Redis 7（TTL 300 秒，全部操作 try/catch 降級） |
| 照片儲存 | MinIO 相容物件儲存（S3 API，bucket `mrt-photos`）；Docker Compose 使用 Silo 映像（官方 MinIO 映像已從 Docker Hub 移除）；失敗退回本機 `uploads/` |
| 前端 | React 19、TypeScript、Vite 8、react-leaflet 5 + Leaflet 1.9、Vitest |
| 部署／CI | Docker Compose（app + PostgreSQL + Redis + MinIO 相容儲存，含 healthcheck）；GitHub Actions |

## 如何啟動

### 方式一：Docker Compose（一鍵啟動後端全套）

```bash
cp .env.example .env   # 改成自己的密碼與 JWT_SECRET，不要提交 .env
docker compose up --build
# API：http://localhost:8083
# MinIO 控制台：http://localhost:9001
```

> ✅ 已驗證：GitHub Actions 的 docker-integration job 已實跑 `docker compose up`，驗證 PostgreSQL / Redis / MinIO 相容儲存的真實連線（車站查詢、註冊登入、照片上傳存入物件儲存並讀回、評分）。註：MinIO 官方映像已從 Docker Hub 移除，compose 改用 S3 相容的社群 fork 映像 Silo，`MINIO_*` 設定不變。

### 方式二：本機開發（後端 + 前端分開跑）

後端（需要 Java 21、Maven；資料庫預設連 PostgreSQL，本機沒裝可用環境變數改連線，測試則自動用 H2）：

```bash
mvn spring-boot:run    # Port 8083
```

前端（需要 Node.js；後端沒開 CORS，開發時 Vite proxy 把 `/api` 與 `/uploads` 轉到 `localhost:8083`，所以後端要先跑）：

```bash
cd frontend
npm install
npm run dev            # http://localhost:5173
```

## API 一覽

公開（不需登入）：

| 方法 | 路徑 | 說明 |
| --- | --- | --- |
| GET | `/api/stations` | 全部車站（132 筆） |
| GET | `/api/stations/{id}` | 單一車站，查不到回 404 |
| GET | `/api/stations/{id}/posts` | 某車站的貼文，最新在前 |
| GET | `/api/feed?page=0&size=20` | 動態牆，最新在前 |
| GET | `/api/posts/{id}/ratings` | 評分統計（平均分、評分人數） |
| GET | `/uploads/**` | 本機備援儲存的照片 |

需登入（Header 帶 `Authorization: Bearer <token>`）：

| 方法 | 路徑 | 說明 |
| --- | --- | --- |
| POST | `/api/auth/register` | 註冊，帳號重複回 409 |
| POST | `/api/auth/login` | 登入回 JWT，帳密錯誤回 401 |
| POST | `/api/posts` | 上傳貼文（multipart：`stationId`、`caption` 可選、`photos` 1–2 個檔案） |
| POST | `/api/posts/{id}/like` | 按讚（冪等） |
| POST | `/api/posts/{id}/rate` | 評分 `{"score":8}`，1–10 分 |

範例：

```bash
# 註冊 + 登入
curl -X POST localhost:8083/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"username":"matthew","password":"secret123"}'
curl -X POST localhost:8083/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"matthew","password":"secret123"}'
# 回應 200：{"token":"eyJhbGciOi...","username":"matthew"}

# 上傳一篇帶 2 張照片的貼文
curl -X POST localhost:8083/api/posts \
  -H "Authorization: Bearer $TOKEN" \
  -F stationId=1 -F caption="動物園站的日落" \
  -F photos=@taipei101.jpg -F photos=@sunset.jpg
# 回應 201：{"id":1,"username":"matthew","stationId":1,"stationName":"動物園",
#  "caption":"動物園站的日落","photos":[{"photoUrl":"...","thumbnailUrl":"..."}, ...],
#  "likeCount":0,"averageRating":null,"ratingCount":0,"createdAt":"..."}

# 評分（再評一次是改分數）
curl -X POST localhost:8083/api/posts/1/rate \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"score":8}'
# 回應 200：{"postId":1,"username":"matthew","score":8,"averageRating":8.0,"ratingCount":1}
```

上傳規則細節：只收 JPG / PNG / WebP（其他格式回 400）；單檔上限 10MB（超過回 400），整個請求上限 21MB；一篇最多 2 張、每人每站最多 2 張（照照片總數算，超過回 400）；任一張不合格整篇擋下；車站不存在回 404。舊版單張欄位 `photo` 仍相容。WebP 因標準 ImageIO 讀不到，跳過壓縮與縮圖，仍可正常上傳。

## 測試

```bash
mvn test               # 後端 29 個測試（H2 + 本機儲存，不需要 PostgreSQL/Redis/MinIO）
cd frontend && npm test   # 前端 12 個測試（Vitest + Testing Library）
cd frontend && npm run build
```

測試涵蓋：車站查詢與環狀線、註冊登入流程、重複註冊 409、密碼錯誤 401、未登入上傳／評分 401、上傳格式與大小檢查、每站每人上限、動態牆排序、重複按讚不重複計數、評分平均與一人一票改分、分數超出範圍 400、留言端點已移除、Redis 掛掉降級、MinIO 失敗退回本機、一篇帶 2 張照片、前端搜尋與評分元件。

### CI（GitHub Actions）

push 到 `main`、Pull Request 或手動觸發時，`.github/workflows/ci.yml` 執行三個 job，最新一次三個 job 全部通過（2026-12-12）：

| Job | 內容 | 結果 |
| --- | --- | --- |
| `backend-tests` | Java 21，`mvn -B test`，後端 29 個測試 | ✅ 通過 |
| `frontend-tests` | Node 22，`npm ci`、`npm test`（前端 12 個測試）、`npm run build` | ✅ 通過 |
| `docker-integration` | `docker compose up --build` 起 app + PostgreSQL + Redis + MinIO 相容儲存（Silo），驗證車站查詢 132 筆、註冊登入、照片上傳存入物件儲存並讀回、評分 | ✅ 通過 |

Docker 真實連線（PostgreSQL / Redis / MinIO 相容儲存）已由 `docker-integration` job 實跑驗證，不是只靠本機單元測試推測。

## 車站資料來源

- 台北捷運：臺北市資料大平臺「臺北捷運車站資料服務」（data.taipei，政府資料開放授權條款-第1版）。118 筆、109 個實體車站：122 個路線車站代碼（文湖 24、淡水信義 28＋新北投支線 1、松山新店 19＋小碧潭 1、中和新蘆 26、板南 23），西門、中正紀念堂、古亭、東門 4 個轉乘站算 1 站，其餘轉乘站各有第二路線的 entry，122−4=118。
- 環狀線第一階段 Y07–Y20 共 14 站（不算在官方 118 裡）另外補入，座標取自臺北捷運公司車站資訊頁；補完總共 132 筆、119 個實體車站。沒有編造座標。

## 目前限制（誠實寫）

- Docker Compose 與 PostgreSQL / Redis / MinIO 相容儲存（Silo 映像，官方 MinIO 映像已從 Docker Hub 移除）真實連線已由 GitHub Actions docker-integration job 實跑驗證；本機開發沙箱本身無 Docker，未在本機實跑。
- 沒有追蹤車站、個人頁面、取消按讚。
- 資料庫 `ddl-auto` 預設 `create-drop` 會重建資料表；已有正式資料要保留，需另外寫資料遷移，目前沒有遷移腳本。
- 後端沒開 CORS，前端開發靠 Vite proxy；正式部署需自行處理。
- `application.properties` 與 `.env.example` 裡的是開發用預設值，正式環境務必用環境變數覆寫密碼與 `JWT_SECRET`（至少 32 bytes 的 Base64 字串）。

## 專案結構

```text
mrt-photo-map/
├── src/main/java/com/yensf/mrtmap/
│   ├── controller/   # Auth / Station / Post API
│   ├── service/      # 車站、貼文（上傳、按讚、評分）邏輯
│   ├── model/        # Station / User / Post / PostPhoto / PostLike / Rating
│   ├── repository/   # Spring Data JPA
│   ├── security/     # JWT 產生驗證、Spring Security 設定
│   ├── cache/        # Redis 快取（降級查資料庫）
│   └── storage/      # MinIO / 本機照片儲存
├── src/main/resources/   # application.properties、data.sql（132 筆車站）
├── src/test/             # 後端 29 個測試
├── frontend/             # React + TypeScript + Leaflet（見 frontend/README.md）
├── docs/images/examples/ # README 範例照片（淡水、圓山、台北101/世貿、國父紀念館）
├── .github/workflows/    # ci.yml（後端／前端測試 + Docker 整合驗證）
├── docker-compose.yml    # app + PostgreSQL + Redis + MinIO 相容儲存（Silo）
├── Dockerfile
└── .env.example          # 環境變數範本（複製為 .env 後改值）
```
