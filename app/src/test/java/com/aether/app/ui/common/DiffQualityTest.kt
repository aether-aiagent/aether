package com.aether.app.ui.common

import com.aether.app.core.Diff
import org.junit.Assert.assertEquals
import org.junit.Test

class DiffQualityTest {
    @Test fun ignoresRemovedAndUnchangedMarkers() {
        val report = checkDiffQuality(Diff.parseUnified("@@ -2,2 +20,2 @@\n-TODO \n FIXME \n+// todo: follow up\t"))
        assertEquals(ReviewHits(1, listOf(21)), report.tasks)
        assertEquals(report.tasks, report.trailing)
        assertEquals(0, report.conflicts.total)
    }
    @Test fun capsExamplesAndCountsOncePerLine() {
        val report = checkDiffQuality(Diff.parseUnified("@@ -1,0 +12,5 @@\n" + "+TODO FIXME\n".repeat(4) + "+TODOList\n"))
        assertEquals(ReviewHits(4, listOf(12,13,14)), report.tasks)
    }
    @Test fun mergeCandidatesAreNotSubstrings() {
        val report = checkDiffQuality(Diff.parseUnified("@@ -1,0 +1,4 @@\n+<<<<<<< left\n+=======\n+>>>>>>> right\n+label ======= here"))
        assertEquals(ReviewHits(3, listOf(1,2,3)), report.conflicts)
    }
    @Test fun diff3AndWideMarkersAreRecognized() {
        val report = checkDiffQuality(Diff.parseUnified(
            "@@ -1,0 +10,4 @@\n+||||||| base\n+<<<<<<<< ours\n+========\n+|||||| name"
        ))
        assertEquals(ReviewHits(3, listOf(10, 11, 12)), report.conflicts)
    }

    @Test fun invisibleDirectionControlsCountOncePerAddedLine() {
        val report = checkDiffQuality(Diff.parseUnified(
            "@@ -1,2 +12,5 @@\n-removed \u202e\n unchanged \u2066\n+שלום العربية 👩\u200d💻" +
                "\n+prefix\u2067text\u2069\n+\u202eoverride\n+\u200e"
        ))
        assertEquals(ReviewHits(3, listOf(14, 15, 16)), report.directionControls)
    }
}
