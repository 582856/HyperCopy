package io.github.hypercopy.hook

import android.content.Context
import java.lang.reflect.Constructor
import java.lang.reflect.Method
import org.luckypray.dexkit.DexKitBridge

class AicrBubbleTargets private constructor(
    @JvmField val show: Method,
    @JvmField val click: Method,
    @JvmField val addCues: Method,
    @JvmField val recordClick: Method?,
    @JvmField val constructor: Constructor<*>,
    @JvmField val serviceClass: Class<*>?,
) {
    companion object {
        const val SERVICE_CLASS = "com.xiaomi.ai.bubble.core.service.IntentBubbleService"

        @JvmStatic
        fun find(context: Context): AicrBubbleTargets =
            find(context.applicationInfo.sourceDir, context.classLoader)

        @JvmStatic
        fun find(apkPath: String, classLoader: ClassLoader): AicrBubbleTargets {
            System.loadLibrary("dexkit")
            return DexKitBridge.create(apkPath).use { bridge ->
                // Short R8 names are reassigned between AICR releases; these anchors survive.
                val show = bridge.findMethod {
                    matcher {
                        addUsingString("BubbleWindowManager")
                        returnType = "void"
                        paramTypes("java.util.List", null)
                    }
                }.single().getMethodInstance(classLoader)
                val owner = show.declaringClass
                val constructor = owner.declaredConstructors.single {
                    it.parameterTypes.size == 1 &&
                        (it.parameterTypes[0] == Context::class.java || it.parameterTypes[0].name == SERVICE_CLASS)
                }
                val serviceClass = constructor.parameterTypes[0].takeIf { it.name == SERVICE_CLASS }
                require(owner.declaredFields.any {
                    it.type.name == "com.xiaomi.ai.bubble.core.bubbleview.view.BubbleContainerView"
                }) { "Unsupported AICR bubble manager: ${owner.name}" }
                val click = bridge.findMethod {
                    matcher {
                        declaredClass = owner.name
                        returnType = "void"
                        paramTypes("java.lang.String")
                    }
                }.single().getMethodInstance(classLoader)
                val addCues = serviceClass?.getDeclaredMethod("onCuesReceived", List::class.java) ?: bridge.findMethod {
                    matcher {
                        declaredClass = owner.name
                        returnType = "void"
                        paramTypes("java.util.List")
                    }
                }.single().getMethodInstance(classLoader)
                val recordClick = bridge.findMethod {
                    matcher {
                        addUsingString("ScreenContentRecognition.screenRecognitionEventWatch")
                        returnType = "void"
                        paramTypes(null, "android.view.MotionEvent")
                    }
                }.singleOrNull()?.getMethodInstance(classLoader)?.takeIf {
                    val motion = it.parameterTypes[0]
                    motion == String::class.java ||
                        (motion.isEnum && motion.enumConstants?.any { value -> isClickMotion(value) } == true)
                }
                AicrBubbleTargets(show, click, addCues, recordClick, constructor, serviceClass)
            }
        }

        @JvmStatic
        fun isClickMotion(motion: Any?): Boolean =
            motion == "click" || (motion is Enum<*> && motion.name == "CLICK")
    }
}
