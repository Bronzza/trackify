package com.bananaleaf.childcare.trackify.service.utils

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.security.core.userdetails.User
import org.springframework.test.util.ReflectionTestUtils

class JwtUtilTest {

    private lateinit var jwtUtil: JwtUtil

    // 46-byte key when decoded ("this is a secret key for trackify application")
    private val testSecret = "dGhpcyBpcyBhIHNlY3JldCBrZXkgZm9yIHRyYWNraWZ5IGFwcGxpY2F0aW9u"

    @BeforeEach
    fun setUp() {
        jwtUtil = JwtUtil()
        ReflectionTestUtils.setField(jwtUtil, "secretKeyBase64", testSecret)
        ReflectionTestUtils.setField(jwtUtil, "expirationMs", 3600000L)
    }

    @Test
    fun `generateToken returns non-blank string`() {
        val token = jwtUtil.generateToken("user@example.com")
        assertThat(token).isNotBlank()
    }

    @Test
    fun `extractUsername roundtrips correctly for any username`() {
        val email = "roundtrip@example.com"
        assertThat(jwtUtil.extractUsername(jwtUtil.generateToken(email))).isEqualTo(email)
    }

    @Test
    fun `validateToken returns true when username matches and token is not expired`() {
        val token = jwtUtil.generateToken("alice@example.com")
        val userDetails = User("alice@example.com", "password", emptyList())
        assertThat(jwtUtil.validateToken(token, userDetails)).isTrue()
    }

    @Test
    fun `validateToken returns false when username does not match`() {
        val token = jwtUtil.generateToken("alice@example.com")
        val userDetails = User("bob@example.com", "password", emptyList())
        assertThat(jwtUtil.validateToken(token, userDetails)).isFalse()
    }

    @Test
    fun `validateToken returns false when token is expired`() {
        ReflectionTestUtils.setField(jwtUtil, "expirationMs", -1L)
        val token = jwtUtil.generateToken("alice@example.com")
        val userDetails = User("alice@example.com", "password", emptyList())
        assertThat(jwtUtil.validateToken(token, userDetails)).isFalse()
    }
}
