package kr.stonecold.zuitweak.rro

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RroRepositoryTest {
    @Test fun validatesBothSizeAndDigest() {
        val bytes = "abc".toByteArray()
        val pkg = RroPackage("test", "1.0.0", 1, "packages/test.zip", "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", 3, 1)
        assertTrue(RroRepository.verify(bytes, pkg))
        assertFalse(RroRepository.verify("abd".toByteArray(), pkg))
        assertFalse(RroRepository.verify(bytes, pkg.copy(size = 4)))
    }
}
