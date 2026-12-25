package eu.kanade.presentation.privatelibrary

import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** A mistake here could leave the app without an icon on the home screen. */
class AppDisguiseTest {

    private val aliases = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(File("src/main/AndroidManifest.xml"))
        .getElementsByTagName("activity-alias")
        .let { nodes -> List(nodes.length) { nodes.item(it) as Element } }

    @Test
    fun `every disguise is in the manifest`() {
        aliases.map { "eu.kanade.tachiyomi" + it.getAttribute("android:name") } shouldContainExactlyInAnyOrder
            AppDisguise.entries.map { it.aliasName }
    }

    @Test
    fun `only the normal icon is enabled at first`() {
        aliases.filter { it.getAttribute("android:enabled") != "false" }
            .map { "eu.kanade.tachiyomi" + it.getAttribute("android:name") } shouldBe listOf(AppDisguise.NONE.aliasName)
    }

    @Test
    fun `every disguise opens the app from the home screen`() {
        aliases.forEach { alias ->
            alias.getAttribute("android:targetActivity") shouldBe ".ui.main.MainActivity"
            val category = alias.getElementsByTagName("category").item(0) as Element
            category.getAttribute("android:name") shouldBe "android.intent.category.LAUNCHER"
        }
    }
}
