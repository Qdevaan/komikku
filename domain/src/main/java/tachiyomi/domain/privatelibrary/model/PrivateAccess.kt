package tachiyomi.domain.privatelibrary.model

enum class PrivateAccess {
    /** The list of private entries isn't loaded yet, so nothing should be shown. */
    LOADING,

    /** The entry is private and the private library is locked. */
    LOCKED,

    ALLOWED,
}
