package com.bananaleaf.childcare.trackify.controller

import com.bananaleaf.childcare.trackify.AbstractIntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

class AuthControllerIntegrationTest : AbstractIntegrationTest() {

    @Test
    fun `given valid registration data when POST register then returns 201 with token and personalOrganizationId`() {
        val body = mapOf(
            "email" to "alice@example.com",
            "password" to "password123",
            "displayName" to "Alice"
        )

        mockMvc.perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.token").isNotEmpty)
            .andExpect(jsonPath("$.displayName").value("Alice"))
            .andExpect(jsonPath("$.personalOrganizationId").isNumber)
    }

    @Test
    fun `given already registered email when POST register then returns 409 conflict`() {
        val body = mapOf(
            "email" to "alice@example.com",
            "password" to "password123",
            "displayName" to "Alice"
        )
        // First registration succeeds
        mockMvc.perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))
        ).andExpect(status().isCreated)

        // Second registration with the same email must be rejected
        mockMvc.perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))
        )
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.error").value("Conflict"))
    }

    @Test
    fun `given valid credentials when POST login then returns 200 with token and displayName`() {
        registerAndGetToken("alice@example.com", "password123", "Alice")

        val body = mapOf("email" to "alice@example.com", "password" to "password123")

        mockMvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.token").isNotEmpty)
            .andExpect(jsonPath("$.displayName").value("Alice"))
    }

    @Test
    fun `given invalid password when POST login then returns 401 with error body`() {
        registerAndGetToken("alice@example.com", "password123", "Alice")

        val body = mapOf("email" to "alice@example.com", "password" to "wrong-password")

        mockMvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))
        )
            .andExpect(status().isUnauthorized)
            .andExpect(jsonPath("$.error").value("Authentication Error"))
    }

    @Test
    fun `given missing auth token when accessing protected endpoint then returns 401`() {
        mockMvc.perform(get("/api/users/me"))
            .andExpect(status().isUnauthorized)
    }
}
