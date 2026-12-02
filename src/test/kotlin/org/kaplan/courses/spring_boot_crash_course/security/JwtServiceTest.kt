package org.kaplan.courses.spring_boot_crash_course.security

import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.web.server.ResponseStatusException
import java.util.Base64
import java.util.Date
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class JwtServiceTest {

    private fun randomSecret() = Base64.getEncoder().encodeToString(Random.nextBytes(32))

    private val secret = randomSecret()
    private val jwt = JwtService(secret)
    private val userId = "65a1b2c3d4e5f6a7b8c9d0e1"

    @Test
    fun `access token is valid only as access token`() {
        val token = jwt.generateAccessToken(userId)
        assertTrue(jwt.validateAccessToken(token))
        assertFalse(jwt.validateRefreshToken(token))
    }

    @Test
    fun `refresh token is valid only as refresh token`() {
        val token = jwt.generateRefreshToken(userId)
        assertTrue(jwt.validateRefreshToken(token))
        assertFalse(jwt.validateAccessToken(token))
    }

    @Test
    fun `user id is read back, with or without Bearer prefix`() {
        val token = jwt.generateAccessToken(userId)
        assertEquals(userId, jwt.getUserIdFromJWT(token))
        assertEquals(userId, jwt.getUserIdFromJWT("Bearer $token"))
        assertTrue(jwt.validateAccessToken("Bearer $token"))
    }

    @Test
    fun `token signed with another key is rejected`() {
        val foreign = JwtService(randomSecret()).generateAccessToken(userId)
        assertFalse(jwt.validateAccessToken(foreign))
        assertThrows<ResponseStatusException> { jwt.getUserIdFromJWT(foreign) }
    }

    @Test
    fun `expired token is rejected`() {
        val expired = Jwts.builder()
            .subject(userId)
            .claim("type", "access")
            .issuedAt(Date(System.currentTimeMillis() - 120_000))
            .expiration(Date(System.currentTimeMillis() - 60_000))
            .signWith(Keys.hmacShaKeyFor(Base64.getDecoder().decode(secret)), Jwts.SIG.HS256)
            .compact()
        assertFalse(jwt.validateAccessToken(expired))
    }

    @Test
    fun `garbage and tampered tokens are rejected`() {
        val token = jwt.generateAccessToken(userId)
        assertFalse(jwt.validateAccessToken("not.a.jwt"))
        assertFalse(jwt.validateAccessToken(token.dropLast(2) + "xx"))
    }
}
