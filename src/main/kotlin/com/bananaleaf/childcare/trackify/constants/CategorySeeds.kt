package com.bananaleaf.childcare.trackify.constants

data class CategoryDef(val name: String, val children: List<String> = emptyList())

object CategorySeeds {

    val PERSONAL_INCOME: List<CategoryDef> = listOf(
        CategoryDef("Salary",      listOf("Base Salary", "Bonus")),
        CategoryDef("Freelance"),
        CategoryDef("Investment",  listOf("Dividends", "Interest", "Capital Gains")),
        CategoryDef("Other Income")
    )

    val PERSONAL_EXPENSE: List<CategoryDef> = listOf(
        CategoryDef("Housing",          listOf("Rent", "Utilities", "Maintenance")),
        CategoryDef("Food & Groceries", listOf("Groceries", "Dining Out")),
        CategoryDef("Transport",        listOf("Fuel", "Public Transport", "Taxi")),
        CategoryDef("Healthcare",       listOf("Doctor", "Medicine")),
        CategoryDef("Entertainment",    listOf("Movies", "Subscriptions")),
        CategoryDef("Education"),
        CategoryDef("Shopping",         listOf("Clothes", "Electronics")),
        CategoryDef("Other Expense")
    )

    val SHARED_INCOME: List<CategoryDef> = listOf(
        CategoryDef("Revenue",          listOf("Product Sales", "Service Revenue", "Subscription Revenue", "Licensing")),
        CategoryDef("Other Income",     listOf("Grants", "Sponsorships", "Donations")),
        CategoryDef("Financial Income", listOf("Interest Income", "Investment Income"))
    )

    val SHARED_EXPENSE: List<CategoryDef> = listOf(
        CategoryDef("Payroll & Compensation", listOf("Salaries", "Bonuses", "Contractor Payments", "Employee Benefits")),
        CategoryDef("Operations",             listOf("Office Supplies", "Software & SaaS", "Equipment", "Maintenance")),
        CategoryDef("Marketing & Sales",      listOf("Advertising", "Marketing Tools", "Events", "Promotions")),
        CategoryDef("Facilities",             listOf("Rent", "Utilities", "Internet")),
        CategoryDef("Professional Services",  listOf("Legal", "Accounting", "Consulting")),
        CategoryDef("Travel & Transport",     listOf("Business Travel", "Accommodation", "Transport")),
        CategoryDef("Financial Expenses",     listOf("Bank Fees", "Loan Interest", "Taxes")),
        CategoryDef("IT & Infrastructure",    listOf("Hosting & Cloud", "Domains", "Security")),
        CategoryDef("Miscellaneous",          listOf("General Expenses"))
    )
}
