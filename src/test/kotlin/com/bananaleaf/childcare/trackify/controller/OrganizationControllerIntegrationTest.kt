package com.bananaleaf.childcare.trackify.controller

import com.bananaleaf.childcare.trackify.AbstractIntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

class OrganizationControllerIntegrationTest : AbstractIntegrationTest() {

    @Test
    fun `given authenticated user when POST organizations then returns 201 with org details and OWNER role`() {
        val token = registerAndGetToken("alice@example.com", "password123", "Alice")
        val body = mapOf("name" to "Alice's Business")

        mockMvc.perform(
            post("/api/organizations")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer $token")
                .content(objectMapper.writeValueAsString(body))
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.id").isNumber)
            .andExpect(jsonPath("$.name").value("Alice's Business"))
            .andExpect(jsonPath("$.type").value("SHARED"))
            .andExpect(jsonPath("$.role").value("OWNER"))
    }

    @Test
    fun `given authenticated user when GET organizations then returns 200 with list containing personal org`() {
        val token = registerAndGetToken("alice@example.com", "password123", "Alice")

        mockMvc.perform(
            get("/api/organizations")
                .header("Authorization", "Bearer $token")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$").isArray)
            // Registration auto-creates exactly one PERSONAL org
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].type").value("PERSONAL"))
            .andExpect(jsonPath("$[0].role").value("OWNER"))
    }

    @Test
    fun `given authenticated user who created a shared org when GET organizations then returns both orgs`() {
        val token = registerAndGetToken("alice@example.com", "password123", "Alice")
        val body = mapOf("name" to "Family Budget")

        mockMvc.perform(
            post("/api/organizations")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer $token")
                .content(objectMapper.writeValueAsString(body))
        ).andExpect(status().isCreated)

        mockMvc.perform(
            get("/api/organizations")
                .header("Authorization", "Bearer $token")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.length()").value(2))
    }

    @Test
    fun `given no token when POST organizations then returns 401`() {
        val body = mapOf("name" to "Some Org")

        mockMvc.perform(
            post("/api/organizations")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))
        ).andExpect(status().isUnauthorized)
    }
}
