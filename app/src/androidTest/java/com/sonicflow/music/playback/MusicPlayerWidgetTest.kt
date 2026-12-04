package com.sonicflow.music.playback

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.XmlResourceParser
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.xmlpull.v1.XmlPullParser

@RunWith(AndroidJUnit4::class)
class MusicPlayerWidgetTest {
    @Test
    fun widgetProviderIsRegisteredWithHomeScreenControlsAndResizeSupport() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val component = ComponentName(context, MusicPlayerWidgetProvider::class.java)
        val receiver = context.packageManager.getReceiverInfo(
            component,
            PackageManager.GET_META_DATA,
        )
        assertFalse(receiver.exported)
        val providerXmlId = receiver.metaData.getInt("android.appwidget.provider")
        assertTrue(providerXmlId > 0)

        val parser = context.resources.getXml(providerXmlId)
        try {
            var event = parser.eventType
            while (event != XmlPullParser.START_TAG && event != XmlPullParser.END_DOCUMENT) {
                event = parser.next()
            }
            assertEquals(XmlPullParser.START_TAG, event)
            assertEquals("appwidget-provider", parser.name)
            assertTrue(parser.getAttributeValue(ANDROID_NAMESPACE, "minWidth").startsWith("220"))
            assertTrue(parser.getAttributeValue(ANDROID_NAMESPACE, "minHeight").startsWith("110"))
            assertEquals("0", parser.getAttributeValue(ANDROID_NAMESPACE, "updatePeriodMillis"))
            assertNotNull(parser.getAttributeValue(ANDROID_NAMESPACE, "resizeMode"))
            assertEquals("0x1", parser.getAttributeValue(ANDROID_NAMESPACE, "widgetCategory"))
        } finally {
            (parser as XmlResourceParser).close()
        }
    }

    private companion object {
        const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"
    }
}
