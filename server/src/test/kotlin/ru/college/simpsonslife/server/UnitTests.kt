package ru.college.simpsonslife.server

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Хэширование и разбор настроек — без запуска сервера
class PasswordHasherTest {

    @Test
    fun hash_isSaltedPbkdf2() {
        val a = PasswordHasher.hash("donuts")
        val b = PasswordHasher.hash("donuts")
        assertTrue(a.startsWith("pbkdf2:120000:"))
        assertNotEquals(a, b)
        assertFalse(a.contains("donuts"))
        assertTrue(PasswordHasher.verify("donuts", a))
        assertFalse(PasswordHasher.verify("Donuts", a))
        assertFalse(PasswordHasher.needsRehash(a))
    }

    @Test
    fun verify_rejectsGarbage() {
        assertFalse(PasswordHasher.verify("donuts", ""))
        assertFalse(PasswordHasher.verify("donuts", "pbkdf2:abc:zz:zz"))
        assertFalse(PasswordHasher.verify("donuts", "pbkdf2:999999999:00:00"))
        assertFalse(PasswordHasher.verify("donuts", "donuts"))
    }

    @Test
    fun tokens_randomAndHashed() {
        val t = PasswordHasher.newToken()
        assertEquals(64, t.length)
        assertNotEquals(t, PasswordHasher.newToken())
        assertNotEquals(t, PasswordHasher.hashToken(t))
        assertEquals(PasswordHasher.hashToken(t), PasswordHasher.hashToken(t))
    }
}

class ConfigTest {

    @Test
    fun neonUrl_isConvertedToJdbc() {
        val c = DbConfig.fromUrl("postgresql://simpsons_owner:p%40ss@ep-cool-name-123.eu-central-1.aws.neon.tech/neondb?sslmode=require&channel_binding=require")
        assertEquals("jdbc:postgresql://ep-cool-name-123.eu-central-1.aws.neon.tech/neondb?sslmode=require", c.jdbcUrl)
        assertEquals("simpsons_owner", c.user)
        assertEquals("p@ss", c.password)
        assertFalse(c.toString().contains("p@ss")) // пароль БД не попадает в лог
    }

    @Test
    fun databaseUrl_acceptsWrappedValues() {
        val expected = "jdbc:postgresql://ep-x.eu-central-1.aws.neon.tech/neondb?sslmode=require"
        listOf(
            "postgresql://u:p@ep-x.eu-central-1.aws.neon.tech/neondb?sslmode=require",
            "  'postgresql://u:p@ep-x.eu-central-1.aws.neon.tech/neondb?sslmode=require'  ",
            "\"postgresql://u:p@ep-x.eu-central-1.aws.neon.tech/neondb?sslmode=require\"",
            "psql 'postgresql://u:p@ep-x.eu-central-1.aws.neon.tech/neondb?sslmode=require&channel_binding=require'",
            "DATABASE_URL=postgresql://u:p@ep-x.eu-central-1.aws.neon.tech/neondb?sslmode=require"
        ).forEach {
            val c = DbConfig.fromUrl(it)
            assertEquals(expected, c.jdbcUrl, it)
            assertEquals("u", c.user)
            assertEquals("p", c.password)
        }
    }

    @Test
    fun databaseUrl_garbage_failsWithoutLeakingValue() {
        listOf("neondb", "postgresql://", "npg_secret123").forEach { value ->
            val e = kotlin.runCatching { DbConfig.fromUrl(value) }.exceptionOrNull()
            assertTrue(e is IllegalStateException, value)
            assertFalse(e!!.message!!.contains("npg_secret123"))
        }
    }

    @Test
    fun dockerWithoutDatabaseUrl_failsWithClearMessage() {
        val e = kotlin.runCatching { ServerConfig.fromEnv(mapOf("REQUIRE_DATABASE_URL" to "true", "DATABASE_URL" to " ")) }
            .exceptionOrNull()
        assertTrue(e is IllegalStateException && e.message!!.contains("DATABASE_URL"))
    }

    @Test
    fun neonPoolerUrl_disablesServerPreparedStatements() {
        val c = DbConfig.fromUrl("postgresql://u:p@ep-x-pooler.c-9.eu-central-1.aws.neon.tech/neondb?sslmode=require&channel_binding=require")
        assertEquals("jdbc:postgresql://ep-x-pooler.c-9.eu-central-1.aws.neon.tech/neondb?sslmode=require&prepareThreshold=0", c.jdbcUrl)
    }

    @Test
    fun env_defaults() {
        val c = ServerConfig.fromEnv(mapOf("PORT" to "10000", "TRUST_PROXY" to "true"))
        assertEquals(10000, c.port)
        assertTrue(c.trustProxy)
        assertEquals("admin@springfield.ru", c.adminEmail)
        assertNull(c.adminPassword)
        assertTrue(c.db.jdbcUrl.startsWith("jdbc:h2:file:"))
    }
}

class LoginLimiterTest {

    @Test
    fun locksAfterFailures_andEscalates() {
        var now = 0L
        val l = LoginLimiter { now }
        repeat(LoginLimiter.MAX_FAILURES) { l.failure("a") }
        assertEquals(30, l.lockedSeconds("a"))
        now += LoginLimiter.LOCK_MS
        assertNull(l.lockedSeconds("a"))
        repeat(LoginLimiter.MAX_FAILURES) { l.failure("a") }
        assertEquals(60, l.lockedSeconds("a")) // вторая блокировка подряд — вдвое дольше
        l.success("a")
        assertNull(l.lockedSeconds("a"))
    }
}
