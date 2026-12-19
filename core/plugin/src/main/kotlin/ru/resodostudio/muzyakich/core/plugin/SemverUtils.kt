package ru.resodostudio.muzyakich.core.plugin

object SemverUtils {

    data class SemVer(
        val major: Int,
        val minor: Int,
        val patch: Int,
        val preRelease: String? = null,
    ) : Comparable<SemVer> {
        override fun compareTo(other: SemVer): Int {
            if (major != other.major) return major.compareTo(other.major)
            if (minor != other.minor) return minor.compareTo(other.minor)
            if (patch != other.patch) return patch.compareTo(other.patch)
            if (preRelease == null && other.preRelease == null) return 0
            if (preRelease == null) return 1
            if (other.preRelease == null) return -1
            return preRelease.compareTo(other.preRelease)
        }
    }

    fun parse(version: String?): SemVer {
        if (version.isNullOrBlank()) return SemVer(0, 0, 0)
        val cleaned = version.trim().removePrefix("v").removePrefix("V")
        val mainAndPre = cleaned.split("-", limit = 2)
        val mainPart = mainAndPre[0].substringBefore("+")
        val preRelease = mainAndPre.getOrNull(1)?.substringBefore("+")
        val segments = mainPart.split(".")
        val major = segments.getOrNull(0)?.toIntOrNull() ?: 0
        val minor = segments.getOrNull(1)?.toIntOrNull() ?: 0
        val patch = segments.getOrNull(2)?.toIntOrNull() ?: 0
        return SemVer(major, minor, patch, preRelease)
    }

    fun compare(v1: String?, v2: String?): Int {
        return parse(v1).compareTo(parse(v2))
    }
}
