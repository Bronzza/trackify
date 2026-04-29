package com.bananaleaf.childcare.trackify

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
        // Only tables backed by current JPA entities are listed — Invitation, Transaction etc.
        // are added here as Phase 3+ entities are implemented.
        jdbcTemplate.execute("SET REFERENTIAL_INTEGRITY FALSE")
        listOf("organizationinvite", "category", "tag", "organizationusermapping", "organization", "user")
            .forEach { jdbcTemplate.execute("DELETE FROM $it") }
        jdbcTemplate.execute("SET REFERENTIAL_INTEGRITY TRUE")
    }

    /**
     * Registers a user via the real HTTP endpoint and returns the JWT token.
     * Used as a helper in tests that require an authenticated principal.
     */
    protected fun registerAndGetToken(
        email: String = "user@example.com",
        password: String = "password123",
        displayName: String = "Test User"
    ): String {
        val body = mapOf("email" to email, "password" to password, "displayName" to displayName)
        val result = mockMvc.perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))
        ).andExpect(status().isCreated)
         .andReturn()

        return objectMapper.readTree(result.response.contentAsString)["token"].asText()
    }
}
