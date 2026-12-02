package org.kaplan.courses.spring_boot_crash_course.controller.model

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern


data class NoteRequest(
    val id: String?,
    @field:NotBlank(message = "Title is required")
    val title: String,
    val content: String,
    val color: Long
)

data class AuthRequest(
    @field:Email(message = "Invalid email format.")
    val email: String,
    @field:Pattern(regexp = "[a-zA-Z0-9._-]+", message = "Password must be at least 9 characters long and contain at least one digit.")
    val password: String
)

data class RefreshRequest(
    val refreshToken: String
)