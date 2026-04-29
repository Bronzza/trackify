package com.bananaleaf.childcare.trackify.controller

import com.bananaleaf.childcare.trackify.AbstractIntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

class TagControllerIntegrationTest : AbstractIntegrationTest() {

    private fun authOrgHeaders(token: String, orgId: Long, builder: org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder) =
        builder.header("Authorization", "Bearer $token").header("X-Organization-Id", "$orgId")

    // ── POST /api/tags ────────────────────────────────────────────────────────

    @Test
    fun `given authenticated member when POST tags then returns 201 with tag`() {
        val (token, orgId) = registerAndGetPersonalOrgId()

        mockMvc.perform(
            authOrgHeaders(token, orgId,
                post("/api/tags").contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(mapOf("name" to "urgent")))
            )
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.id").isNumber)
            .andExpect(jsonPath("$.name").value("urgent"))
    }

    @Test
    fun `given duplicate tag name when POST tags then returns 409`() {
        val (token, orgId) = registerAndGetPersonalOrgId()
        val body = objectMapper.writeValueAsString(mapOf("name" to "urgent"))

        mockMvc.perform(authOrgHeaders(token, orgId, post("/api/tags").contentType(MediaType.APPLICATION_JSON).content(body)))
            .andExpect(status().isCreated)

        mockMvc.perform(authOrgHeaders(token, orgId, post("/api/tags").contentType(MediaType.APPLICATION_JSON).content(body)))
            .andExpect(status().isConflict)
    }

    @Test
    fun `given no token when POST tags then returns 401`() {
        mockMvc.perform(post("/api/tags").contentType(MediaType.APPLICATION_JSON)
            .header("X-Organization-Id", "1")
            .content(objectMapper.writeValueAsString(mapOf("name" to "test"))))
            .andExpect(status().isUnauthorized)
    }

    @Test
    fun `given missing X-Organization-Id when POST tags then returns 400`() {
        val token = registerAndGetToken()

        mockMvc.perform(post("/api/tags").contentType(MediaType.APPLICATION_JSON)
            .header("Authorization", "Bearer $token")
            .content(objectMapper.writeValueAsString(mapOf("name" to "urgent"))))
            .andExpect(status().isBadRequest)
    }

    // ── GET /api/tags ─────────────────────────────────────────────────────────

    @Test
    fun `given tags exist when GET tags then returns list`() {
        val (token, orgId) = registerAndGetPersonalOrgId()
        val body = objectMapper.writeValueAsString(mapOf("name" to "recurring"))
        mockMvc.perform(authOrgHeaders(token, orgId, post("/api/tags").contentType(MediaType.APPLICATION_JSON).content(body)))
            .andExpect(status().isCreated)

        mockMvc.perform(authOrgHeaders(token, orgId, get("/api/tags")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$").isArray)
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].name").value("recurring"))
    }

    @Test
    fun `given no tags when GET tags then returns empty array`() {
        val (token, orgId) = registerAndGetPersonalOrgId()

        mockMvc.perform(authOrgHeaders(token, orgId, get("/api/tags")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$").isArray)
            .andExpect(jsonPath("$.length()").value(0))
    }

    // ── DELETE /api/tags/{id} ─────────────────────────────────────────────────

    @Test
    fun `given existing tag when DELETE tags then returns 204`() {
        val (token, orgId) = registerAndGetPersonalOrgId()
        val body = objectMapper.writeValueAsString(mapOf("name" to "temp"))
        val createResult = mockMvc.perform(
            authOrgHeaders(token, orgId, post("/api/tags").contentType(MediaType.APPLICATION_JSON).content(body))
        ).andReturn()
        val tagId = objectMapper.readTree(createResult.response.contentAsString)["id"].asLong()

        mockMvc.perform(authOrgHeaders(token, orgId, delete("/api/tags/$tagId")))
            .andExpect(status().isNoContent)
    }

    @Test
    fun `given non-existing tag id when DELETE tags then returns 404`() {
        val (token, orgId) = registerAndGetPersonalOrgId()

        mockMvc.perform(authOrgHeaders(token, orgId, delete("/api/tags/99999")))
            .andExpect(status().isNotFound)
    }
}
