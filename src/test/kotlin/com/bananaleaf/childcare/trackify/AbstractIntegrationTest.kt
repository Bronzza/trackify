package com.bananaleaf.childcare.trackify

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class AbstractIntegrationTest {

    @Autowired protected lateinit var mockMvc: MockMvc
    @Autowired protected lateinit var objectMapper: ObjectMapper
    @Autowired protected lateinit var jdbcTemplate: JdbcTemplate

    @BeforeEach
    fun cleanDatabase() {
        // Disable FK checks so tables can be cleared in any order.
        jdbcTemplate.execute("SET REFERENTIAL_INTEGRITY FALSE")
        listOf("organizationinvite", "category", "tag", "organizationusermapping", "organization", "user")
            .forEach { jdbcTemplate.execute("DELETE FROM $it") }
        jdbcTemplate.execute("SET REFERENTIAL_INTEGRITY TRUE")
    }

    /**
     * Registers a user via the real HTTP endpoint and returns the JWT token.
     */
    protected fun registerAndGetToken(
        email: String = "user@example.com",
        password: String = "password123",
        displayName: String = "Test User"
    ): String = register(email, password, displayName)["token"].asText()

    /**
     * Registers a user and returns both the JWT token and the personal org ID.
     */
    protected fun registerAndGetPersonalOrgId(
        email: String = "user@example.com",
        password: String = "password123",
        displayName: String = "Test User"
    ): Pair<String, Long> {
        val json = register(email, password, displayName)
        return json["token"].asText() to json["personalOrganizationId"].asLong()
    }

    /**
     * Creates a SHARED organization via POST /api/organizations and returns the org ID.
     */
    protected fun createSharedOrg(token: String, name: String): Long {
        val body = mapOf("name" to name)
        val result = mockMvc.perform(
            post("/api/organizations")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer $token")
                .content(objectMapper.writeValueAsString(body))
        ).andExpect(status().isCreated)
         .andReturn()
        return objectMapper.readTree(result.response.contentAsString)["id"].asLong()
    }

    /**
     * Reads the invitation token directly from H2 — tokens are not exposed in API responses
     * (they would normally be delivered via email).
     */
    protected fun getInvitationToken(invitationId: Long): String =
        jdbcTemplate.queryForObject(
            "SELECT token FROM organizationinvite WHERE invite_id = ?",
            String::class.java, invitationId
        )!!

    private fun register(email: String, password: String, displayName: String): JsonNode {
        val body = mapOf("email" to email, "password" to password, "displayName" to displayName)
        val result = mockMvc.perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))
        ).andExpect(status().isCreated)
         .andReturn()
        return objectMapper.readTree(result.response.contentAsString)
    }
}
