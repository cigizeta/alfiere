package io.github.cigizeta.alfiere.desktop.toast

import io.github.cigizeta.alfiere.desktop.Channel
import java.lang.foreign.Arena
import java.lang.foreign.MemorySegment

/**
 * alfiere's AppUserModelID, the release's or the dev build's. Registered per user under HKCU, so
 * no admin rights are needed; Windows reads the toast header ("Alfiere" or "Alfiere (dev)") from
 * this key. The MSI also writes it, so that uninstalling removes it.
 */
val APP_ID: String = Channel.id

/**
 * The URL scheme a toast click launches, so Windows starts alfiere.exe even when it is closed.
 * Schemes are global and the last program to register one wins, so it is alfiere's
 * reverse-domain identity, not "alfiere"; nobody ever reads it.
 */
val SCHEME: String = APP_ID

private val IDENTITY_KEY = "Software\\Classes\\AppUserModelId\\$APP_ID"
private val SCHEME_KEY = "Software\\Classes\\$SCHEME"

// HKEY_CURRENT_USER is the predefined handle 0x80000001, sign-extended to 64 bits.
private val HKEY_CURRENT_USER: MemorySegment = MemorySegment.ofAddress(0xFFFFFFFF80000001UL.toLong())
private const val KEY_WRITE = 0x20006
private const val REG_SZ = 1
private const val ERROR_FILE_NOT_FOUND = 2

private val advapi32 = library("advapi32")
private val regCreateKeyEx = advapi32.function(
    "RegCreateKeyExW", INT, PTR, PTR, INT, PTR, INT, INT, PTR, PTR, PTR,
)
private val regSetValueEx = advapi32.function("RegSetValueExW", INT, PTR, PTR, INT, INT, PTR, INT)
private val regCloseKey = advapi32.function("RegCloseKey", INT, PTR)
private val regDeleteTree = advapi32.function("RegDeleteTreeW", INT, PTR, PTR)

/**
 * Writes alfiere's AppUserModelID key; harmless to repeat. [icon] is a file on disk (the build's
 * alfiere.ico among the app's resources) that Windows shows on alfiere's toasts.
 */
fun registerIdentity(icon: String?) {
    val values = mutableMapOf<String?, String>("DisplayName" to Channel.name)
    if (icon != null) values["IconUri"] = icon
    writeKey(IDENTITY_KEY, values)
}

/**
 * Registers the `alfiere:` URL scheme for the current user, opening [exe] with the URL as its
 * argument; harmless to repeat, and it follows the exe if the folder moves.
 */
fun registerScheme(exe: String) {
    writeKey(SCHEME_KEY, mapOf(null to "URL:alfiere", "URL Protocol" to ""))
    writeKey("$SCHEME_KEY\\shell\\open\\command", mapOf(null to "\"$exe\" \"%1\""))
}

/** Removes everything alfiere wrote to the registry. */
fun unregisterAll() = deleteKeys(IDENTITY_KEY, SCHEME_KEY)

/** Deletes HKCU keys with their subkeys; a missing key is fine. */
private fun deleteKeys(vararg keys: String) {
    Arena.ofConfined().use { arena ->
        for (key in keys) {
            val status = regDeleteTree.invokeWithArguments(HKEY_CURRENT_USER, arena.wide(key)) as Int
            if (status != ERROR_FILE_NOT_FOUND) check("RegDeleteTreeW", status, hresult = false)
        }
    }
}

/** Creates [path] under HKCU and sets string [values]; a null name is the key's default value. */
private fun writeKey(path: String, values: Map<String?, String>) {
    Arena.ofConfined().use { arena ->
        val key = arena.allocate(PTR)
        val status = regCreateKeyEx.invokeWithArguments(
            HKEY_CURRENT_USER, arena.wide(path), 0, MemorySegment.NULL, 0, KEY_WRITE,
            MemorySegment.NULL, key, MemorySegment.NULL,
        ) as Int
        check("RegCreateKeyExW", status, hresult = false)
        val handle = key.pointer()
        try {
            for ((name, value) in values) {
                val data = arena.wide(value)
                val result = regSetValueEx.invokeWithArguments(
                    handle, name?.let { arena.wide(it) } ?: MemorySegment.NULL, 0, REG_SZ, data, data.byteSize().toInt(),
                ) as Int
                check("RegSetValueExW(${name ?: "default"})", result, hresult = false)
            }
        } finally {
            regCloseKey.invokeWithArguments(handle)
        }
    }
}
