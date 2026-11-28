import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Игровой сервер: Ktor (HTTP API) + PostgreSQL (Neon) / H2 (локально и в тестах)
plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.serialization")
    application
}

val ktorVersion = "3.2.3"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

application {
    mainClass.set("ru.college.simpsonslife.server.MainKt")
}

dependencies {
    implementation(project(":shared"))

    implementation("io.ktor:ktor-server-core:$ktorVersion")
    implementation("io.ktor:ktor-server-netty:$ktorVersion")
    implementation("io.ktor:ktor-server-content-negotiation:$ktorVersion")
    implementation("io.ktor:ktor-serialization-kotlinx-json:$ktorVersion")
    implementation("io.ktor:ktor-server-status-pages:$ktorVersion")
    implementation("io.ktor:ktor-server-auth:$ktorVersion")
    implementation("io.ktor:ktor-server-rate-limit:$ktorVersion")
    implementation("io.ktor:ktor-server-forwarded-header:$ktorVersion")
    implementation("io.ktor:ktor-server-call-logging:$ktorVersion")
    implementation("ch.qos.logback:logback-classic:1.5.18")

    // БД: пул соединений + драйверы PostgreSQL (Neon) и H2 (локальный запуск, тесты)
    implementation("com.zaxxer:HikariCP:6.3.0")
    implementation("org.postgresql:postgresql:42.7.7")
    implementation("com.h2database:h2:2.3.232")

    testImplementation("io.ktor:ktor-server-test-host:$ktorVersion")
    testImplementation("io.ktor:ktor-client-content-negotiation:$ktorVersion")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit:2.2.21")
}

tasks.test {
    useJUnit()
}

// Копия зависимостей тестов в build/test-libs — чтобы запускать JUnit напрямую,
// если путь к профилю Windows содержит кириллицу и Gradle не может стартовать тестовый процесс
tasks.register<Sync>("testLibs") {
    from(configurations.testRuntimeClasspath)
    into(layout.buildDirectory.dir("test-libs"))
}
