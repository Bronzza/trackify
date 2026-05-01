package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.exception.AuthorizationException
import com.bananaleaf.childcare.trackify.exception.ConflictException
import com.bananaleaf.childcare.trackify.exception.NotFoundException
import com.bananaleaf.childcare.trackify.exception.ValidationException
import com.bananaleaf.childcare.trackify.model.entity.Category
import com.bananaleaf.childcare.trackify.model.entity.Organization
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.enums.AuthProvider
import com.bananaleaf.childcare.trackify.model.enums.CategoryType
import com.bananaleaf.childcare.trackify.model.enums.OrganizationType
import com.bananaleaf.childcare.trackify.repository.CategoryRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationUserMappingRepository
import com.bananaleaf.childcare.trackify.repository.TransactionRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.Optional

@ExtendWith(MockitoExtension::class)
class CategoryServiceTest {

    @Mock lateinit var categoryRepository: CategoryRepository
    @Mock lateinit var organizationRepository: OrganizationRepository
    @Mock lateinit var organizationUserMappingRepository: OrganizationUserMappingRepository
    @Mock lateinit var transactionRepository: TransactionRepository

    @InjectMocks lateinit var categoryService: CategoryService

    private val user = User(id = 1L, email = "user@example.com", passwordHash = "hash",
        displayName = "User", role = "ROLE_USER", authProvider = AuthProvider.EMAIL)
    private val org = Organization(id = 10L, name = "Test Org", type = OrganizationType.SHARED,
        createdBy = user, updatedBy = user)
    private val personalOrg = Organization(id = 20L, name = "My Personal", type = OrganizationType.PERSONAL,
        createdBy = user, updatedBy = user)

    private fun stubMember() =
        whenever(organizationUserMappingRepository.existsByOrganizationIdAndUserId(10L, 1L)).thenReturn(true)

    private fun stubNotMember() =
        whenever(organizationUserMappingRepository.existsByOrganizationIdAndUserId(10L, 1L)).thenReturn(false)

    private fun category(id: Long, name: String, type: CategoryType, parent: Category? = null) = Category(
        id = id, organization = org, name = name, type = type, parentCategory = parent,
        createdBy = user, updatedBy = user
    )

    // ── createCategory ────────────────────────────────────────────────────────

    @Test
    fun `createCategory_shouldSaveAndReturnCategory_whenValid`() {
        stubMember()
        whenever(categoryRepository.existsByOrganizationIdAndName(10L, "Groceries")).thenReturn(false)
        whenever(organizationRepository.findById(10L)).thenReturn(Optional.of(org))
        val saved = category(1L, "Groceries", CategoryType.EXPENSE)
        whenever(categoryRepository.save(any<Category>())).thenReturn(saved)

        val result = categoryService.createCategory(10L, "Groceries", CategoryType.EXPENSE, null, user)

        assertThat(result.name).isEqualTo("Groceries")
        assertThat(result.type).isEqualTo(CategoryType.EXPENSE)
        verify(categoryRepository).save(any<Category>())
    }

    @Test
    fun `createCategory_shouldThrowConflictException_whenNameAlreadyExists`() {
        stubMember()
        whenever(categoryRepository.existsByOrganizationIdAndName(10L, "Groceries")).thenReturn(true)

        assertThrows<ConflictException> {
            categoryService.createCategory(10L, "Groceries", CategoryType.EXPENSE, null, user)
        }
    }

    @Test
    fun `createCategory_shouldThrowAuthorizationException_whenNotMember`() {
        stubNotMember()

        assertThrows<AuthorizationException> {
            categoryService.createCategory(10L, "Groceries", CategoryType.EXPENSE, null, user)
        }
    }

    @Test
    fun `createCategory_shouldThrowValidationException_whenParentNotFound`() {
        stubMember()
        whenever(categoryRepository.existsByOrganizationIdAndName(10L, "Dining")).thenReturn(false)
        whenever(organizationRepository.findById(10L)).thenReturn(Optional.of(org))
        whenever(categoryRepository.findByOrganizationIdAndId(10L, 99L)).thenReturn(Optional.empty())

        assertThrows<ValidationException> {
            categoryService.createCategory(10L, "Dining", CategoryType.EXPENSE, 99L, user)
        }
    }

    @Test
    fun `createCategory_shouldThrowValidationException_whenParentTypeDoesNotMatch`() {
        stubMember()
        whenever(categoryRepository.existsByOrganizationIdAndName(10L, "Bonus")).thenReturn(false)
        whenever(organizationRepository.findById(10L)).thenReturn(Optional.of(org))
        val expenseParent = category(5L, "Housing", CategoryType.EXPENSE)
        whenever(categoryRepository.findByOrganizationIdAndId(10L, 5L)).thenReturn(Optional.of(expenseParent))

        assertThrows<ValidationException> {
            categoryService.createCategory(10L, "Bonus", CategoryType.INCOME, 5L, user)
        }
    }

    // ── listCategories ────────────────────────────────────────────────────────

    @Test
    fun `listCategories_shouldReturnAll_whenNoTypeFilter`() {
        stubMember()
        val cats = listOf(category(1L, "Salary", CategoryType.INCOME), category(2L, "Housing", CategoryType.EXPENSE))
        whenever(categoryRepository.findByOrganizationId(10L)).thenReturn(cats)

        val result = categoryService.listCategories(10L, null, user)

        assertThat(result).hasSize(2)
    }

    @Test
    fun `listCategories_shouldReturnFiltered_whenTypeProvided`() {
        stubMember()
        val incomeCats = listOf(category(1L, "Salary", CategoryType.INCOME))
        whenever(categoryRepository.findByOrganizationIdAndType(10L, CategoryType.INCOME)).thenReturn(incomeCats)

        val result = categoryService.listCategories(10L, CategoryType.INCOME, user)

        assertThat(result).hasSize(1)
        assertThat(result[0].type).isEqualTo(CategoryType.INCOME)
    }

    // ── getCategoryById ───────────────────────────────────────────────────────

    @Test
    fun `getCategoryById_shouldReturnCategory_whenFound`() {
        stubMember()
        val cat = category(1L, "Salary", CategoryType.INCOME)
        whenever(categoryRepository.findByOrganizationIdAndId(10L, 1L)).thenReturn(Optional.of(cat))

        val result = categoryService.getCategoryById(10L, 1L, user)

        assertThat(result.name).isEqualTo("Salary")
    }

    @Test
    fun `getCategoryById_shouldThrowNotFoundException_whenNotFound`() {
        stubMember()
        whenever(categoryRepository.findByOrganizationIdAndId(10L, 99L)).thenReturn(Optional.empty())

        assertThrows<NotFoundException> { categoryService.getCategoryById(10L, 99L, user) }
    }

    // ── updateCategory ────────────────────────────────────────────────────────

    @Test
    fun `updateCategory_shouldRenameCategoryAndSave`() {
        stubMember()
        val cat = category(1L, "Old Name", CategoryType.EXPENSE)
        whenever(categoryRepository.findByOrganizationIdAndId(10L, 1L)).thenReturn(Optional.of(cat))
        whenever(categoryRepository.existsByOrganizationIdAndNameAndIdNot(10L, "New Name", 1L)).thenReturn(false)
        whenever(categoryRepository.save(any<Category>())).thenAnswer { it.arguments[0] as Category }

        val result = categoryService.updateCategory(10L, 1L, "New Name", null, user)

        assertThat(result.name).isEqualTo("New Name")
    }

    @Test
    fun `updateCategory_shouldThrowConflictException_whenNewNameAlreadyExists`() {
        stubMember()
        val cat = category(1L, "Old Name", CategoryType.EXPENSE)
        whenever(categoryRepository.findByOrganizationIdAndId(10L, 1L)).thenReturn(Optional.of(cat))
        whenever(categoryRepository.existsByOrganizationIdAndNameAndIdNot(10L, "Existing", 1L)).thenReturn(true)

        assertThrows<ConflictException> { categoryService.updateCategory(10L, 1L, "Existing", null, user) }
    }

    @Test
    fun `updateCategory_shouldAssignNewParent_whenValid`() {
        stubMember()
        val parent = category(2L, "Housing", CategoryType.EXPENSE)
        val cat = category(1L, "Rent", CategoryType.EXPENSE)
        whenever(categoryRepository.findByOrganizationIdAndId(10L, 1L)).thenReturn(Optional.of(cat))
        whenever(categoryRepository.findByOrganizationIdAndId(10L, 2L)).thenReturn(Optional.of(parent))
        whenever(categoryRepository.save(any<Category>())).thenAnswer { it.arguments[0] as Category }

        val result = categoryService.updateCategory(10L, 1L, null, 2L, user)

        assertThat(result.parentCategory).isEqualTo(parent)
    }

    @Test
    fun `updateCategory_shouldThrowValidationException_whenCategorySetAsItsOwnParent`() {
        stubMember()
        val cat = category(1L, "Housing", CategoryType.EXPENSE)
        whenever(categoryRepository.findByOrganizationIdAndId(10L, 1L)).thenReturn(Optional.of(cat))

        assertThrows<ValidationException> { categoryService.updateCategory(10L, 1L, null, 1L, user) }
    }

    @Test
    fun `updateCategory_shouldThrowValidationException_whenNewParentWouldCreateCycle`() {
        stubMember()
        // grandparent(id=1) → child(id=2). Attempting to set grandparent's parent to child.
        val grandparent = category(1L, "Housing", CategoryType.EXPENSE)
        val child = category(2L, "Rent", CategoryType.EXPENSE, parent = grandparent)
        whenever(categoryRepository.findByOrganizationIdAndId(10L, 1L)).thenReturn(Optional.of(grandparent))
        whenever(categoryRepository.findByOrganizationIdAndId(10L, 2L)).thenReturn(Optional.of(child))

        assertThrows<ValidationException> {
            categoryService.updateCategory(10L, 1L, null, 2L, user)
        }
    }

    // ── deleteCategory ────────────────────────────────────────────────────────

    @Test
    fun `deleteCategory_shouldDeleteCategory_whenFound`() {
        stubMember()
        val cat = category(1L, "Housing", CategoryType.EXPENSE)
        whenever(categoryRepository.findByOrganizationIdAndId(10L, 1L)).thenReturn(Optional.of(cat))
        whenever(transactionRepository.existsByCategoryId(1L)).thenReturn(false)

        categoryService.deleteCategory(10L, 1L, user)

        verify(categoryRepository).delete(cat)
    }

    @Test
    fun `deleteCategory_shouldThrowConflictException_whenCategoryIsInUseByTransactions`() {
        stubMember()
        val cat = category(1L, "Housing", CategoryType.EXPENSE)
        whenever(categoryRepository.findByOrganizationIdAndId(10L, 1L)).thenReturn(Optional.of(cat))
        whenever(transactionRepository.existsByCategoryId(1L)).thenReturn(true)

        assertThrows<ConflictException> { categoryService.deleteCategory(10L, 1L, user) }
    }

    @Test
    fun `deleteCategory_shouldThrowNotFoundException_whenNotFound`() {
        stubMember()
        whenever(categoryRepository.findByOrganizationIdAndId(10L, 99L)).thenReturn(Optional.empty())

        assertThrows<NotFoundException> { categoryService.deleteCategory(10L, 99L, user) }
    }

    @Test
    fun `deleteCategory_shouldThrowAuthorizationException_whenNotMember`() {
        stubNotMember()

        assertThrows<AuthorizationException> { categoryService.deleteCategory(10L, 1L, user) }
    }

    // ── seedDefaultCategories ─────────────────────────────────────────────────

    @Test
    fun `seedDefaultCategories_shouldSkipSeeding_whenCategoriesAlreadyExist`() {
        whenever(categoryRepository.existsByOrganizationId(10L)).thenReturn(true)

        categoryService.seedDefaultCategories(org, user)

        verify(categoryRepository, times(0)).save(any<Category>())
        verify(categoryRepository, times(0)).saveAll<Category>(any())
    }

    @Test
    fun `seedDefaultCategories_shouldCreatePersonalCategories_whenPersonalOrgHasNone`() {
        whenever(categoryRepository.existsByOrganizationId(20L)).thenReturn(false)
        whenever(categoryRepository.save(any<Category>())).thenAnswer { it.arguments[0] as Category }
        whenever(categoryRepository.saveAll<Category>(any())).thenAnswer { it.arguments[0] as List<*> }

        categoryService.seedDefaultCategories(personalOrg, user)

        val captor = argumentCaptor<Category>()
        verify(categoryRepository, times(4 + 8)).save(captor.capture())
        val savedNames = captor.allValues.map { it.name }
        assertThat(savedNames).contains("Salary", "Investment", "Housing", "Food & Groceries")
        assertThat(captor.allValues.filter { it.type == CategoryType.INCOME }).isNotEmpty
        assertThat(captor.allValues.filter { it.type == CategoryType.EXPENSE }).isNotEmpty
    }

    @Test
    fun `seedDefaultCategories_shouldCreateSharedCategories_whenSharedOrgHasNone`() {
        whenever(categoryRepository.existsByOrganizationId(10L)).thenReturn(false)
        whenever(categoryRepository.save(any<Category>())).thenAnswer { it.arguments[0] as Category }
        whenever(categoryRepository.saveAll<Category>(any())).thenAnswer { it.arguments[0] as List<*> }

        categoryService.seedDefaultCategories(org, user)

        val captor = argumentCaptor<Category>()
        verify(categoryRepository, times(3 + 9)).save(captor.capture())
        val savedNames = captor.allValues.map { it.name }
        assertThat(savedNames).contains("Revenue", "Financial Income", "Payroll & Compensation", "IT & Infrastructure")
    }
}
