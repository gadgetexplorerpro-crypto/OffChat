package com.example.domain.model

object LegalConfig {
    const val SUPPORT_EMAIL = "gadgetexplorerpro@gmail.com"

    const val DEEP_LINK_PRIVACY = "offchat://privacy-policy"
    const val DEEP_LINK_TERMS = "offchat://terms-of-service"
    const val DEEP_LINK_DELETE_DATA = "offchat://delete-data"
    const val DEEP_LINK_DELETE_ACCOUNT = "offchat://delete-account"

    /**
     * Normalizes a GitHub repository URL (`https://github.com/<owner>/<repo>`) or a
     * GitHub Pages base URL (`https://<owner>.github.io/<repo>`) entered by the user.
     */
    fun normalizeBaseUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isBlank()) return ""
        return if (trimmed.startsWith("https://")) trimmed else ""
    }

    fun isConfigured(baseUrl: String): Boolean {
        val normalized = normalizeBaseUrl(baseUrl)
        return normalized.startsWith("https://") &&
            !normalized.contains("<") &&
            !normalized.contains(">") &&
            normalized.length > "https://a.b".length
    }

    /**
     * Resolves a document URL for both:
     * 1. A standard GitHub repository URL (`https://github.com/owner/repo`) -> `https://github.com/owner/repo/blob/main/docs/<fileName>`
     * 2. A GitHub Pages URL (`https://owner.github.io/repo`) -> `https://owner.github.io/repo/<fileName>`
     * 3. Fallback when unconfigured -> bundled local HTML asset (`file:///android_asset/legal/<fileName>`)
     */
    fun resolveUrl(baseUrl: String, fileName: String): String {
        val normalized = normalizeBaseUrl(baseUrl)
        if (!isConfigured(normalized)) {
            return "file:///android_asset/legal/$fileName"
        }
        return if (normalized.contains("github.com/")) {
            val cleanRepo = normalized
                .substringBefore("/blob/")
                .substringBefore("/tree/")
                .removeSuffix(".git")
            "$cleanRepo/blob/main/docs/$fileName"
        } else {
            "$normalized/$fileName"
        }
    }
}

enum class LegalDocumentType(
    val title: String,
    val fileName: String,
    val deepLinkUri: String
) {
    PRIVACY_POLICY("Privacy Policy", "privacy-policy.html", LegalConfig.DEEP_LINK_PRIVACY),
    TERMS_OF_SERVICE("Terms of Service", "terms-of-service.html", LegalConfig.DEEP_LINK_TERMS),
    DELETE_DATA("Delete App Data", "delete-data.html", LegalConfig.DEEP_LINK_DELETE_DATA),
    DELETE_ACCOUNT("Delete Account & Identity", "delete-account.html", LegalConfig.DEEP_LINK_DELETE_ACCOUNT);

    val bundledAssetUrl: String
        get() = "file:///android_asset/legal/$fileName"

    fun resolveGithubUrl(baseUrl: String): String = LegalConfig.resolveUrl(baseUrl, fileName)
}
