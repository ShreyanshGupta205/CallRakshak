package com.scamshield.app.model

/**
 * Categories of common phone scams.
 * Each type has a simple explanation for elderly users.
 */
enum class ScamType(
    val displayName: String,
    val description: String,
    val warningMessage: String
) {
    IRS_TAX(
        displayName = "Tax Scam",
        description = "Pretends to be the IRS",
        warningMessage = "The IRS will NEVER call and threaten you!"
    ),
    SOCIAL_SECURITY(
        displayName = "Social Security Scam",
        description = "Pretends to be Social Security",
        warningMessage = "Social Security will NEVER suspend your number!"
    ),
    TECH_SUPPORT(
        displayName = "Tech Support Scam",
        description = "Fake computer help",
        warningMessage = "Microsoft and Apple will NEVER call you about viruses!"
    ),
    GRANDPARENT(
        displayName = "Grandparent Scam",
        description = "Pretends to be family in trouble",
        warningMessage = "Always call your family member directly to verify!"
    ),
    LOTTERY_PRIZE(
        displayName = "Prize Scam",
        description = "Fake lottery or prize",
        warningMessage = "You cannot win a contest you never entered!"
    ),
    BANK_FRAUD(
        displayName = "Bank Scam",
        description = "Pretends to be your bank",
        warningMessage = "Your bank will NEVER ask for your PIN or password!"
    ),
    MEDICARE(
        displayName = "Medicare Scam",
        description = "Fake Medicare offer",
        warningMessage = "Medicare will NEVER call to sell you anything!"
    ),
    CHARITY(
        displayName = "Fake Charity",
        description = "Pretends to be a charity",
        warningMessage = "Real charities don't pressure you to donate NOW!"
    ),
    UTILITY(
        displayName = "Utility Scam",
        description = "Threatens to shut off power/gas",
        warningMessage = "Utilities give written notice before shutoff!"
    ),
    ROMANCE(
        displayName = "Romance Scam",
        description = "Fake romantic interest",
        warningMessage = "Never send money to someone you haven't met in person!"
    ),
    INVESTMENT(
        displayName = "Investment Scam",
        description = "Get rich quick scheme",
        warningMessage = "If it sounds too good to be true, it IS!"
    ),
    UNKNOWN(
        displayName = "Suspicious Call",
        description = "Unknown scam type",
        warningMessage = "Be very careful with this caller!"
    );

    companion object {
        fun fromKeywords(text: String): ScamType {
            val lowerText = text.lowercase()
            return when {
                lowerText.containsAny("irs", "tax", "audit", "tax refund") -> IRS_TAX
                lowerText.containsAny("social security", "ssn", "suspend your number") -> SOCIAL_SECURITY
                lowerText.containsAny("microsoft", "apple", "virus", "computer", "tech support") -> TECH_SUPPORT
                lowerText.containsAny("grandson", "grandchild", "jail", "bail", "accident") -> GRANDPARENT
                lowerText.containsAny("lottery", "prize", "winner", "won", "sweepstakes") -> LOTTERY_PRIZE
                lowerText.containsAny("bank", "account", "fraud", "suspicious activity") -> BANK_FRAUD
                lowerText.containsAny("medicare", "health insurance", "coverage") -> MEDICARE
                lowerText.containsAny("charity", "donate", "donation", "veteran") -> CHARITY
                lowerText.containsAny("electric", "gas", "utility", "shut off", "disconnect") -> UTILITY
                lowerText.containsAny("love", "marry", "dating", "relationship") -> ROMANCE
                lowerText.containsAny("invest", "bitcoin", "crypto", "guaranteed return") -> INVESTMENT
                else -> UNKNOWN
            }
        }

        private fun String.containsAny(vararg keywords: String): Boolean =
            keywords.any { this.contains(it) }
    }
}
