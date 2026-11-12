package studio.narto.android.pip

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.MainActivity

class PictureInPictureTest {
    @Test fun productionActivitySupportsNativePictureInPicture() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val parser = context.assets.openXmlResourceParser("AndroidManifest.xml")
        var supported = false
        parser.use {
            while (parser.eventType != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == org.xmlpull.v1.XmlPullParser.START_TAG && parser.name == "activity" &&
                    parser.getAttributeValue("http://schemas.android.com/apk/res/android", "name") == MainActivity::class.java.name)
                    supported = parser.getAttributeBooleanValue("http://schemas.android.com/apk/res/android", "supportsPictureInPicture", false)
                parser.next()
            }
        }
        assertTrue("The player activity must support native PiP with its caption layer", supported)
    }
}
