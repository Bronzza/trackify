package com.bananaleaf.childcare.trackify.controller

import com.bananaleaf.childcare.trackify.AbstractIntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.LocalDateTime

class InvitationControllerIntegrationTest : AbstractIntegrationTest() {

    private fun invite(ownerToken: String, orgId: Long, email: String, role: String = "MEMBER"): Long {
        val body = mapOf("email" to email, "role" to role)
        val result = mockMvc.perform(
            post("/api/organizations/$orgId/invitations")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer $ownerToken")
                .content(objectMapper.writeValueAsString(body))
        ).andExpect(status().isCreated).andReturn()
        return objectMapper.readTree(result.response.contentAsString)["invitationId"].asLong()
    }

    // ── POST /api/organizations/{id}/invitations ──────────────────────────────

    @Test
    fun `given owner when POST invitations then returns 201 with PENDING invitation`() {
        val (ownerToken, _) = registerAndGetPersonalOrgId("owner@test.com", "pass123", "Owner")
        val sharedOrgId = createSharedOrg(ownerToken, "Test Org")

        mockMvc.perform(
            post("/api/organizations/$sharedOrgId/invitations")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer $ownerToken")
                .content(objectMapper.writeValueAsString(mapOf("email" to "bob@test.com", "role" to "MEMBER")))
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.invitationId").isNumber)
            .andExpect(jsonPath("$.email").value("bob@test.com"))
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.expiresAt").isNotEmpty)
    }

    @Test
    fun `given duplicate pending invitation when POST invitations then returns 409`() {
        val (ownerToken, _) = registerAndGetPersonalOrgId("owner@test.com", "pass123", "Owner")
        val sharedOrgId = createSharedOrg(ownerToken, "Test Org")
        invite(ownerToken, sharedOrgId, "bob@test.com")

        mockMvc.perform(
            post("/api/organizations/$sharedOrgId/invitations")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer $ownerToken")
                .content(objectMapper.writeValueAsString(mapOf("email" to "bob@test.com", "role" to "MEMBER")))
        ).andExpect(status().isConflict)
    }

    // ── GET /api/organizations/{id}/invitations ───────────────────────────────

    @Test
    fun `given owner when GET invitations then returns list of invitations`() {
        val (ownerToken, _) = registerAndGetPersonalOrgId("owner@test.com", "pass123", "Owner")
        val sharedOrgId = createSharedOrg(ownerToken, "Test Org")
        invite(ownerToken, sharedOrgId, "alice@test.com")
        invite(ownerToken, sharedOrgId, "bob@test.com")

        mockMvc.perform(
            get("/api/organizations/$sharedOrgId/invitations")
                .header("Authorization", "Bearer $ownerToken")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$").isArray)
            .andExpect(jsonPath("$.length()").value(2))
    }

    // ── POST /api/invitations/{token}/accept ──────────────────────────────────

    @Test
    fun `given valid token when invitee accepts then returns 200 and becomes member`() {
        val (ownerToken, _) = registerAndGetPersonalOrgId("owner@test.com", "pass123", "Owner")
        val sharedOrgId = createSharedOrg(ownerToken, "Test Org")
        val invId = invite(ownerToken, sharedOrgId, "bob@test.com")
        val token = getInvitationToken(invId)

        val (bobToken, _) = registerAndGetPersonalOrgId("bob@test.com", "pass123", "Bob")

        mockMvc.perform(
            post("/api/invitations/$token/accept")
                .header("Authorization", "Bearer $bobToken")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.organizationId").value(sharedOrgId))
            .andExpect(jsonPath("$.role").value("MEMBER"))
    }

    @Test
    fun `given expired token when accept then returns 400`() {
        val (ownerToken, _) = registerAndGetPersonalOrgId("owner@test.com", "pass123", "Owner")
        val sharedOrgId = createSharedOrg(ownerToken, "Test Org")
        val invId = invite(ownerToken, sharedOrgId, "bob@test.com")
        val token = getInvitationToken(invId)

        jdbcTemplate.update(
            "UPDATE organizationinvite SET expires_at = ? WHERE invite_id = ?",
            java.sql.Timestamp.valueOf(LocalDateTime.now().minusHours(1)), invId
        )

        val (bobToken, _) = registerAndGetPersonalOrgId("bob@test.com", "pass123", "Bob")

        mockMvc.perform(
            post("/api/invitations/$token/accept")
                .header("Authorization", "Bearer $bobToken")
        ).andExpect(status().isBadRequest)
    }

    @Test
    fun `given wrong user when accept then returns 403`() {
        val (ownerToken, _) = registerAndGetPersonalOrgId("owner@test.com", "pass123", "Owner")
        val sharedOrgId = createSharedOrg(ownerToken, "Test Org")
        val invId = invite(ownerToken, sharedOrgId, "bob@test.com")
        val token = getInvitationToken(invId)

        // Alice tries to accept an invitation that was sent to Bob
        val (aliceToken, _) = registerAndGetPersonalOrgId("alice@test.com", "pass123", "Alice")

        mockMvc.perform(
            post("/api/invitations/$token/accept")
                .header("Authorization", "Bearer $aliceToken")
        ).andExpect(status().isForbidden)
    }

    @Test
    fun `given unknown token when accept then returns 404`() {
        val (bobToken, _) = registerAndGetPersonalOrgId("bob@test.com", "pass123", "Bob")

        mockMvc.perform(
            post("/api/invitations/non-existent-token-uuid/accept")
                .header("Authorization", "Bearer $bobToken")
        ).andExpect(status().isNotFound)
    }

    // ── POST /api/invitations/{token}/decline ─────────────────────────────────

    @Test
    fun `given valid token when invitee declines then returns 200 with DECLINED status`() {
        val (ownerToken, _) = registerAndGetPersonalOrgId("owner@test.com", "pass123", "Owner")
        val sharedOrgId = createSharedOrg(ownerToken, "Test Org")
        val invId = invite(ownerToken, sharedOrgId, "bob@test.com")
        val token = getInvitationToken(invId)

        val (bobToken, _) = registerAndGetPersonalOrgId("bob@test.com", "pass123", "Bob")

        mockMvc.perform(
            post("/api/invitations/$token/decline")
                .header("Authorization", "Bearer $bobToken")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("DECLINED"))
    }

    // ── DELETE /api/organizations/{id}/invitations/{invitationId} ─────────────

    @Test
    fun `given owner when DELETE invitation then returns 204`() {
        val (ownerToken, _) = registerAndGetPersonalOrgId("owner@test.com", "pass123", "Owner")
        val sharedOrgId = createSharedOrg(ownerToken, "Test Org")
        val invId = invite(ownerToken, sharedOrgId, "bob@test.com")

        mockMvc.perform(
            delete("/api/organizations/$sharedOrgId/invitations/$invId")
                .header("Authorization", "Bearer $ownerToken")
        ).andExpect(status().isNoContent)
    }

    // ── Security ──────────────────────────────────────────────────────────────

    @Test
    fun `given no token when POST invitations then returns 401`() {
        mockMvc.perform(
            post("/api/organizations/1/invitations")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(mapOf("email" to "x@x.com", "role" to "MEMBER")))
        ).andExpect(status().isUnauthorized)
    }
}
