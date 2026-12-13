# 🚇 捷運拍照地圖 MRT Photo Map

**線上體驗：https://mrt-photo-map.vercel.app**（免費方案，後端閒置休眠，首次開啟約等 1 分鐘）

台北捷運拍照地圖：註冊登入後，在 119 個實體車站各上傳一張手機照片，於地圖與動態牆瀏覽、按讚、評 1–10 分，推廣台北捷運。Java 後端作品集主打作品，已正式上線。

- 車站資料 132 筆／119 個實體站（官方 118 筆＋環狀線 14 站，座標取自官方資料）
- 後端 Java 21 / Spring Boot 3.5 / PostgreSQL / Redis / S3 相容物件儲存
- 前端 React + TypeScript + Vite + Leaflet，X 風格、手機優先
- 測試：後端 72 個、前端 57 個，GitHub Actions 三 job 全過

## 畫面範例

依實際介面繪製的示意圖（非真實截圖），照片為作者實拍。

| 地圖 | 動態牆（1–10 分評分） |
| --- | --- |
| ![地圖](docs/images/screens/map.jpg) | ![動態牆](docs/images/screens/feed.jpg) |

| 上傳（每站 1 張） | 註冊／登入 |
| --- | --- |
| ![上傳](docs/images/screens/upload.jpg) | ![註冊登入](docs/images/screens/auth.jpg) |

## 範例照片

| 淡水 R28 | 圓山 R14 |
| --- | --- |
| ![淡水](docs/images/examples/tamsui.jpg) | ![圓山](docs/images/examples/yuanshan.jpg) |

| 台北101/世貿 R03 | 國父紀念館 BL17 |
| --- | --- |
| ![台北101](docs/images/examples/taipei101.jpg) | ![國父紀念館](docs/images/examples/sun-yat-sen-memorial-hall.jpg) |

## 功能

- **地圖**：119 站、6 條路線，搜尋站名／路線／代碼，點站看照片、追蹤車站
- **動態牆**：最新／最高分／最多讚排序、分頁，顯示上傳者、平均分、讚數
- **評分**：1–10 分、一人一票、再評改分（無留言）；按讚可取消
- **上傳**：每人每站 1 張，相簿選圖或拍照，JPG/PNG/WebP、單檔 10MB；EXIF 方向自動轉正、去 GPS、壓縮＋縮圖
- **帳號**：email 驗證（Brevo 寄信，未驗證不可上傳／評分／按讚）、忘記／改密碼、JWT access 30 分鐘＋refresh 輪替撤銷
- **貼文管理**：編輯說明、刪除自己的貼文（連照片物件）；檢舉達 3 人自動隱藏，管理員審核下架／恢復
- **個人頁**：我的貼文、追蹤車站、追蹤車站最新照片
- **降級設計**：Redis 掛掉查資料庫；物件儲存失敗退回本機並留 log

## 技術架構

```mermaid
flowchart LR
    U[使用者] --> FE[React + TypeScript<br/>Vercel]
    FE -->|REST + JWT| BE[Spring Boot / Java 21<br/>Render]
    BE --> DB[(PostgreSQL<br/>Neon)]
    BE --> RD[(Redis<br/>Upstash)]
    BE --> S3[物件儲存<br/>Cloudflare R2]
    BE --> MAIL[Brevo<br/>驗證信]
```

| 層 | 技術 |
| --- | --- |
| 後端 | Java 21、Spring Boot 3.5、Spring Security + JWT、Spring Data JPA、Swagger |
| 資料 | PostgreSQL 16、Redis 7 快取（TTL 300s，降級查 DB） |
| 照片 | S3 相容儲存：正式 R2、本機 MinIO 相容 Silo |
| 前端 | React 19、TypeScript、Vite、Leaflet、Vitest |
| CI | GitHub Actions：後端、前端、Docker Compose 整合 |

## 快速開始

```bash
git clone https://github.com/AnakinYen0329/mrt-photo-map.git
cd mrt-photo-map
cp .env.example .env   # 換成自己的強密碼與 JWT_SECRET，勿提交 .env
docker compose up --build
# 網站 http://localhost:5173（demo / demo1234，含 4 張範例照片）
# Swagger http://localhost:5173/swagger-ui.html
```

Compose 起 frontend + app + PostgreSQL + Redis + 物件儲存五服務，demo 種子冪等。公開部署務必 `DEMO_SEED_ENABLED=false`、設 `ADMIN_USERNAME` 為站長帳號。

本機開發：後端 `mvn spring-boot:run`（需環境變數提供密碼與 `JWT_SECRET`，無預設值）；前端 `cd frontend && npm install && npm run dev`。

API 文件：[Swagger UI](https://mrt-photo-map.onrender.com/swagger-ui.html)（REST、分頁排序、狀態碼 400/401/403/404/409）

## 測試

```bash
mvn test                  # 後端 72 個
cd frontend && npm test   # 前端 57 個
```

涵蓋帳號驗證、refresh 輪替、評分唯一約束、檢舉審核、EXIF 轉正、Redis 降級、儲存 fallback 等。Docker 真實連線由 CI `docker-integration` 實跑驗證。

## 正式部署（全免費）

| 層 | 平台 |
| --- | --- |
| 前端 | Vercel Hobby |
| 後端 | Render Free（Docker，閒置休眠） |
| 資料庫 | Neon PostgreSQL |
| 快取 | Upstash Redis |
| 照片 | Cloudflare R2 |
| 寄信 | Brevo（300 封/天） |

金鑰只放平台環境變數，不進 repo。CORS 只允許正式前端網域。

## 技能對照（Java 後端）

| 關鍵字 | 實作 |
| --- | --- |
| Spring Boot / 分層架構 | Controller → Service → Repository、DTO 隔離 |
| Spring Security / JWT | BCrypt、access＋refresh 輪替、登出撤銷、重用偵測 |
| Email 驗證 | Brevo、token 一次性只存 SHA-256 雜湊、未驗證 403 |
| JPA / PostgreSQL | 11 實體、唯一約束防重複評分／按讚／檢舉 |
| Redis | 讀多寫少快取，掛掉降級不報錯 |
| 物件儲存 | R2／Silo、失敗 fallback、刪貼文連物件刪除 |
| 安全 | 限流、CORS 白名單、安全標頭、上傳 magic bytes 驗證 |
| Docker / CI | Compose 五服務、Actions 三 job |

## 設計取捨

- **單體架構**：單一產品、免費部署，成本最低；package 分層保留拆分切點，不硬講微服務
- **照片不進 DB**：物件儲存便宜可公開讀取，DB 只存 URL
- **評分不用留言**：快速打分推廣捷運，降低審核負擔
- **Token 只存雜湊**：DB 外洩也無法直接登入
- **JWT 存 localStorage**：跨網域實作簡單；以短效 access、可撤銷 refresh、CSP 緩解 XSS 風險

## 安全重點

Secret 無預設值、缺失啟動失敗；密碼 BCrypt；登入／忘記密碼統一訊息防列舉；上傳驗證真實圖片、去 EXIF/GPS、UUID 檔名；註冊／登入／上傳限流；Docker 非 root、資料庫 port 只綁本機；管理員由環境變數指定，未設定無人可審核。

## 限制（誠實寫）

- 免費後端休眠，首次開啟需喚醒；正式 Redis 流程未實測，不宣稱已驗證
- 無 Flyway，schema 以加法變更（新欄位帶 default），改欄位需自行規劃遷移
- 驗證信以個人 email 寄送，可能進垃圾信件匣
- 審核為人工流程，無 AI 審核／封鎖／申訴；限流為單機計數

## 作者

顏聖峰（AnakinYen0329）— Java 後端作品集
GitHub：https://github.com/AnakinYen0329
