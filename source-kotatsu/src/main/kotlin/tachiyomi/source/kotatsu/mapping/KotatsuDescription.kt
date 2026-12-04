// SPDX-License-Identifier: GPL-3.0-or-later
package tachiyomi.source.kotatsu.mapping

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.select.NodeTraversor
import org.jsoup.select.NodeVisitor

/*
 * MIKO — L18: many parsers hand over the site's description as HTML (Weeb Central sends
 * `<div><p class="…">…</p></div>`), while the details screen renders Markdown and showed the tags
 * as text. Descriptions with tags become plain text: one blank line between paragraphs and block
 * elements, a line break per `<br>`, "• " per list item, entities decoded. Text without a tag is
 * returned untouched, so plain or Markdown descriptions keep their own formatting.
 */

/** [description] as plain text when it contains HTML tags; itself otherwise. Blank becomes null. */
fun descriptionToPlainText(description: String?): String? {
    if (description == null || !HTML_TAG.containsMatchIn(description)) return description
    val out = StringBuilder()
    NodeTraversor.traverse(
        object : NodeVisitor {
            override fun head(node: Node, depth: Int) {
                when (node) {
                    is TextNode -> out.append(node.text())
                    is Element -> when (node.normalName()) {
                        "br" -> out.append('\n')
                        "li" -> out.append("\n• ")
                        in BLOCK_ELEMENTS -> out.append("\n\n")
                    }
                }
            }

            override fun tail(node: Node, depth: Int) {
                if (node is Element && node.normalName() in BLOCK_ELEMENTS) out.append("\n\n")
            }
        },
        Jsoup.parseBodyFragment(description).body(),
    )
    return out.lineSequence()
        .joinToString("\n") { it.trim() }
        .replace(EXTRA_BLANK_LINES, "\n\n")
        .trim()
        .ifEmpty { null }
}

private val HTML_TAG = Regex("""</?[a-zA-Z][a-zA-Z0-9]*(\s[^<>]*)?/?>""")
private val EXTRA_BLANK_LINES = Regex("""\n{3,}""")
private val BLOCK_ELEMENTS = setOf(
    "p", "div", "section", "article", "blockquote", "ul", "ol", "table", "tr",
    "h1", "h2", "h3", "h4", "h5", "h6", "pre", "hr",
)
