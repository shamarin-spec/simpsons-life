# Образ игрового сервера для Render (Docker).
# Собирается только модуль server (+ shared): Android SDK в образе не нужен (SERVER_ONLY=1).

# --- Сборка ---
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
ENV SERVER_ONLY=1 GRADLE_OPTS="-Dorg.gradle.daemon=false"
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle ./gradle
COPY shared ./shared
COPY server ./server
RUN sh ./gradlew :server:installDist --no-daemon --console=plain \
    -Dorg.gradle.jvmargs=-Xmx1024m -Pkotlin.compiler.execution.strategy=in-process

# --- Запуск ---
FROM eclipse-temurin:21-jre
WORKDIR /app
# Сервер работает не от root
RUN useradd --system --create-home simpsons
COPY --from=build /src/server/build/install/server /app
USER simpsons
# REQUIRE_DATABASE_URL — без строки подключения Neon сервер не стартует (а не уходит в локальную H2)
ENV TRUST_PROXY=true REQUIRE_DATABASE_URL=true JAVA_OPTS="-Xmx300m"
EXPOSE 8080
CMD ["/app/bin/server"]
