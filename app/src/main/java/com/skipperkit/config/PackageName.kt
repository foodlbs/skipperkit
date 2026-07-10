package com.skipperkit.config

/**
 * Android package-name shape: dot-separated Java identifiers, at least two
 * segments. Shared by every boundary that accepts a package name from outside
 * the app (remote config, shared imports).
 */
val PACKAGE_NAME_REGEX = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")

fun isValidPackageName(value: String): Boolean = PACKAGE_NAME_REGEX.matches(value)
