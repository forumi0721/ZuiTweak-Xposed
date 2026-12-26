package kr.stonecold.zuitweak.common

import android.annotation.SuppressLint
import android.annotation.SuppressLint as SuppressLintApp
import android.app.Application
import android.content.pm.ApplicationInfo
import android.content.res.AssetManager
import android.content.res.Resources
import android.content.res.TypedArray
import io.github.libxposed.api.XposedInterface
import kr.stonecold.zuitweak.R
import java.lang.reflect.Constructor
import java.lang.reflect.Field
import java.lang.reflect.Member
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

object AndroidAppHelper {
    // Xposed hooks execute inside SystemUI and need its Application context.
    @SuppressLint("PrivateApi", "DiscouragedPrivateApi")
    @JvmStatic
    fun currentApplication(): Application? {
        return try {
            val at = Class.forName("android.app.ActivityThread")
            at.getDeclaredMethod("currentApplication").invoke(null) as? Application
        } catch (_: Throwable) {
            null
        }
    }
}

object XC_LoadPackage {
    class LoadPackageParam(
        val packageName: String,
        val classLoader: ClassLoader,
        val applicationInfo: ApplicationInfo? = null
    )
}

object XC_InitPackageResources {
    class InitPackageResourcesParam(
        val packageName: String,
        val res: XResources
    )
}

open class XC_MethodHook {
    class MethodHookParam(
        val method: Member,
        val thisObject: Any?,
        val args: Array<Any?>
    ) {
        var returnEarly: Boolean = false
            private set

        var result: Any? = null
            set(value) {
                field = value
                throwable = null
                returnEarly = true
            }

        fun hasThrowable(): Boolean = throwable != null

        var throwable: Throwable? = null
            set(value) {
                field = value
                if (value != null) {
                    returnEarly = true
                }
            }
    }

    open fun beforeHookedMethod(param: MethodHookParam) {}
    open fun afterHookedMethod(param: MethodHookParam) {}
}

abstract class XC_MethodReplacement : XC_MethodHook() {
    abstract fun replaceHookedMethod(param: MethodHookParam): Any?

    override fun beforeHookedMethod(param: MethodHookParam) {
        try {
            param.result = replaceHookedMethod(param)
        } catch (t: Throwable) {
            param.throwable = t
        }
    }

    companion object {
        @JvmStatic
        fun returnConstant(result: Any?): XC_MethodReplacement {
            return object : XC_MethodReplacement() {
                override fun replaceHookedMethod(param: MethodHookParam): Any? = result
            }
        }
    }
}

object XposedBridge {
    @JvmStatic
    fun log(text: String) {
        XposedUtil.xposedInfo("XposedBridge", text)
    }

    @JvmStatic
    fun hookAllConstructors(hookClass: Class<*>, callback: XC_MethodHook) {
        for (ctor in hookClass.declaredConstructors) {
            XposedUtil.hookExecutable(ctor, callback)
        }
    }
}

object XposedHelpers {
    private val classCache = ConcurrentHashMap<String, Class<*>>()
    private val fieldCache = ConcurrentHashMap<String, Field>()
    private val methodCache = ConcurrentHashMap<String, Method>()
    private val ctorCache = ConcurrentHashMap<String, Constructor<*>>()

    @JvmStatic
    fun findClass(className: String, classLoader: ClassLoader?): Class<*> {
        val loader = classLoader ?: ClassLoader.getSystemClassLoader()
        val key = "${System.identityHashCode(loader)}:$className"
        classCache[key]?.let { return it }
        val clazz = Class.forName(className, false, loader)
        classCache[key] = clazz
        return clazz
    }

    @JvmStatic
    fun findClassIfExists(className: String, classLoader: ClassLoader?): Class<*>? {
        return try {
            findClass(className, classLoader)
        } catch (_: Throwable) {
            null
        }
    }

    private fun resolveParameterClasses(classLoader: ClassLoader?, parameterTypes: Array<out Any>): Array<Class<*>> {
        return Array(parameterTypes.size) { index ->
            when (val p = parameterTypes[index]) {
                is Class<*> -> p
                is String -> findClass(p, classLoader)
                else -> throw IllegalArgumentException("Unsupported parameter type: $p")
            }
        }
    }

    @JvmStatic
    fun findMethodExact(clazz: Class<*>, methodName: String, vararg parameterTypes: Any): Method {
        val paramClasses = resolveParameterClasses(clazz.classLoader, parameterTypes)
        val key = "${clazz.name}#$methodName(${paramClasses.joinToString(",") { it.name }})"
        methodCache[key]?.let { return it }
        var cur: Class<*>? = clazz
        while (cur != null) {
            try {
                val method = cur.getDeclaredMethod(methodName, *paramClasses)
                method.isAccessible = true
                methodCache[key] = method
                return method
            } catch (_: NoSuchMethodException) {
                cur = cur.superclass
            }
        }
        throw NoSuchMethodError("${clazz.name}.$methodName(${paramClasses.joinToString(",") { it.name }})")
    }

    @JvmStatic
    fun findConstructorExact(clazz: Class<*>, vararg parameterTypes: Any): Constructor<*> {
        val paramClasses = resolveParameterClasses(clazz.classLoader, parameterTypes)
        val key = "${clazz.name}#<init>(${paramClasses.joinToString(",") { it.name }})"
        ctorCache[key]?.let { return it }
        val ctor = clazz.getDeclaredConstructor(*paramClasses)
        ctor.isAccessible = true
        ctorCache[key] = ctor
        return ctor
    }

    private fun findField(clazz: Class<*>, fieldName: String): Field {
        val key = "${clazz.name}#$fieldName"
        fieldCache[key]?.let { return it }
        var cur: Class<*>? = clazz
        while (cur != null) {
            try {
                val field = cur.getDeclaredField(fieldName)
                field.isAccessible = true
                fieldCache[key] = field
                return field
            } catch (_: NoSuchFieldException) {
                cur = cur.superclass
            }
        }
        throw NoSuchFieldError("${clazz.name}.$fieldName")
    }

    @JvmStatic
    fun getObjectField(obj: Any?, fieldName: String): Any? = findField(obj!!.javaClass, fieldName).get(obj)

    @JvmStatic
    fun setObjectField(obj: Any?, fieldName: String, value: Any?) {
        findField(obj!!.javaClass, fieldName).set(obj, value)
    }

    @JvmStatic
    fun getBooleanField(obj: Any?, fieldName: String): Boolean = findField(obj!!.javaClass, fieldName).getBoolean(obj)

    @JvmStatic
    fun setBooleanField(obj: Any?, fieldName: String, value: Boolean) {
        findField(obj!!.javaClass, fieldName).setBoolean(obj, value)
    }

    @JvmStatic
    fun getIntField(obj: Any?, fieldName: String): Int = findField(obj!!.javaClass, fieldName).getInt(obj)

    @JvmStatic
    fun setIntField(obj: Any?, fieldName: String, value: Int) {
        findField(obj!!.javaClass, fieldName).setInt(obj, value)
    }

    @JvmStatic
    fun getStaticIntField(clazz: Class<*>, fieldName: String): Int = findField(clazz, fieldName).getInt(null)

    @JvmStatic
    fun getSurroundingThis(obj: Any?): Any? = getObjectField(obj, "this$0")

    @JvmStatic
    fun callMethod(obj: Any?, methodName: String, vararg args: Any?): Any? {
        val method = findBestMethod(obj!!.javaClass, methodName, args, staticOnly = false)
        return method.invoke(obj, *args)
    }

    @JvmStatic
    fun callStaticMethod(clazz: Class<*>, methodName: String, vararg args: Any?): Any? {
        val method = findBestMethod(clazz, methodName, args, staticOnly = true)
        return method.invoke(null, *args)
    }

    private fun findBestMethod(clazz: Class<*>, methodName: String, args: Array<out Any?>, staticOnly: Boolean): Method {
        var cur: Class<*>? = clazz
        while (cur != null) {
            val candidates = cur.declaredMethods.filter { m ->
                m.name == methodName &&
                    (!staticOnly || Modifier.isStatic(m.modifiers)) &&
                    m.parameterCount == args.size &&
                    parametersMatch(m.parameterTypes, args)
            }
            if (candidates.isNotEmpty()) {
                val method = candidates.first()
                method.isAccessible = true
                return method
            }
            cur = cur.superclass
        }
        throw NoSuchMethodError("${clazz.name}.$methodName(${args.size} args)")
    }

    private fun parametersMatch(paramTypes: Array<Class<*>>, args: Array<out Any?>): Boolean {
        for (i in paramTypes.indices) {
            val arg = args[i]
            val p = paramTypes[i]
            if (arg == null) {
                if (p.isPrimitive) return false
            } else {
                val boxed = when (p) {
                    Boolean::class.javaPrimitiveType -> Boolean::class.javaObjectType
                    Byte::class.javaPrimitiveType -> Byte::class.javaObjectType
                    Short::class.javaPrimitiveType -> Short::class.javaObjectType
                    Char::class.javaPrimitiveType -> Char::class.javaObjectType
                    Int::class.javaPrimitiveType -> Int::class.javaObjectType
                    Long::class.javaPrimitiveType -> Long::class.javaObjectType
                    Float::class.javaPrimitiveType -> Float::class.javaObjectType
                    Double::class.javaPrimitiveType -> Double::class.javaObjectType
                    else -> p
                }
                if (!boxed.isAssignableFrom(arg.javaClass)) return false
            }
        }
        return true
    }
}

data class ModuleResFwd(val modulePath: String, val resId: Int)

class XResources(val packageName: String) {
    fun setReplacement(pkg: String, type: String, name: String, replacement: Any?) {
        ResourceHookManager.registerReplacement(pkg, type, name, replacement)
    }
}

class XModuleResources private constructor(private val modulePath: String) {
    fun getIdentifier(name: String, defType: String, @Suppress("UNUSED_PARAMETER") defPackage: String): Int {
        if (defType != "string") return 0
        return try {
            R.string::class.java.getDeclaredField(name).getInt(null)
        } catch (_: Throwable) {
            0
        }
    }

    fun fwd(id: Int): ModuleResFwd = ModuleResFwd(modulePath, id)

    companion object {
        fun createInstance(path: String?, @Suppress("UNUSED_PARAMETER") origRes: XResources?): XModuleResources {
            return XModuleResources(path ?: "")
        }
    }
}

object ResourceHookManager {
    private const val TAG = "ResourceHookManager"
    private val MISS = Any()
    private val replacements = ConcurrentHashMap<String, ConcurrentHashMap<String, Any>>()
    private val idCache = ConcurrentHashMap<Int, Any>()
    private val hooksInstalled = AtomicBoolean(false)

    @Volatile
    private var cachedModulePath: String? = null

    @Volatile
    private var cachedModuleResources: Resources? = null

    fun registerReplacement(pkg: String, type: String, name: String, replacement: Any?) {
        if (type != "string" || replacement == null) return
        val pkgMap = replacements.getOrPut(pkg) { ConcurrentHashMap() }
        pkgMap[name] = replacement
    }

    fun hasReplacements(pkg: String): Boolean = replacements[pkg]?.isNotEmpty() == true

    fun installHooks(xposed: XposedInterface, packageName: String) {
        if (!hasReplacements(packageName)) return
        if (!hooksInstalled.compareAndSet(false, true)) return

        val resClass = Resources::class.java
        val taClass = TypedArray::class.java

        hookStringMethod(xposed, resClass.getDeclaredMethod("getText", Int::class.javaPrimitiveType)) { res, id ->
            resolveReplacement(res as Resources, packageName, id)
        }
        hookStringMethod(xposed, resClass.getDeclaredMethod("getText", Int::class.javaPrimitiveType, CharSequence::class.java)) { res, id ->
            resolveReplacement(res as Resources, packageName, id)
        }
        hookStringMethod(xposed, resClass.getDeclaredMethod("getString", Int::class.javaPrimitiveType)) { res, id ->
            resolveReplacement(res as Resources, packageName, id)?.toString()
        }
        hookStringMethod(xposed, resClass.getDeclaredMethod("getString", Int::class.javaPrimitiveType, Array<Any>::class.java)) { res, id, args ->
            val raw = resolveReplacement(res as Resources, packageName, id)?.toString() ?: return@hookStringMethod null
            @Suppress("UNCHECKED_CAST")
            val fmtArgs = args[1] as? Array<Any?> ?: emptyArray()
            String.format(res.configuration.locales[0], raw, *fmtArgs)
        }
        hookStringMethod(xposed, taClass.getDeclaredMethod("getText", Int::class.javaPrimitiveType)) { ta, index ->
            val typedArray = ta as TypedArray
            val resId = typedArray.getResourceId(index, 0)
            if (resId == 0) null else resolveReplacement(typedArray.resources, packageName, resId)
        }
        hookStringMethod(xposed, taClass.getDeclaredMethod("getString", Int::class.javaPrimitiveType)) { ta, index ->
            val typedArray = ta as TypedArray
            val resId = typedArray.getResourceId(index, 0)
            if (resId == 0) null else resolveReplacement(typedArray.resources, packageName, resId)?.toString()
        }
    }

    private inline fun hookStringMethod(
        xposed: XposedInterface,
        method: Method,
        crossinline resolver: (Any, Int) -> Any?
    ) {
        hookStringMethod(xposed, method) { target, id, _ -> resolver(target, id) }
    }

    private inline fun hookStringMethod(
        xposed: XposedInterface,
        method: Method,
        crossinline resolver: (Any, Int, Array<Any?>) -> Any?
    ) {
        try {
            method.isAccessible = true
            xposed.hook(method).intercept { chain ->
                val target = chain.thisObject
                val id = chain.getArg(0) as? Int
                if (target != null && id != null && id != 0) {
                    val args = Array(chain.args.size) { i -> chain.args[i] }
                    val replaced = resolver(target, id, args)
                    if (replaced != null) {
                        return@intercept replaced
                    }
                }
                chain.proceed()
            }
        } catch (t: Throwable) {
            XposedUtil.xposedError(TAG, "Failed to hook ${method.declaringClass.simpleName}.${method.name}: ${t.message}")
        }
    }

    fun resolveReplacement(targetRes: Resources, packageName: String, resId: Int): CharSequence? {
        if ((resId ushr 24) != 0x7f) return null
        val pkgMap = replacements[packageName] ?: return null
        val cached = idCache[resId]
        if (cached === MISS) return null
        if (cached != null) return materialize(targetRes, cached)

        val entryName = try {
            targetRes.getResourceEntryName(resId)
        } catch (_: Throwable) {
            idCache[resId] = MISS
            return null
        }

        val replacement = pkgMap[entryName]
        if (replacement == null) {
            idCache[resId] = MISS
            return null
        }
        idCache[resId] = replacement
        return materialize(targetRes, replacement)
    }

    private fun materialize(targetRes: Resources, replacement: Any): CharSequence? {
        return when (replacement) {
            is CharSequence -> replacement
            is ModuleResFwd -> loadModuleString(targetRes, replacement.modulePath, replacement.resId)
            else -> replacement.toString()
        }
    }

    @SuppressLint("DiscouragedPrivateApi")
    @Suppress("DEPRECATION")
    private fun loadModuleString(targetRes: Resources, modulePath: String, moduleResId: Int): CharSequence? {
        if (modulePath.isEmpty() || moduleResId == 0) return null
        return try {
            var modRes = cachedModuleResources
            if (modRes == null || cachedModulePath != modulePath) {
                synchronized(this) {
                    if (cachedModuleResources == null || cachedModulePath != modulePath) {
                        val am = AssetManager::class.java.getDeclaredConstructor().newInstance()
                        val addAssetPath = AssetManager::class.java.getDeclaredMethod("addAssetPath", String::class.java)
                        addAssetPath.isAccessible = true
                        addAssetPath.invoke(am, modulePath)
                        cachedModuleResources = Resources(am, targetRes.displayMetrics, targetRes.configuration)
                        cachedModulePath = modulePath
                    }
                    modRes = cachedModuleResources
                }
            }
            modRes?.getText(moduleResId)
        } catch (_: Throwable) {
            null
        }
    }
}
