package kr.stonecold.clonemanager.overlay

import java.io.StringReader
import java.io.StringWriter
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.OutputKeys
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult
import org.xml.sax.InputSource

object UserTypesXml {
    fun setCloneLimit(source: String, limit: Int): String {
        require(limit in 1..99) { "Invalid clone limit" }
        require(!Regex("<!\\s*(DOCTYPE|ENTITY)", RegexOption.IGNORE_CASE).containsMatchIn(source)) { "DTD is not supported" }
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val document = factory.newDocumentBuilder().parse(InputSource(StringReader(source)))
        val root = document.documentElement
        require(root.tagName == "user-types" && root.hasAttribute("version")) { "Unknown user types XML" }
        val nodes = root.getElementsByTagName("profile-type")
        val clones = (0 until nodes.length).map { nodes.item(it) as org.w3c.dom.Element }
            .filter { it.parentNode == root && it.getAttribute("name") == "android.os.usertype.profile.CLONE" }
        require(clones.size <= 1) { "Duplicate clone profile type" }
        val clone = clones.singleOrNull() ?: document.createElement("profile-type").also {
            it.setAttribute("name", "android.os.usertype.profile.CLONE")
            root.appendChild(it)
        }
        if (clone.hasAttribute("max-allowed")) {
            val global = clone.getAttribute("max-allowed").toIntOrNull()
                ?: throw IllegalArgumentException("Invalid global clone limit")
            require(global >= -1) { "Invalid global clone limit" }
            if (global in 0 until limit) clone.setAttribute("max-allowed", limit.toString())
        }
        clone.setAttribute("max-allowed-per-parent", limit.toString())
        val out = StringWriter()
        TransformerFactory.newInstance().newTransformer().apply {
            setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "no")
            setOutputProperty(OutputKeys.ENCODING, "UTF-8")
        }.transform(DOMSource(document), StreamResult(out))
        return out.toString()
    }
}
