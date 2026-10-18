package io.github.hypercopy.hook

import android.content.Context
import java.lang.reflect.Method
import org.luckypray.dexkit.DexKitBridge

class AicrBubbleTargets private constructor(
    @JvmField val show: Method,
    @JvmField val click: Method,
    @JvmField val addCues: Method,
    @JvmField val recordClick: Method,
) {
    companion object {
        @JvmStatic
        fun find(context: Context): AicrBubbleTargets {
            System.loadLibrary("dexkit")
            return DexKitBridge.create(context.applicationInfo.sourceDir).use { bridge ->
                // Short R8 names are reassigned between AICR releases; these anchors survive.
                val show = bridge.findMethod {
                    matcher {
                        addUsingString("BubbleWindowManager")
                        returnType = "void"
                        paramTypes("java.util.List", null)
                    }
                }.single().getMethodInstance(context.classLoader)
                val owner = show.declaringClass
                owner.getDeclaredConstructor(Context::class.java)
                require(owner.declaredFields.any {
                    it.type.name == "com.xiaomi.ai.bubble.core.bubbleview.view.BubbleContainerView"
                }) { "Unsupported AICR bubble manager: ${owner.name}" }
                val click = bridge.findMethod {
                    matcher {
                        declaredClass = owner.name
                        returnType = "void"
                        paramTypes("java.lang.String")
                    }
                }.single().getMethodInstance(context.classLoader)
                val addCues = bridge.findMethod {
                    matcher {
                        declaredClass = owner.name
                        returnType = "void"
                        paramTypes("java.util.List")
                    }
                }.single().getMethodInstance(context.classLoader)
                val recordClick = bridge.findMethod {
                    matcher {
                        addUsingString("ScreenContentRecognition.screenRecognitionEventWatch")
                        returnType = "void"
                        paramTypes("java.lang.String", "android.view.MotionEvent")
                    }
                }.single().getMethodInstance(context.classLoader)
                AicrBubbleTargets(show, click, addCues, recordClick)
            }
        }
    }
}
