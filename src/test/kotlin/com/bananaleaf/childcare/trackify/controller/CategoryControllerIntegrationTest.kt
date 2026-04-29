package com.bananaleaf.childcare.trackify.controller

import com.bananaleaf.childcare.trackify.AbstractIntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

class CategoryControllerIntegrationTest : AbstractIntegrationTest() {

    private fun authOrgHeaders(token: String, orgId: Long, builder: org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder) =
        builder.header("Authorization", "Bearer $token").header("X-Organization-Id", "$orgId")

    private fun createCategory(token: String, orgId: Long, name: String, type: String, parentId: Long? = null): Long {
        val body = buildMap<String, Any?> {
            put("name", name)
            put("type", type)
            if (parentId != null) put("parentCategoryId", parentId)
        }
        val result = mockMvc.perform(
            authOrgHeaders(token, orgId,
                post("/api/categories").contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body)))
        ).andExpect(status().isCreated).andReturn()
        return objectMapper.readTree(result.response.contentAsString)["id"].asLong()
    }

    // ── GET /api/categories ───────────────────────────────────────────────────

    @Test
    fun `given seeded org when GET categories then returns tree structure`() {
        val (token, orgId) = registerAndGetPersonalOrgId()

        mockMvc.perform(authOrgHeaders(token, orgId, get("/api/categories")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$").isArray)
            .andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.greaterThan(0)))
            // Salary is a top-level INCOME category with children (Base Salary, Bonus)
            .andExpect(jsonPath("$[?(@.name == 'Salary')].children").isNotEmpty)
            .andExpect(jsonPath("$[?(@.name == 'Salary')].children[0].name").isNotEmpty)
    }

    @Test
    fun `given org when GET categories with type filter then returns only that type`() {
        val (token, orgId) = registerAndGetPersonalOrgId()

        mockMvc.perform(authOrgHeaders(token, orgId, get("/api/categories?type=INCOME")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$").isArray)
            .andExpect(jsonPath("$[?(@.type == 'EXPENSE')]").isEmpty)
    }

    // ── POST /api/categories ──────────────────────────────────────────────────

    @Test
    fun `given authenticated member when POST categories then returns 201 with category`() {
        val (token, orgId) = registerAndGetPersonalOrgId()
        val body = mapOf("name" to "Test Category A", "type" to "EXPENSE")

        mockMvc.perform(
            authOrgHeaders(token, orgId,
                post("/api/categories").contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body)))
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.id").isNumber)
            .andExpect(jsonPath("$.name").value("Test Category A"))
            .andExpect(jsonPath("$.type").value("EXPENSE"))
            .andExpect(jsonPath("$.parentCategoryId").isEmpty)
    }

    @Test
    fun `given duplicate category name when POST categories then returns 409`() {
        val (token, orgId) = registerAndGetPersonalOrgId()
        createCategory(token, orgId, "Unique Category", "EXPENSE")

        val body = mapOf("name" to "Unique Category", "type" to "EXPENSE")
        mockMvc.perform(
            authOrgHeaders(token, orgId,
                post("/api/categories").contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body)))
        ).andExpect(status().isConflict)
    }

    @Test
    fun `given valid parent when POST categories with parentCategoryId then child is nested in tree`() {
        val (token, orgId) = registerAndGetPersonalOrgId()
        val parentId = createCategory(token, orgId, "Test Parent", "EXPENSE")
        val childId = createCategory(token, orgId, "Test Child", "EXPENSE", parentId)

        mockMvc.perform(authOrgHeaders(token, orgId, get("/api/categories")))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[?(@.name == 'Test Parent')].children[0].id").value(childId.toInt()))
            .andExpect(jsonPath("$[?(@.name == 'Test Parent')].children[0].name").value("Test Child"))
    }

    @Test
    fun `given no token when POST categories then returns 401`() {
        mockMvc.perform(post("/api/categories").contentType(MediaType.APPLICATION_JSON)
            .header("X-Organization-Id", "1")
            .content(objectMapper.writeValueAsString(mapOf("name" to "X", "type" to "EXPENSE"))))
            .andExpect(status().isUnauthorized)
    }

    @Test
    fun `given missing X-Organization-Id when POST categories then returns 400`() {
        val token = registerAndGetToken()

        mockMvc.perform(post("/api/categories").contentType(MediaType.APPLICATION_JSON)
            .header("Authorization", "Bearer $token")
            .content(objectMapper.writeValueAsString(mapOf("name" to "X", "type" to "EXPENSE"))))
            .andExpect(status().isBadRequest)
    }

    // ── PUT /api/categories/{id} ──────────────────────────────────────────────

    @Test
    fun `given existing category when PUT categories then returns 200 with updated name`() {
        val (token, orgId) = registerAndGetPersonalOrgId()
        val categoryId = createCategory(token, orgId, "Old Name", "EXPENSE")

        mockMvc.perform(
            authOrgHeaders(token, orgId,
                put("/api/categories/$categoryId").contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(mapOf("name" to "New Name"))))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.name").value("New Name"))
    }

    @Test
    fun `given cyclic parent assignment when PUT categories then returns 400`() {
        val (token, orgId) = registerAndGetPersonalOrgId()
        val parentId = createCategory(token, orgId, "Grandparent", "EXPENSE")
        val childId = createCategory(token, orgId, "Child", "EXPENSE", parentId)

        // Try to set grandparent's parent to child → cycle
        mockMvc.perform(
            authOrgHeaders(token, orgId,
                put("/api/categories/$parentId").contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(mapOf("parentCategoryId" to childId))))
        ).andExpect(status().isBadRequest)
    }

    // ── DELETE /api/categories/{id} ───────────────────────────────────────────

    @Test
    fun `given existing category when DELETE categories then returns 204`() {
        val (token, orgId) = registerAndGetPersonalOrgId()
        val categoryId = createCategory(token, orgId, "Temporary", "EXPENSE")

        mockMvc.perform(authOrgHeaders(token, orgId, delete("/api/categories/$categoryId")))
            .andExpect(status().isNoContent)
    }

    @Test
    fun `given non-existing category when DELETE categories then returns 404`() {
        val (token, orgId) = registerAndGetPersonalOrgId()

        mockMvc.perform(authOrgHeaders(token, orgId, delete("/api/categories/99999")))
            .andExpect(status().isNotFound)
    }
}
