package org.kaplan.courses.spring_boot_crash_course.security

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.kaplan.courses.spring_boot_crash_course.database.data.RefreshToken
import org.kaplan.courses.spring_boot_crash_course.database.data.User
import org.kaplan.courses.spring_boot_crash_course.database.repository.RefreshTokenRepository
import org.kaplan.courses.spring_boot_crash_course.database.repository.UserRepository
import org.mockito.ArgumentCaptor
import org.mockito.Mockito.any
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.springframework.http.HttpStatus
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.web.server.ResponseStatusException
import java.security.MessageDigest
import java.time.Instant
import java.util.Base64
import java.util.Optional
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class AuthServiceTest {

    // Real JWT + bcrypt: both are pure, only the repositories need faking
    private val jwt = JwtService(Base64.getEncoder().encodeToString(Random.nextBytes(32)))
    private val hash = HashEncoder()
    private val users = mock(UserRepository::class.java)
    private val refreshTokens = mock(RefreshTokenRepository::class.java)
    private val service = AuthService(jwt, users, hash, refreshTokens)

    private val user = User("a@b.com", hash.encode("secret123"))

    private fun sha256(token: String) =
        Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(token.encodeToByteArray()))

    // --- register ---

    @Test
    fun `register saves user with hashed password`() {
        `when`(users.save(any(User::class.java))).thenAnswer { it.arguments[0] }

        val saved = service.register("new@b.com", "secret123")

        assertEquals("new@b.com", saved.email)
        assertNotEquals("secret123", saved.hashedPassword)
        assertTrue(hash.matches("secret123", saved.hashedPassword))
    }

    @Test
    fun `register with existing email throws 409`() {
        `when`(users.findByEmail("a@b.com")).thenReturn(user)

        val e = assertThrows<ResponseStatusException> { service.register("a@b.com", "secret123") }

        assertEquals(HttpStatus.CONFLICT, e.statusCode)
        verify(users, never()).save(any(User::class.java))
    }

    // --- login ---

    @Test
    fun `login returns tokens and stores hashed refresh token`() {
        `when`(users.findByEmail("a@b.com")).thenReturn(user)

        val pair = service.login("a@b.com", "secret123")

        assertTrue(jwt.validateAccessToken(pair.accessToken))
        assertTrue(jwt.validateRefreshToken(pair.refreshToken))
        assertEquals(user.id.toHexString(), jwt.getUserIdFromJWT(pair.accessToken))

        val captor = ArgumentCaptor.forClass(RefreshToken::class.java)
        verify(refreshTokens).save(captor.capture())
        assertEquals(user.id, captor.value.userId)
        assertEquals(sha256(pair.refreshToken), captor.value.hashedToken)
    }

    @Test
    fun `login with unknown email throws BadCredentials`() {
        assertThrows<BadCredentialsException> { service.login("nobody@b.com", "secret123") }
    }

    @Test
    fun `login with wrong password throws BadCredentials`() {
        `when`(users.findByEmail("a@b.com")).thenReturn(user)

        assertThrows<BadCredentialsException> { service.login("a@b.com", "wrong") }
        verify(refreshTokens, never()).save(any(RefreshToken::class.java))
    }

    // --- refreshToken ---

    @Test
    fun `refresh rotates token - old one deleted, new one stored`() {
        val old = jwt.generateRefreshToken(user.id.toHexString())
        `when`(users.findById(user.id)).thenReturn(Optional.of(user))
        `when`(refreshTokens.findByUserIdAndHashedToken(user.id, sha256(old)))
            .thenReturn(RefreshToken(user.id, Instant.now(), sha256(old)))

        val pair = service.refreshToken(old)

        assertTrue(jwt.validateAccessToken(pair.accessToken))
        verify(refreshTokens).deleteByUserIdAndHashedToken(user.id, sha256(old))
        val captor = ArgumentCaptor.forClass(RefreshToken::class.java)
        verify(refreshTokens).save(captor.capture())
        assertEquals(sha256(pair.refreshToken), captor.value.hashedToken)
    }

    @Test
    fun `refresh with access token is rejected with 401`() {
        val access = jwt.generateAccessToken(user.id.toHexString())

        val e = assertThrows<ResponseStatusException> { service.refreshToken(access) }

        assertEquals(401, e.statusCode.value())
    }

    @Test
    fun `refresh for deleted user is rejected with 401`() {
        val token = jwt.generateRefreshToken(user.id.toHexString())
        `when`(users.findById(user.id)).thenReturn(Optional.empty())

        val e = assertThrows<ResponseStatusException> { service.refreshToken(token) }

        assertEquals(401, e.statusCode.value())
    }

    @Test
    fun `refresh with unknown (already used) token is rejected and nothing is deleted`() {
        val token = jwt.generateRefreshToken(user.id.toHexString())
        `when`(users.findById(user.id)).thenReturn(Optional.of(user))
        // findByUserIdAndHashedToken returns null by default -> token not in DB

        val e = assertThrows<ResponseStatusException> { service.refreshToken(token) }

        assertEquals(401, e.statusCode.value())
        verify(refreshTokens, never()).deleteByUserIdAndHashedToken(user.id, sha256(token))
    }
}
