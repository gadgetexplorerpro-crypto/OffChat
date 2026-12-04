package com.example.domain.model

object LegalConfig {
    const val GITHUB_PAGES_BASE_URL = "https://morphlabsai.github.io/offchat"
    const val PRIVACY_POLICY_URL = "$GITHUB_PAGES_BASE_URL/privacy-policy.html"
    const val TERMS_OF_SERVICE_URL = "$GITHUB_PAGES_BASE_URL/terms-of-service.html"
    const val DELETE_DATA_URL = "$GITHUB_PAGES_BASE_URL/delete-data.html"
    const val DELETE_ACCOUNT_URL = "$GITHUB_PAGES_BASE_URL/delete-account.html"
    const val SUPPORT_EMAIL = "gadgetexplorerpro@gmail.com"
}

enum class LegalDocumentType(
    val title: String,
    val githubUrl: String
) {
    PRIVACY_POLICY("Privacy Policy", LegalConfig.PRIVACY_POLICY_URL),
    TERMS_OF_SERVICE("Terms of Service", LegalConfig.TERMS_OF_SERVICE_URL),
    DELETE_DATA("Delete App Data", LegalConfig.DELETE_DATA_URL),
    DELETE_ACCOUNT("Delete Account & Identity", LegalConfig.DELETE_ACCOUNT_URL)
}
