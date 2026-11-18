package io.github.hypercopy.hook

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.net.Uri
import io.github.libxposed.api.XposedModule
import org.luckypray.dexkit.DexKitBridge
import java.lang.reflect.Modifier

object ContentExtensionBrowserHooks {
    private var installed = false

    @JvmStatic
    fun install(module: XposedModule, context: Context) {
        if (installed) return
        try {
            val method = runCatching {
                Class.forName("com.miui.contentextension.utils.AppsUtils", false, context.classLoader)
                    .getDeclaredMethod("getIntentWithBrowser", String::class.java)
            }.getOrElse {
                System.loadLibrary("dexkit")
                DexKitBridge.create(context.applicationInfo.sourceDir).use { bridge ->
                    bridge.findMethod {
                        matcher {
                            addUsingString("mibrowser://home?origin=contentextension&web_url=")
                            returnType = "android.content.Intent"
                            paramTypes("java.lang.String")
                        }
                    }.single().getMethodInstance(context.classLoader)
                }
            }
            require(method.returnType == Intent::class.java && Modifier.isStatic(method.modifiers))
            method.isAccessible = true
            // This factory is the browser fallback; hooking the general dispatcher would steal app deep links.
            module.hook(method).setId("hypercopy_contentextension_browser_intent").intercept { chain ->
                val original = chain.proceed() as? Intent
                val browser = AicrBrowserHooks.selectedBrowser(module, context)
                val result = rewriteBrowserIntent(original, chain.getArg(0) as? String, browser)
                if (result !== original) {
                    HookLog.d(module, "HyperCopy", "content extension browser intent -> $browser")
                }
                result
            }
            installed = true
            HookLog.d(module, "HyperCopy", "content extension browser hook installed: $method")
            installBrowserIcons(module, context)
        } catch (error: Throwable) {
            HookLog.w(module, "HyperCopy", "install content extension browser hook failed", error)
        }
    }

    private fun installBrowserIcons(module: XposedModule, context: Context) {
        try {
            val loader = context.classLoader
            val card = Class.forName("com.miui.contentextension.text.cardview.TaplusRecommendBaseCard", false, loader)
            val entity = Class.forName("com.miui.contentextension.data.recognition.Entity", false, loader)
            val recommendation = Class.forName("com.miui.contentextension.data.recognition.TextRecommendationInfo", false, loader)
            val apps = Class.forName("com.miui.contentextension.utils.AppsUtils", false, loader)
            val generateIntent = apps.getDeclaredMethod("generateOpenIntent", Context::class.java, recommendation)
            val iconClass = Class.forName("com.miui.contentextension.view.SourceIcon", false, loader)
            val drawableLoader = iconClass.getDeclaredMethod("loadIcon", Drawable::class.java, String::class.java)
            val currentIcon = ThreadLocal<Drawable>()
            // Replace the input before async loading starts, so the old browser icon cannot overwrite it later.
            for (type in listOf(String::class.java, Drawable::class.java)) {
                val load = iconClass.getDeclaredMethod("loadIcon", type, String::class.java)
                module.hook(load).setId("hypercopy_contentextension_browser_icon_${type.simpleName}").intercept { chain ->
                    val icon = currentIcon.get()
                    if (icon == null) chain.proceed()
                    else if (type == Drawable::class.java) chain.proceed(arrayOf<Any?>(icon, ""))
                    else drawableLoader.invoke(chain.getThisObject(), icon, "")
                }
            }
            for ((name, type) in listOf("bindNerInfo" to entity, "bindRecommendInfo" to recommendation)) {
                module.hook(card.getDeclaredMethod(name, type)).setId("hypercopy_contentextension_browser_$name").intercept { chain ->
                    val previous = currentIcon.get()
                    val browser = AicrBrowserHooks.selectedBrowser(module, context)
                    val info = chain.getArg(0)
                    val icon = runCatching {
                        if (browser == null || info == null) return@runCatching null
                        val isBrowser = if (type == entity) {
                            entity.getMethod("getEntityClass").invoke(info) == "URL"
                        } else {
                            // Use the system's own routing decision, including its app-specific exceptions.
                            val canOpen = recommendation.getMethod("isCanOpenWithApp").invoke(info)
                            val intent = try {
                                generateIntent.invoke(null, context, info) as? Intent
                            } finally {
                                recommendation.getMethod("setCanOpenWithApp", Boolean::class.javaPrimitiveType).invoke(info, canOpen)
                            }
                            isSelectedBrowserIntent(intent, browser)
                        }
                        if (isBrowser) context.packageManager.getApplicationIcon(browser) else null
                    }.onFailure { HookLog.w(module, "HyperCopy", "resolve content extension browser icon failed", it) }.getOrNull()
                    currentIcon.set(icon)
                    try {
                        chain.proceed()
                    } finally {
                        if (previous == null) currentIcon.remove() else currentIcon.set(previous)
                    }
                }
            }
            HookLog.d(module, "HyperCopy", "content extension browser icon hooks installed")
        } catch (error: Throwable) {
            HookLog.w(module, "HyperCopy", "install content extension browser icon hooks failed", error)
        }
    }

    internal fun isSelectedBrowserIntent(intent: Intent?, browser: String): Boolean =
        intent?.`package` == browser &&
            (intent.data?.scheme.equals("http", true) || intent.data?.scheme.equals("https", true))

    internal fun rewriteBrowserIntent(original: Intent?, url: String?, browser: String?): Intent? {
        if (original == null || url.isNullOrBlank() || browser.isNullOrBlank()) return original
        val value = url.trim()
        val parsed = Uri.parse(value)
        val uri = if (parsed.scheme == null) {
            Uri.parse(if (value.startsWith("//")) "https:$value" else "https://$value")
        } else parsed
        if ((!uri.scheme.equals("http", true) && !uri.scheme.equals("https", true)) || uri.host.isNullOrBlank()) {
            return original
        }
        return Intent(original).setAction(Intent.ACTION_VIEW).setData(uri).setComponent(null).setPackage(browser)
    }
}
