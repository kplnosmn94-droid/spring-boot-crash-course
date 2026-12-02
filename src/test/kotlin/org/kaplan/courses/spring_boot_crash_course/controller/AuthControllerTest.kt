package org.kaplan.courses.spring_boot_crash_course.controller

import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.kaplan.courses.spring_boot_crash_course.GlobalValidationHandler
import org.kaplan.courses.spring_boot_crash_course.security.AuthService
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders

class AuthControllerTest {

    private val authService = mock(AuthService::class.java)
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setup() {
        mvc = MockMvcBuilders.standaloneSetup(AuthController(authService))
            .setControllerAdvice(GlobalValidationHandler())
            .build()
    }

    private fun postJson(path: String, json: String) =
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json))

    @Test
    fun `register with valid body calls service`() {
        postJson("/auth/register", """{"email":"a@b.com","password":"secret123"}""")
            .andExpect(status().isOk)

        verify(authService).register("a@b.com", "secret123")
    }

    @Test
    fun `register with invalid email returns 400 and skips service`() {
        postJson("/auth/register", """{"email":"not-an-email","password":"secret123"}""")
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.errors[0]").value("Invalid email format."))

        verifyNoInteractions(authService)
    }

    @Test
    fun `login returns token pair`() {
        `when`(authService.login("a@b.com", "secret123")).thenReturn(AuthService.TokenPair("acc", "ref"))

        postJson("/auth/login", """{"email":"a@b.com","password":"secret123"}""")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.accessToken").value("acc"))
            .andExpect(jsonPath("$.refreshToken").value("ref"))
    }

    @Test
    fun `refresh returns new token pair`() {
        `when`(authService.refreshToken("old")).thenReturn(AuthService.TokenPair("acc2", "ref2"))

        postJson("/auth/refresh", """{"refreshToken":"old"}""")
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.accessToken").value("acc2"))
    }
}
