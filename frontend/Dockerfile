# 捷運拍照地圖前端 Docker 映像：Node 建置靜態檔，nginx 提供並反向代理 API。
# docker compose 一鍵完整網站用；正式部署走 Vercel，不用這個映像。
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
# 同源部署：API 走 nginx 反向代理，不需要 VITE_API_BASE_URL。
RUN npm run build

FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
