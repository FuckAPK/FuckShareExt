package org.lyaaz.fuckshare

import android.content.SharedPreferences

class Settings private constructor(private val prefs: SharedPreferences) {

    data class ExcludeRule(
        val targetPkg: String?,
        val mimeExact: String?,
        val mimePrefix: String?,
        val matchesAllMime: Boolean,
    ) {
        fun matchesPackage(packageName: String): Boolean =
            targetPkg == null || targetPkg == packageName

        fun matchesMime(lowerMimeType: String?): Boolean = when {
            matchesAllMime -> true
            mimePrefix != null -> lowerMimeType?.startsWith(mimePrefix) == true
            else -> mimeExact == lowerMimeType
        }
    }

    private class RulesSnapshot(
        val rawText: String?,
        val rawSet: Set<String>,
        val parsedRules: List<ExcludeRule>,
        val fullPackageRules: List<ExcludeRule>,
    )

    private fun String.toSet(): Set<String> {
        return this.takeIf { it.isNotBlank() }
            ?.split(SEPARATOR)
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: setOf()
    }

    val enableHook: Boolean
        get() {
            return prefs.getBoolean(PREF_ENABLE_HOOK, DEFAULT_ENABLE_HOOK)
        }

    @Volatile
    private var rulesSnapshot: RulesSnapshot = buildSnapshot(null, DEFAULT_EXCLUDE_PACKAGES)

    private fun getRulesSnapshot(): RulesSnapshot {
        val text = prefs.getString(PREF_EXCLUDE_PACKAGES, null)
        val current = rulesSnapshot
        if (text == current.rawText) {
            return current
        }
        synchronized(this) {
            val latest = rulesSnapshot
            if (text == latest.rawText) {
                return latest
            }
            val parsedSet = text?.toSet() ?: DEFAULT_EXCLUDE_PACKAGES
            return buildSnapshot(text, parsedSet).also { rulesSnapshot = it }
        }
    }

    val excludePackages: Set<String>
        get() = getRulesSnapshot().rawSet

    fun isPackageFullyExcluded(packageName: String): Boolean {
        val fullRules = getRulesSnapshot().fullPackageRules
        for (rule in fullRules) {
            if (rule.matchesPackage(packageName)) {
                return true
            }
        }
        return false
    }

    fun isExcluded(packageName: String, mimeType: String?): Boolean {
        val rules = getRulesSnapshot().parsedRules
        val lowerMimeType = mimeType?.lowercase()
        for (rule in rules) {
            if (rule.matchesPackage(packageName) && rule.matchesMime(lowerMimeType)) {
                return true
            }
        }
        return false
    }

    val enableForceForwardHook: Boolean
        get() {
            return prefs.getBoolean(
                PREF_ENABLE_FORCE_FORWARD_HOOK,
                DEFAULT_ENABLE_FORCE_FORWARD_HOOK
            )
        }
    val enableForceContentHook: Boolean
        get() {
            return prefs.getBoolean(
                PREF_ENABLE_FORCE_CONTENT_HOOK,
                DEFAULT_ENABLE_FORCE_CONTENT_HOOK
            )
        }
    val enableForceDocumentHook: Boolean
        get() {
            return prefs.getBoolean(
                PREF_ENABLE_FORCE_DOCUMENT_HOOK,
                DEFAULT_ENABLE_FORCE_DOCUMENT_HOOK
            )
        }
    val enableForcePickerHook: Boolean
        get() {
            return prefs.getBoolean(PREF_ENABLE_FORCE_PICKER_HOOK, DEFAULT_ENABLE_FORCE_PICKER_HOOK)
        }

    companion object {
        private val SEPARATOR = "[,\\s]+".toRegex()
        const val PREF_ENABLE_HOOK = "enable_hook"
        const val PREF_EXCLUDE_PACKAGES = "exclude_packages"
        const val PREF_ENABLE_FORCE_FORWARD_HOOK = "enable_force_forward_hook"
        const val PREF_ENABLE_FORCE_CONTENT_HOOK = "enable_force_content_hook"
        const val PREF_ENABLE_FORCE_DOCUMENT_HOOK = "enable_force_document_hook"
        const val PREF_ENABLE_FORCE_PICKER_HOOK = "enable_force_picker_hook"

        const val DEFAULT_ENABLE_HOOK = false
        val DEFAULT_EXCLUDE_PACKAGES = setOf(
            "com.android.providers.media.module"
        )
        const val DEFAULT_ENABLE_FORCE_FORWARD_HOOK = false
        const val DEFAULT_ENABLE_FORCE_CONTENT_HOOK = false
        const val DEFAULT_ENABLE_FORCE_DOCUMENT_HOOK = false
        const val DEFAULT_ENABLE_FORCE_PICKER_HOOK = false

        private fun buildSnapshot(rawText: String?, rawSet: Set<String>): RulesSnapshot {
            val parsed = rawSet.map { rule ->
                val colonIndex = rule.indexOf(':')
                val pkgPart = if (colonIndex == -1) rule else rule.substring(0, colonIndex)
                val mimePart = if (colonIndex == -1) "*" else rule.substring(colonIndex + 1).lowercase()
                val targetPkg = if (pkgPart.isBlank() || pkgPart == "*") null else pkgPart
                val mimePattern = if (mimePart.isBlank()) "*" else mimePart
                when {
                    mimePattern == "*" || mimePattern == "*/*" -> ExcludeRule(
                        targetPkg = targetPkg,
                        mimeExact = null,
                        mimePrefix = null,
                        matchesAllMime = true,
                    )
                    mimePattern.endsWith("/*") -> ExcludeRule(
                        targetPkg = targetPkg,
                        mimeExact = null,
                        mimePrefix = mimePattern.removeSuffix("*"),
                        matchesAllMime = false,
                    )
                    else -> ExcludeRule(
                        targetPkg = targetPkg,
                        mimeExact = mimePattern,
                        mimePrefix = null,
                        matchesAllMime = false,
                    )
                }
            }
            val fullRules = parsed.filter { it.matchesAllMime }
            return RulesSnapshot(rawText, rawSet, parsed, fullRules)
        }

        fun getInstance(prefs: SharedPreferences): Settings = Settings(prefs)
    }
}
