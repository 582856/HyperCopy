package io.github.hypercopy.hook

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dalvik.system.PathClassLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ContentExtensionBrowserHooksTest {
    private fun original() = Intent(Intent.ACTION_VIEW, Uri.parse("mibrowser://home?web_url=original"))
        .setComponent(ComponentName("com.android.browser", "com.android.browser.BrowserActivity"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        .putExtra("activity_resizeable", true)

    @Test
    fun selectedBrowserReceivesOriginalUrlAndPreservesExtras() {
        val original = original()
        val url = "https://example.com/path?a=1%262#section"
        val result = ContentExtensionBrowserHooks.rewriteBrowserIntent(original, url, "mark.via")!!
        assertNotSame(original, result)
        assertEquals(Intent.ACTION_VIEW, result.action)
        assertEquals(url, result.dataString)
        assertEquals("mark.via", result.`package`)
        assertNull(result.component)
        assertEquals(original.flags, result.flags)
        assertTrue(result.getBooleanExtra("activity_resizeable", false))
        assertEquals("com.android.browser", original.component?.packageName)
        assertEquals("mibrowser", original.data?.scheme)
    }

    @Test
    fun disabledOrMissingBrowserKeepsSystemIntent() {
        val original = original()
        assertSame(original, ContentExtensionBrowserHooks.rewriteBrowserIntent(original, "https://example.com", null))
        assertSame(original, ContentExtensionBrowserHooks.rewriteBrowserIntent(original, "https://example.com", ""))
    }

    @Test
    fun missingUrlOrSystemIntentIsPreserved() {
        val original = original()
        for (url in listOf(null, "", " ")) {
            assertSame(original, ContentExtensionBrowserHooks.rewriteBrowserIntent(original, url, "mark.via"))
        }
        assertNull(ContentExtensionBrowserHooks.rewriteBrowserIntent(null, "https://example.com", "mark.via"))
    }

    @Test
    fun appAndNonWebSchemesAreNotRedirected() {
        val original = original()
        for (url in listOf("taobao://item?id=1", "bilibili://video/1", "tel:123", "file:///test", "javascript:alert(1)")) {
            assertSame(original, ContentExtensionBrowserHooks.rewriteBrowserIntent(original, url, "mark.via"))
        }
    }

    @Test
    fun schemelessUrlsUseHttps() {
        for (url in listOf("example.com/path", "//example.com/path")) {
            val result = ContentExtensionBrowserHooks.rewriteBrowserIntent(original(), url, "mark.via")!!
            assertEquals("https://example.com/path", result.dataString)
        }
    }

    @Test
    fun httpAndUppercaseSchemesArePreserved() {
        for (url in listOf("http://example.com/path", "HTTPS://example.com/path")) {
            assertEquals(url, ContentExtensionBrowserHooks.rewriteBrowserIntent(original(), url, "mark.via")!!.dataString)
        }
    }

    @Test
    fun iconReplacementOnlyAcceptsSelectedWebBrowser() {
        for (scheme in listOf("http", "https", "HTTPS")) {
            assertTrue(ContentExtensionBrowserHooks.isSelectedBrowserIntent(
                Intent(Intent.ACTION_VIEW, Uri.parse("$scheme://example.com")).setPackage("mark.via"), "mark.via"
            ))
        }
        for (intent in listOf(null, original(),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://u.jd.com/test")).setPackage("com.jingdong.app.mall"),
            Intent(Intent.ACTION_VIEW, Uri.parse("taobao://item?id=1")).setPackage("com.taobao.taobao"),
            Intent(Intent.ACTION_VIEW, Uri.parse("file:///test")).setPackage("mark.via"))) {
            assertTrue(!ContentExtensionBrowserHooks.isSelectedBrowserIntent(intent, "mark.via"))
        }
    }

    @Test
    fun installedIconBindingMethodsMatchHookSignatures() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val info = runCatching { context.packageManager.getApplicationInfo("com.miui.contentextension", 0) }.getOrNull()
        assumeTrue("Requires a device with MIUI Content Extension", info != null)
        val loader = PathClassLoader(info!!.sourceDir, context.classLoader)
        val card = Class.forName("com.miui.contentextension.text.cardview.TaplusRecommendBaseCard", false, loader)
        for ((method, type) in listOf("bindNerInfo" to "Entity", "bindRecommendInfo" to "TextRecommendationInfo")) {
            assertEquals(Void.TYPE, card.getDeclaredMethod(method,
                Class.forName("com.miui.contentextension.data.recognition.$type", false, loader)).returnType)
        }
        val icon = Class.forName("com.miui.contentextension.view.SourceIcon", false, loader)
        for (type in listOf(String::class.java, android.graphics.drawable.Drawable::class.java)) {
            assertEquals(Void.TYPE, icon.getDeclaredMethod("loadIcon", type, String::class.java).returnType)
        }
    }

    @Test
    fun installedContentExtensionBrowserFactoryMatchesHookSignature() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val info = runCatching { context.packageManager.getApplicationInfo("com.miui.contentextension", 0) }.getOrNull()
        assumeTrue("Requires a device with MIUI Content Extension", info != null)
        val loader = PathClassLoader(info!!.sourceDir, context.classLoader)
        val method = Class.forName("com.miui.contentextension.utils.AppsUtils", false, loader)
            .getDeclaredMethod("getIntentWithBrowser", String::class.java)
        method.isAccessible = true
        val url = "https://example.com/hypercopy-browser-test"
        val original = method.invoke(null, url) as Intent
        assertEquals("mibrowser", original.data?.scheme)
        assertEquals(url, original.data?.getQueryParameter("web_url"))
        assertEquals(url, ContentExtensionBrowserHooks.rewriteBrowserIntent(original, url, "mark.via")!!.dataString)
    }
}
