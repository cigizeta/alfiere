package io.github.cigizeta.porreca.core

import kotlin.test.Test
import kotlin.test.assertTrue

class PorrecaTest {
    @Test
    fun versionIsCalVer() {
        // YY.M.N: two-digit year, month without a leading zero, release counter below 100 (the
        // Android versionCode packs it into two digits).
        val calVer = Regex("""[1-9]\d\.([1-9]|1[0-2])\.(0|[1-9]\d?)""")
        assertTrue(calVer.matches(Porreca.VERSION), "not YY.M.N: ${Porreca.VERSION}")
    }
}
