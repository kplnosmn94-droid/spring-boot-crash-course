package org.kaplan.courses.spring_boot_crash_course.controller

import org.bson.types.ObjectId
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.kaplan.courses.spring_boot_crash_course.GlobalValidationHandler
import org.kaplan.courses.spring_boot_crash_course.database.data.Note
import org.kaplan.courses.spring_boot_crash_course.database.repository.NoteRepository
import org.mockito.Mockito.any
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`
import org.springframework.http.MediaType
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import java.time.Instant
import java.util.Optional

class NoteControllerTest {

    private val repository = mock(NoteRepository::class.java)
    private val ownerId = ObjectId.get()
    private lateinit var mvc: MockMvc

    @BeforeEach
    fun setup() {
        // JWTAuthFilter normally puts the user id here as the principal
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken(ownerId.toHexString(), null, emptyList())
        mvc = MockMvcBuilders.standaloneSetup(NoteController(repository))
            .setControllerAdvice(GlobalValidationHandler())
            .build()
    }

    @AfterEach
    fun tearDown() = SecurityContextHolder.clearContext()

    private fun note(owner: ObjectId = ownerId) = Note("t", "c", 1L, Instant.now(), owner)

    @Test
    fun `save stores note for current user and returns it`() {
        `when`(repository.save(any(Note::class.java))).thenAnswer { it.arguments[0] }

        mvc.perform(
            post("/notes").contentType(MediaType.APPLICATION_JSON)
                .content("""{"title":"Hello","content":"body","color":5}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.title").value("Hello"))
            .andExpect(jsonPath("$.color").value(5))
    }

    @Test
    fun `save with blank title returns 400`() {
        mvc.perform(
            post("/notes").contentType(MediaType.APPLICATION_JSON)
                .content("""{"title":" ","content":"body","color":5}""")
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.errors[0]").value("Title is required"))

        verifyNoInteractions(repository)
    }

    @Test
    fun `findByOwnerId returns current user's notes`() {
        val n = note()
        `when`(repository.findByOwnerId(ownerId)).thenReturn(listOf(n))

        mvc.perform(get("/notes"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].id").value(n.id.toHexString()))
    }

    @Test
    fun `delete removes own note`() {
        val n = note()
        `when`(repository.findById(n.id)).thenReturn(Optional.of(n))

        mvc.perform(delete("/notes/${n.id.toHexString()}")).andExpect(status().isOk)

        verify(repository).deleteById(n.id)
    }

    @Test
    fun `delete does not remove another user's note`() {
        val n = note(owner = ObjectId.get())
        `when`(repository.findById(n.id)).thenReturn(Optional.of(n))

        mvc.perform(delete("/notes/${n.id.toHexString()}")).andExpect(status().isOk)

        verify(repository, never()).deleteById(n.id)
    }
}
