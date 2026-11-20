package io.github.hypercopy.hook

import android.content.Context
import android.content.Intent
import android.view.MotionEvent
import android.view.View
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dalvik.system.PathClassLoader
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AicrBubbleTargetsTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun verify(apk: String, serviceHosted: Boolean) {
        val loader = PathClassLoader(apk, context.classLoader)
        val targets = AicrBubbleTargets.find(apk, loader)
        assertEquals(Void.TYPE, targets.show.returnType)
        assertEquals(List::class.java, targets.show.parameterTypes[0])
        assertEquals(targets.show.declaringClass, targets.click.declaringClass)
        assertArrayEquals(arrayOf(String::class.java), targets.click.parameterTypes)
        assertEquals(serviceHosted, targets.serviceClass != null)
        if (serviceHosted) {
            val service = Class.forName(AicrBubbleTargets.SERVICE_CLASS, false, loader)
            assertEquals(service, targets.constructor.parameterTypes.single())
            assertEquals(service, targets.addCues.declaringClass)
            assertEquals("onCuesReceived", targets.addCues.name)
            service.getDeclaredMethod("handleIntent", Intent::class.java)
            Class.forName("android.app.ContextImpl").getDeclaredMethod("startService", Intent::class.java)
        } else {
            assertEquals(Context::class.java, targets.constructor.parameterTypes.single())
            assertEquals(targets.show.declaringClass, targets.addCues.declaringClass)
        }
        assertArrayEquals(arrayOf(List::class.java), targets.addCues.parameterTypes)
        val recorder = requireNotNull(targets.recordClick)
        assertEquals(MotionEvent::class.java, recorder.parameterTypes[1])
        val motion = recorder.parameterTypes[0]
        assertTrue(motion == String::class.java || motion.enumConstants.orEmpty().any(AicrBubbleTargets::isClickMotion))
        val container = Class.forName("com.xiaomi.ai.bubble.core.bubbleview.view.BubbleContainerView", false, loader)
        container.getDeclaredMethod("onLayout", Boolean::class.javaPrimitiveType,
            Int::class.javaPrimitiveType, Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
        assertEquals(Int::class.javaPrimitiveType, container.getField("c").type)
        assertEquals(Int::class.javaPrimitiveType, container.getField("d").type)
        val bubble = container.getMethod("b", String::class.java).returnType.getField("a").type
        assertTrue(View::class.java.isAssignableFrom(bubble))
        assertTrue(TextView::class.java.isAssignableFrom(bubble.getField("c").type))
        val cue = Class.forName("com.xiaomi.ai.bubble.core.model.CueData", false, loader)
        val json = """{"cueId":"hypercopy.copy_jump#test","category":"copy_jump","type":"action","aliveTime":5,"display":{"targetPackage":"com.taobao.taobao","briefCard":{"title":{"text":"打开淘宝"},"startIcon":{"type":"application","value":"com.taobao.taobao"}}},"actions":[]}"""
        val value = cue.getMethod("fromJson", String::class.java).invoke(null, json)
        assertEquals("hypercopy.copy_jump#test", cue.getMethod("getCueId").invoke(value))
        assertEquals("copy_jump", cue.getMethod("getCategory").invoke(value))
        assertTrue((cue.getMethod("toJson").invoke(value) as String).contains("com.taobao.taobao"))
    }

    @Test fun installedServiceHostedEngineRetainsAllBubbleHookTargets() {
        verify(context.packageManager.getApplicationInfo("com.xiaomi.aicr", 0).sourceDir, true)
    }

    @Test fun legacyEngineRetainsConstructorInjectionAndPositionHooks() {
        val apk = requireNotNull(InstrumentationRegistry.getArguments().getString("aicr_old_apk"))
        verify(apk, false)
    }
}
