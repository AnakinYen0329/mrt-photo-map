# 捷運拍照地圖後端 Docker 映像（Java 21）
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B dependency:go-offline -q || true
COPY src ./src
RUN mvn -B -Dmaven.test.skip=true package

FROM eclipse-temurin:21-jre
WORKDIR /app
# 非 root 執行；uploads 備援目錄給 app 使用者寫入
RUN groupadd --system app && useradd --system --gid app --home-dir /app app \
    && mkdir -p /app/uploads && chown -R app:app /app
COPY --from=build --chown=app:app /app/target/*.jar app.jar
# demo 種子範例照（compose 開啟 DEMO_SEED_ENABLED 時用；正式環境不開啟種子）
COPY --chown=app:app docs/images/examples /app/demo-images
USER app
EXPOSE 8083
ENTRYPOINT ["java", "-jar", "app.jar"]
