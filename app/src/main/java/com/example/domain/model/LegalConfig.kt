package com.example.domain.model

import android.content.Context

object LegalConfig {
    const val SUPPORT_EMAIL = "gadgetexplorerpro@gmail.com"

    const val DEEP_LINK_PRIVACY = "offchat://privacy-policy"
    const val DEEP_LINK_TERMS = "offchat://terms-of-service"
    const val DEEP_LINK_DELETE_DATA = "offchat://delete-data"
    const val DEEP_LINK_DELETE_ACCOUNT = "offchat://delete-account"

    /**
     * Converts any valid GitHub repository URL (`https://github.com/<owner>/<repo>`) or
     * GitHub Pages URL (`https://<owner>.github.io/<repo>`) into ONE canonical GitHub Pages
     * base URL (`https://<owner>.github.io/<repo>`).
     *
     * Returns an empty string if the input is blank, contains placeholders, or uses a non-HTTPS scheme.
     */
    fun normalizeToGithubPagesBaseUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isBlank()) return ""
        if (trimmed.contains("<") || trimmed.contains(">") || trimmed.contains(" ")) return ""

        val withScheme = when {
            trimmed.startsWith("https://", ignoreCase = true) -> "https://" + trimmed.substring(8)
            trimmed.contains("://") -> return "" // Reject http://, javascript:, file://, etc.
            trimmed.startsWith("github.com/", ignoreCase = true) ||
                trimmed.contains(".github.io", ignoreCase = true) -> "https://$trimmed"
            else -> return ""
        }

        val cleaned = withScheme
            .substringBefore("?")
            .substringBefore("#")
            .removeSuffix("/index.html")
            .removeSuffix("/privacy-policy.html")
            .removeSuffix("/terms-of-service.html")
            .removeSuffix("/delete-data.html")
            .removeSuffix("/delete-account.html")
            .trimEnd('/')

        val withoutScheme = cleaned.removePrefix("https://")
        if (withoutScheme.startsWith("github.com/", ignoreCase = true)) {
            val parts = withoutScheme
                .substringAfter("github.com/")
                .substringBefore("/blob/")
                .substringBefore("/tree/")
                .split("/")
                .filter { it.isNotBlank() }
            if (parts.size < 2) return ""
            val owner = parts[0].lowercase()
            val repo = parts[1].removeSuffix(".git")
            return if (repo.equals("$owner.github.io", ignoreCase = true)) {
                "https://$owner.github.io"
            } else {
                "https://$owner.github.io/$repo"
            }
        }

        return if (cleaned.length > "https://a.b".length && withoutScheme.contains(".")) {
            cleaned
        } else {
            ""
        }
    }

    fun isConfigured(baseUrl: String): Boolean {
        return normalizeToGithubPagesBaseUrl(baseUrl).isNotEmpty()
    }

    /**
     * Returns the single canonical GitHub Pages URL for [fileName], or null when not yet configured.
     */
    fun resolveGithubUrl(baseUrl: String, fileName: String): String? {
        val normalized = normalizeToGithubPagesBaseUrl(baseUrl)
        if (normalized.isEmpty()) return null
        return "$normalized/$fileName"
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

    fun resolveGithubUrl(baseUrl: String): String? = LegalConfig.resolveGithubUrl(baseUrl, fileName)

    fun readBundledHtml(context: Context): String {
        return runCatching {
            context.assets.open("legal/$fileName").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrDefault("<html><body><h1>$title</h1></body></html>")
    }
}
