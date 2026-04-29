package com.bananaleaf.childcare.trackify.controller

import com.bananaleaf.childcare.trackify.AbstractIntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

class UserControllerIntegrationTest : AbstractIntegrationTest() {

    @Test
    fun `given authenticated user when GET users-me then returns 200 with correct user info`() {
        val token = registerAndGetToken("alice@example.com", "password123", "Alice")

        mockMvc.perform(
            get("/api/users/me")
                .header("Authorization", "Bearer $token")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").isNumber)
            .andExpect(jsonPath("$.email").value("alice@example.com"))
            .andExpect(jsonPath("$.displayName").value("Alice"))
    }

    @Test
    fun `given no token when GET users-me then returns 401`() {
        mockMvc.perform(get("/api/users/me"))
            .andExpect(status().isUnauthorized)
    }

    @Test
    fun `given expired or invalid token when GET users-me then returns 401`() {
        val invalidToken = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ0ZXN0QGV4YW1wbGUuY29tIn0.invalid_signature"

        mockMvc.perform(
            get("/api/users/me")
                .header("Authorization", "Bearer $invalidToken")
        ).andExpect(status().isUnauthorized)
    }
}
