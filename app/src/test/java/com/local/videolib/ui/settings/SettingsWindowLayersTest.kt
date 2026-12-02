package com.local.videolib.ui.settings

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.w3c.dom.Element

class SettingsWindowLayersTest {
    @Test fun preferencesAndFogAreSeparateFullWindowRootLayers() {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val layout = factory.newDocumentBuilder()
            .parse(File("src/main/res/layout/activity_oneui_settings.xml"))
            .documentElement
        val androidNamespace = "http://schemas.android.com/apk/res/android"
        val appNamespace = "http://schemas.android.com/apk/res-auto"
        val layers = (0 until layout.childNodes.length)
            .mapNotNull { layout.childNodes.item(it) as? Element }
            .associateBy { it.getAttributeNS(androidNamespace, "id").substringAfter('/') }

        for (id in listOf("settings_container", "settings_glass_container")) {
            val layer = layers[id]
            assertNotNull("Window layer must be a direct ToolbarLayout child: $id", layer)
            requireNotNull(layer)
            assertEquals("root", layer.getAttributeNS(appNamespace, "layout_location"))
            assertEquals("match_parent", layer.getAttributeNS(androidNamespace, "layout_width"))
            assertEquals("match_parent", layer.getAttributeNS(androidNamespace, "layout_height"))
        }
    }
}
