package com.hayalos.launcher

/** Scope: the permissions returned for a visible installed package, not special OS access. */
object AppDetailFacts {
    data class PermissionCounts(val declared: Int, val granted: Int)

    fun permissionCounts(names: Array<String>?, flags: IntArray?, grantedFlag: Int): PermissionCounts? {
        if (names.isNullOrEmpty()) {
            return if (flags == null || flags.isEmpty()) PermissionCounts(0, 0) else null
        }
        if (flags == null || flags.size != names.size) return null
        val visible = names.indices.filter { names[it].isNotBlank() }.distinctBy { names[it] }
        return PermissionCounts(
            declared = visible.size,
            granted = visible.count { (flags[it] and grantedFlag) != 0 }
        )
    }
}
