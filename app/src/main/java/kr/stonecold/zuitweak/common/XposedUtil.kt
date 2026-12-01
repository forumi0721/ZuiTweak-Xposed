package kr.stonecold.zuitweak.common

import android.util.Log
import io.github.libxposed.api.XposedInterface
import kr.stonecold.zuitweak.BuildConfig
import java.lang.reflect.Executable

@Suppress("unused")
object XposedUtil {
    private var xposed: XposedInterface? = null

    enum class LogLevel(val level: Int) {
        TRACE(0),
        DEBUG(1),
        VERBOSE(2),
        INFO(3),
        WARNING(4),
        ERROR(5),
        FATAL(6),
        NONE(7)
    }

    @Suppress("MemberVisibilityCanBePrivate")
    var currentLogLevel: LogLevel = if (BuildConfig.DEBUG) {
        LogLevel.DEBUG
    } else {
        LogLevel.INFO
    }

    fun attach(xposed: XposedInterface) {
        this.xposed = xposed
    }

    private fun writeLog(priority: Int, tag: String, message: String) {
        xposed?.log(priority, tag, message)
    }

    fun xposedTrace(tag: String, message: String) {
        if (currentLogLevel.level <= LogLevel.TRACE.level) {
            writeLog(Log.VERBOSE, tag, message)
        }
    }

    fun xposedDebug(tag: String, message: String) {
        if (currentLogLevel.level <= LogLevel.DEBUG.level) {
            writeLog(Log.DEBUG, tag, message)
        }
    }

    fun xposedVerbose(tag: String, message: String) {
        if (currentLogLevel.level <= LogLevel.VERBOSE.level) {
            writeLog(Log.VERBOSE, tag, message)
        }
    }

    fun xposedInfo(tag: String, message: String) {
        if (currentLogLevel.level <= LogLevel.INFO.level) {
            writeLog(Log.INFO, tag, message)
        }
    }

    fun xposedWarning(tag: String, message: String) {
        if (currentLogLevel.level <= LogLevel.WARNING.level) {
            writeLog(Log.WARN, tag, message)
        }
    }

    fun xposedError(tag: String, message: String) {
        if (currentLogLevel.level <= LogLevel.ERROR.level) {
            writeLog(Log.ERROR, tag, message)
        }
    }

    fun xposedFatal(tag: String, message: String) {
        if (currentLogLevel.level <= LogLevel.FATAL.level) {
            writeLog(Log.ASSERT, tag, message)
        }
    }

    fun xposedException(tag: String, message: String) {
        if (currentLogLevel.level <= LogLevel.ERROR.level) {
            writeLog(Log.ERROR, tag, message)
        }
    }

    fun xposedHookMessage(
        tag: String,
        lpparam: XC_LoadPackage.LoadPackageParam,
        className: String,
        methodName: String,
        param: XC_MethodHook.MethodHookParam,
        beforeAfter: String?
    ) {
        val beforeAfterMessage = if (beforeAfter.isNullOrEmpty()) "" else " $beforeAfter"
        xposedDebug(
            "$tag[${lpparam.packageName}]",
            "$className.$methodName$beforeAfterMessage args=[${param.args.joinToString(", ")}], result=[${param.result}]"
        )
    }

    @JvmStatic
    fun getClassMethodName(className: String, methodName: String, vararg parameterTypes: Any): String {
        val parameterTypeNames = parameterTypes.mapNotNull { param ->
            when (param) {
                is Class<*> -> {
                    if (param.isArray) {
                        (param.componentType?.name ?: param.name) + "[]"
                    } else {
                        param.name
                    }
                }
                is String -> param
                else -> null
            }
        }.toTypedArray()

        val qualifiedName = if (methodName.isEmpty()) className else "$className.$methodName"
        return "$qualifiedName(${parameterTypeNames.joinToString(",") { it.split(".").last() }})"
    }

    @JvmStatic
    fun hookExecutable(executable: Executable, callback: XC_MethodHook) {
        val xp = xposed ?: error("XposedInterface is not attached")
        executable.isAccessible = true
        xp.hook(executable).intercept { chain ->
            val argsArray = Array(chain.args.size) { i -> chain.args[i] }
            val param = XC_MethodHook.MethodHookParam(chain.executable, chain.thisObject, argsArray)
            callback.beforeHookedMethod(param)
            if (param.returnEarly) {
                param.throwable?.let { throw it }
                return@intercept param.result
            }
            try {
                val res = chain.proceed(param.args)
                param.result = res
            } catch (t: Throwable) {
                param.throwable = t
            }
            callback.afterHookedMethod(param)
            param.throwable?.let { throw it }
            param.result
        }
    }

    @JvmStatic
    fun executeHook(
        tagHook: String,
        lpparam: XC_LoadPackage.LoadPackageParam,
        clazzOrClassName: Any,
        methodName: String,
        vararg parameterTypesAndCallback: Any
    ) {
        require(clazzOrClassName is Class<*> || (clazzOrClassName is String && clazzOrClassName.isNotEmpty())) {
            "Unsupported type: ${clazzOrClassName::class.simpleName}"
        }
        require(parameterTypesAndCallback.isNotEmpty() && parameterTypesAndCallback.last() is XC_MethodHook) {
            "No callback defined"
        }

        val tag = "${tagHook}[${lpparam.packageName}]"
        val parameterTypes = parameterTypesAndCallback.dropLast(1).toTypedArray()
        val callback = parameterTypesAndCallback.last() as XC_MethodHook
        val className = if (clazzOrClassName is Class<*>) clazzOrClassName.name else clazzOrClassName as String
        val classMethodName = getClassMethodName(className, methodName, *parameterTypes)

        var successRegister = true
        try {
            val executable = Util.getMethod(clazzOrClassName, lpparam.classLoader, methodName, *parameterTypes) as? Executable
            if (executable == null) {
                xposedError(tag, "Failed to register hook for $classMethodName: class or method was not found")
                successRegister = false
            } else {
                hookExecutable(executable, callback)
            }
        } catch (e: Throwable) {
            val stackTraceString = e.stackTrace.joinToString("\n") { element ->
                "at ${element.className}.${element.methodName}(${element.fileName}:${element.lineNumber})"
            }
            xposedException(tag, "Failed to register hook for $classMethodName: ${e.message}\nStack Trace:\n$stackTraceString")
            successRegister = false
        }

        if (successRegister) {
            xposedInfo(tag, "Successfully registered hook for $classMethodName")
        }
    }

    @JvmStatic
    fun handleHookException(
        tag: String,
        e: Throwable,
        clazzOrClassName: Any,
        methodName: String,
        vararg parameterTypes: Any
    ) {
        if (currentLogLevel.level < LogLevel.ERROR.level) {
            return
        }

        require(clazzOrClassName is Class<*> || (clazzOrClassName is String && clazzOrClassName.isNotEmpty())) {
            "Unsupported type: ${clazzOrClassName::class.simpleName}"
        }

        val className = if (clazzOrClassName is Class<*>) clazzOrClassName.name else clazzOrClassName as String
        val classMethodName = getClassMethodName(className, methodName, *parameterTypes)
        val stackTraceString = e.stackTrace.joinToString("\n") { element ->
            "at ${element.className}.${element.methodName}(${element.fileName}:${element.lineNumber})"
        }

        xposedException(
            tag, "Error occurred while hooking $classMethodName: ${e.message}\nStack Trace:\n$stackTraceString"
        )
    }
}
