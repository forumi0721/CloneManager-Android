package kr.stonecold.clonemanager.overlay

import android.content.res.Resources
import android.util.Xml
import java.io.StringWriter
import org.xmlpull.v1.XmlPullParser

object UserTypesReader {
    fun readSystemXml(id: Int): String {
        val resources = Resources.getSystem()
        check(id != 0) { "사용자 유형 리소스를 찾을 수 없습니다." }
        val output = StringWriter()
        val serializer = Xml.newSerializer().apply { setOutput(output); startDocument("UTF-8", true) }
        resources.getXml(id).use { parser ->
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        check(parser.namespace.isNullOrEmpty()) { "지원하지 않는 사용자 유형 XML 네임스페이스" }
                        serializer.startTag(null, parser.name)
                        for (index in 0 until parser.attributeCount) {
                            check(parser.getAttributeNamespace(index).isNullOrEmpty()) { "지원하지 않는 XML 속성" }
                            check(parser.getAttributeResourceValue(index, 0) == 0) { "리소스 참조 속성은 아직 지원하지 않습니다." }
                            val value = parser.getAttributeValue(index)
                            check(value != null && !value.startsWith("@") && !value.startsWith("?")) { "참조 속성은 아직 지원하지 않습니다." }
                            serializer.attribute(null, parser.getAttributeName(index), value)
                        }
                    }
                    XmlPullParser.END_TAG -> serializer.endTag(null, parser.name)
                    XmlPullParser.TEXT -> serializer.text(parser.text)
                    XmlPullParser.DOCDECL, XmlPullParser.ENTITY_REF -> error("지원하지 않는 XML 선언")
                }
                event = parser.nextToken()
            }
        }
        serializer.endDocument()
        return output.toString()
    }
}
