package com.aether.app.artifacts

import org.xmlpull.v1.XmlPullParser
import java.io.StringReader

/** Keep the document provider in charge of the destination; this is only a suggested name. */
internal fun artifactExportName(title: String, svg: Boolean = false): String {
    val stem = title.trim().replace(Regex("""(?i)\.(?:html?|svg)$"""), "")
        .replace(Regex("""[^\p{L}\p{N}_-]+"""), "-")
        .take(64).trim('-', '_').trimEnd { it.isHighSurrogate() }.ifBlank { "aether-preview" }
    return stem + if (svg) ".svg" else ".html"
}

/** Standalone SVG loses the HTML sandbox. Only allow static geometry and text. */
internal fun staticSvgForExport(source: String): String? {
    if (source.length > 64_000 || "<!" in source || "<?" in source || '&' in source) return null
    val ns = "http://www.w3.org/2000/svg"
    val xml = source.trim()
    val tags = setOf("svg", "g", "path", "line", "rect", "circle", "ellipse", "polyline",
        "polygon", "text", "tspan", "title", "desc")
    val attrs = setOf("width", "height", "x", "y", "x1", "y1", "x2", "y2", "r", "rx", "ry",
        "cx", "cy", "dx", "dy", "viewBox", "d", "points", "stroke-width", "stroke-linecap",
        "stroke-linejoin", "fill-rule", "opacity", "transform", "font-size", "text-anchor")
    val color = Regex("""(?:#[0-9a-fA-F]{3,8}|[a-zA-Z]+)""")
    return try {
        val parser = android.util.Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(StringReader(xml))
        var roots = 0
        while (parser.nextToken() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType != XmlPullParser.START_TAG) continue
            if (parser.depth > 48 || parser.namespace != ns || parser.name !in tags) return null
            if (parser.depth == 1 && (++roots != 1 || parser.name != "svg")) return null
            for (i in 0 until parser.attributeCount) {
                if (!parser.getAttributeNamespace(i).isNullOrEmpty()) return null
                val key = parser.getAttributeName(i)
                if (key == "fill" || key == "stroke") {
                    if (!color.matches(parser.getAttributeValue(i))) return null
                } else if (key !in attrs) return null
            }
        }
        xml.takeIf { roots == 1 }
    } catch (_: Exception) {
        null
    }
}
