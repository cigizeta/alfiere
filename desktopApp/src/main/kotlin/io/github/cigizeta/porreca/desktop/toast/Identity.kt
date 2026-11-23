package io.github.cigizeta.porreca.desktop.toast

import java.lang.foreign.Arena
import java.lang.foreign.MemorySegment

/**
 * porreca's AppUserModelID. Registered per user under HKCU, so no installer and no admin rights
 * are needed; Windows reads the toast header ("porreca") and icon from this key.
 */
const val APP_ID = "io.github.cigizeta.porreca"

private const val KEY_PATH = "Software\\Classes\\AppUserModelId\\$APP_ID"

// HKEY_CURRENT_USER is the predefined handle 0x80000001, sign-extended to 64 bits.
private val HKEY_CURRENT_USER: MemorySegment = MemorySegment.ofAddress(0xFFFFFFFF80000001UL.toLong())
private const val KEY_WRITE = 0x20006
private const val REG_SZ = 1

private val advapi32 = library("advapi32")
private val regCreateKeyEx = advapi32.function(
    "RegCreateKeyExW", INT, PTR, PTR, INT, PTR, INT, INT, PTR, PTR, PTR,
)
private val regSetValueEx = advapi32.function("RegSetValueExW", INT, PTR, PTR, INT, INT, PTR, INT)
private val regCloseKey = advapi32.function("RegCloseKey", INT, PTR)

/** Writes porreca's AppUserModelID key; harmless to repeat. */
fun registerIdentity() {
    Arena.ofConfined().use { arena ->
        val key = arena.allocate(PTR)
        val status = regCreateKeyEx.invokeWithArguments(
            HKEY_CURRENT_USER, arena.wide(KEY_PATH), 0, MemorySegment.NULL, 0, KEY_WRITE,
            MemorySegment.NULL, key, MemorySegment.NULL,
        ) as Int
        check("RegCreateKeyExW", status, hresult = false)
        val handle = key.pointer()
        try {
            setString(arena, handle, "DisplayName", "porreca")
        } finally {
            regCloseKey.invokeWithArguments(handle)
        }
    }
}

private fun setString(arena: Arena, key: MemorySegment, name: String, value: String) {
    val data = arena.wide(value)
    val status = regSetValueEx.invokeWithArguments(
        key, arena.wide(name), 0, REG_SZ, data, data.byteSize().toInt(),
    ) as Int
    check("RegSetValueExW($name)", status, hresult = false)
}
