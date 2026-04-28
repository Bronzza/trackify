package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.model.entity.Category
import com.bananaleaf.childcare.trackify.model.entity.Organization
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.enums.CategoryType
import com.bananaleaf.childcare.trackify.repository.CategoryRepository
import org.springframework.stereotype.Service

@Service
class CategoryService(
    private val categoryRepository: CategoryRepository
) {

    fun seedDefaultCategories(org: Organization, createdBy: User) {
        val incomeNames = listOf("Salary", "Freelance", "Investment", "Other Income")
        val expenseNames = listOf("Food & Groceries", "Transport", "Housing", "Entertainment", "Healthcare", "Education", "Other Expense")

        val categories = incomeNames.map { name ->
            Category(organization = org, name = name, type = CategoryType.INCOME)
        } + expenseNames.map { name ->
            Category(organization = org, name = name, type = CategoryType.EXPENSE)
        }

        categoryRepository.saveAll(categories)
    }
}
