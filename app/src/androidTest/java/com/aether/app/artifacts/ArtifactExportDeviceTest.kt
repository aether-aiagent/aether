package com.aether.app.artifacts

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

// Use the platform XML parser: a local JVM's android.util.Xml stub would turn
// every parse into a null result and make rejection tests pass by accident.
@RunWith(AndroidJUnit4::class)
class ArtifactExportDeviceTest {
    private fun svg(inner: String) =
        """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 32 32">$inner</svg>"""

    @Test fun allowsStaticGeometryAndUnicodeText() {
        val source = svg("""<g fill="#3ddc84"><circle cx="8" cy="8" r="4"/><text>Привет</text></g>""")
        assertEquals(source, staticSvgForExport("  $source  "))
    }

    @Test fun unsupportedMarkupRequiresSandboxedHtmlInsteadOfStandaloneSvg() {
        for (markup in listOf(
            "<script/>", "<foreignObject/>", "<style/>",
            """<rect style="fill: red"/>""",
            """<circle onload="unused"/>""",
            """<path fill="url(#pattern)"/>""",
            """<g xmlns="urn:other"/>""",
            """<text xml:lang="ru">Текст</text>""",
        )) {
            assertNull(markup, staticSvgForExport(svg(markup)))
        }
    }

    @Test fun invalidMissingNamespaceAndExcessiveInputsFailClosed() {
        assertNull(staticSvgForExport("<svg><circle/></svg>"))
        assertNull(staticSvgForExport(svg("<g>")))
        assertNull(staticSvgForExport(svg("<g>".repeat(48) + "</g>".repeat(48))))
        assertNull(staticSvgForExport(svg(" ".repeat(64_001))))
    }

    @Test fun suggestedNameUsesActualFormatAndKeepsLocalizedLetters() {
        assertEquals("Мой-проект.svg", artifactExportName("  Мой проект.HTML ", svg = true))
        assertEquals("図表-3.html", artifactExportName("図表 / 3.SVG"))
        assertEquals("aether-preview.html", artifactExportName("../"))
        assertTrue(artifactExportName("Б".repeat(90)).removeSuffix(".html").length <= 64)
    }
}
