package app.rutube.adfree

import app.morphe.patcher.patch.PatchException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class FingerprintTest {
    @Test
    fun acceptsExactlyOneCandidate() {
        assertEquals("selector", uniqueMatch(listOf("selector"), "video"))
    }

    @Test
    fun rejectsMissingAndAmbiguousCandidates() {
        for (candidates in listOf(emptyList(), listOf("first", "second"))) {
            val failure = assertThrows(PatchException::class.java) {
                uniqueMatch(candidates, "video")
            }
            assertEquals("video: expected exactly one match, found ${candidates.size}", failure.message)
        }
    }
}
