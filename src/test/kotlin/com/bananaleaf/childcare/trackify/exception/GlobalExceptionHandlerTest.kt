package com.bananaleaf.childcare.trackify.exception

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.springframework.validation.BindingResult
import org.springframework.validation.FieldError
import org.springframework.web.bind.MethodArgumentNotValidException

class GlobalExceptionHandlerTest {

    private val handler = GlobalExceptionHandler()

    @Test
    fun `ValidationException maps to 400 with correct body`() {
        val response = handler.handleValidationException(ValidationException("bad input"))
        assertThat(response.statusCode.value()).isEqualTo(400)
        assertThat(response.body!!.error).isEqualTo("Validation Error")
        assertThat(response.body!!.message).isEqualTo("bad input")
    }

    @Test
    fun `AuthenticationException maps to 401 with correct body`() {
        val response = handler.handleAuthenticationException(AuthenticationException("invalid credentials"))
        assertThat(response.statusCode.value()).isEqualTo(401)
        assertThat(response.body!!.error).isEqualTo("Authentication Error")
        assertThat(response.body!!.message).isEqualTo("invalid credentials")
    }

    @Test
    fun `AuthorizationException maps to 403 with correct body`() {
        val response = handler.handleAuthorizationException(AuthorizationException("access denied"))
        assertThat(response.statusCode.value()).isEqualTo(403)
        assertThat(response.body!!.error).isEqualTo("Authorization Error")
        assertThat(response.body!!.message).isEqualTo("access denied")
    }

    @Test
    fun `NotFoundException maps to 404 with correct body`() {
        val response = handler.handleNotFoundException(NotFoundException("resource not found"))
        assertThat(response.statusCode.value()).isEqualTo(404)
        assertThat(response.body!!.error).isEqualTo("Not Found")
        assertThat(response.body!!.message).isEqualTo("resource not found")
    }

    @Test
    fun `ConflictException maps to 409 with correct body`() {
        val response = handler.handleConflictException(ConflictException("already exists"))
        assertThat(response.statusCode.value()).isEqualTo(409)
        assertThat(response.body!!.error).isEqualTo("Conflict")
        assertThat(response.body!!.message).isEqualTo("already exists")
    }

    @Test
    fun `MethodArgumentNotValidException maps to 400 with field error message`() {
        val bindingResult = mock<BindingResult>()
        whenever(bindingResult.allErrors).thenReturn(
            listOf(FieldError("registerRequest", "email", "must not be blank"))
        )
        val ex = mock<MethodArgumentNotValidException>()
        whenever(ex.bindingResult).thenReturn(bindingResult)

        val response = handler.handleMethodArgumentNotValid(ex)

        assertThat(response.statusCode.value()).isEqualTo(400)
        assertThat(response.body!!.error).isEqualTo("Validation Error")
        assertThat(response.body!!.message).contains("email")
        assertThat(response.body!!.message).contains("must not be blank")
    }
}
