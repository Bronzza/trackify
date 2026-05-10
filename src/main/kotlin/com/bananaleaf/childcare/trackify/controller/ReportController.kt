package com.bananaleaf.childcare.trackify.controller

import com.bananaleaf.childcare.trackify.model.CustomUserDetails
import com.bananaleaf.childcare.trackify.model.dto.report.AggregatedReportRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.report.AggregatedReportResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.report.BudgetReportRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.report.BudgetReportResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.report.TrendReportRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.report.TrendReportResponseDTO
import com.bananaleaf.childcare.trackify.service.OrganizationContextHolder
import com.bananaleaf.childcare.trackify.service.ReportService
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/reports")
class ReportController(
    private val reportService: ReportService,
    private val organizationContextHolder: OrganizationContextHolder
) {

    @GetMapping("/aggregated")
    fun getAggregatedReport(
        @ModelAttribute @Valid request: AggregatedReportRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<AggregatedReportResponseDTO> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        return ResponseEntity.ok(reportService.getAggregatedReport(org.id!!, request, user))
    }

    @GetMapping("/trend")
    fun getTrendReport(
        @ModelAttribute @Valid request: TrendReportRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<TrendReportResponseDTO> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        return ResponseEntity.ok(reportService.getTrendReport(org.id!!, request, user))
    }

    @GetMapping("/budgets")
    fun getBudgetReport(
        @ModelAttribute request: BudgetReportRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<BudgetReportResponseDTO> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        return ResponseEntity.ok(reportService.getBudgetReport(org.id!!, request, user))
    }
}
