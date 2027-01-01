package kr.stonecold.zuitweak.module

import android.content.Context
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kr.stonecold.zuitweak.BuildConfig
import kr.stonecold.zuitweak.root.RootRunner
import kr.stonecold.zuitweak.root.SuRootRunner
import kr.stonecold.zuitweak.rro.RroPackage
import kr.stonecold.zuitweak.rro.RroRepository

data class ZuiModuleOptions(
    val korean: Boolean = false,
    val promotions: Boolean = false,
    val google: Boolean = false,
    val debloat: Boolean = false,
    val keyboard: Boolean = false,
    val pen: Boolean = false,
    val gps: Boolean = false,
) {
    fun config(): String = listOf(
        "zui_korean_patch" to korean, "zui_block_promotions" to promotions,
        "zui_google_play" to google, "zui_debloat_apps" to debloat,
        "zui_keyboard_mapping" to keyboard, "zui_pen_service" to pen, "zui_gps_feature" to gps,
    ).joinToString("\n", postfix = "\n") { (key, enabled) -> "$key=${if (enabled) "Y" else "N"}" }
}

class ZuiModuleRepository(private val context: Context, private val root: RootRunner = SuRootRunner()) {
    private val rro = RroRepository(File(context.cacheDir, "rro-cache"))

    suspend fun status(): String {
        val result = root.run("""if [ "${'$'}(id -u)" != 0 ]; then echo no-root; exit 1; fi
if [ -f /data/adb/modules/zuitweak-zui/remove ]; then echo remove
elif [ -f /data/adb/modules_update/zuitweak-zui/module.prop ]; then echo pending
elif [ -f /data/adb/modules/zuitweak-zui/disable ]; then echo disabled
elif [ -f /data/adb/modules/zuitweak-zui/module.prop ]; then
  echo installed
  cat /data/adb/modules/zuitweak-zui/zuitweak.properties
  if grep -q '^zui_korean_patch=Y${'$'}' /data/adb/modules/zuitweak-zui/config.prop; then
    if overlays="${'$'}(cmd overlay list 2>/dev/null)"; then
      enabled="${'$'}(printf '%s\n' "${'$'}overlays" | grep -c '^\[x\] kr\.stonecold\.overlay\.' || true)"
      printf 'overlayEnabled=%s\n' "${'$'}enabled"
    else echo overlayStatus=unknown; fi
  fi
else echo absent; fi
legacy=/data/adb/modules/stonecold-conf/config.prop
if [ -f "${'$'}legacy" ] && grep -Eq '^zui_(korean_patch|block_promotions|google_play|debloat_apps|keyboard_mapping|pen_service|gps_feature)=Y${'$'}' "${'$'}legacy"; then echo legacy-active; grep -E '^zui_(korean_patch|block_promotions|google_play|debloat_apps|keyboard_mapping|pen_service|gps_feature)=[YN]${'$'}' "${'$'}legacy"; fi
[ ! -f /data/adb/modules_update/stonecold-conf/module.prop ] || echo legacy-update-pending
[ ! -f /data/adb/modules/stonecold-conf/.zuitweak-migration-backup ] || echo legacy-migration-backup
stamp=/data/adb/zuitweak-migration-boot
if [ -f "${'$'}stamp" ] && [ "${'$'}(cat "${'$'}stamp")" = "${'$'}(cat /proc/sys/kernel/random/boot_id)" ]; then echo migration-reboot; fi
for state in /data/adb/stonecold-conf-state/setting-system-system_locales /data/adb/stonecold-conf-state/property-lenovo-setup-privacy /data/adb/stonecold-conf-state/google-enabled; do [ ! -f "${'$'}state" ] || echo legacy-restore-pending; done""")
        check(result.exitCode == 0 && !result.timedOut) { result.error.ifBlank { "root 권한을 확인할 수 없습니다." } }
        return result.output
    }

    suspend fun install(options: ZuiModuleOptions, model: String, region: String, zuiMajor: Int, fingerprint: String): String = withContext(Dispatchers.IO) {
        require(model in setOf("TB371FC", "TB320FC") && zuiMajor in 15..17)
        require(!options.korean || (model == "TB371FC" && region == "PRC" && zuiMajor == 16))
        require(!options.keyboard || model == "TB371FC")
        require((!options.google && !options.pen) || region != "ROW")
        require(fingerprint.matches(Regex("[A-Za-z0-9_.:/-]{1,256}")))
        val currentStatus = status().lineSequence().toSet()
        check("legacy-active" !in currentStatus && "migration-reboot" !in currentStatus && "legacy-restore-pending" !in currentStatus && "legacy-update-pending" !in currentStatus && "legacy-migration-backup" !in currentStatus) { "StoneColdConf 설정 이전과 재부팅 및 기존 상태 복구가 완료된 후 설치할 수 있습니다." }
        val catalog = if (options.korean) rro.catalog(model, region, zuiMajor) else null
        val pkg: RroPackage? = if (options.korean) {
            catalog?.packages?.filter { it.minModuleVersion <= MODULE_VERSION }?.maxByOrNull { it.versionCode }
                ?: error("이 기기에 맞는 한국어 RRO가 없습니다.")
        } else null
        val rroArchive = pkg?.let { rro.download(it) }
        val work = File(context.cacheDir, "zui-module-${UUID.randomUUID()}")
        check(work.mkdirs())
        try {
            val zipFile = File(work, "module.zip")
            ZipOutputStream(zipFile.outputStream().buffered()).use { zip ->
                fun entry(path: String, bytes: ByteArray) {
                    zip.putNextEntry(ZipEntry(path))
                    zip.write(bytes)
                    zip.closeEntry()
                }
                entry("module.prop", "id=zuitweak-zui\nname=ZuiTweak ZUI Settings\nversion=v$MODULE_VERSION\nversionCode=$MODULE_VERSION\nauthor=ZuiTweak\ndescription=ZUI settings managed by ZuiTweak\n".toByteArray())
                entry("config.prop", options.config().toByteArray())
                entry("zuitweak.properties", "moduleVersion=$MODULE_VERSION\nappVersionCode=${BuildConfig.VERSION_CODE}\nrepositoryVersion=${catalog?.repositoryVersion ?: 0}\nrroVersion=${pkg?.version.orEmpty()}\nrroVersionCode=${pkg?.versionCode ?: 0}\nfingerprint=$fingerprint\n".toByteArray())
                fun copyAsset(path: String, target: String) {
                    val children = context.assets.list(path).orEmpty()
                    if (children.isNotEmpty()) children.forEach { copyAsset("$path/$it", if (target.isEmpty()) it else "$target/$it") }
                    else {
                        if (!options.google && target == "files/stonecold-playstore/com.android.vending.apk") return
                        if (target == "files/stonecold-zui-kr/system.prop") return
                        zip.putNextEntry(ZipEntry(target))
                        context.assets.open(path).use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
                copyAsset("zui-module", "")
                if (rroArchive != null) ZipInputStream(rroArchive.inputStream().buffered()).use { input ->
                    var next = input.nextEntry
                    var count = 0
                    var propertyFound = false
                    while (next != null) {
                        val name = next.name
                        if (!next.isDirectory && name == "system.prop") {
                            check(!propertyFound) { "중복된 RRO 설정 파일입니다." }
                            propertyFound = true
                            zip.putNextEntry(ZipEntry("files/stonecold-zui-kr/system.prop"))
                            input.copyTo(zip)
                            zip.closeEntry()
                        } else if (!next.isDirectory && name.startsWith("16/") && name.substringAfter('/').matches(Regex("[A-Za-z0-9_.-]+\\.apk"))) {
                            check(++count <= 200)
                            zip.putNextEntry(ZipEntry("files/stonecold-zui-kr/$name"))
                            input.copyTo(zip)
                            zip.closeEntry()
                        }
                        input.closeEntry()
                        next = input.nextEntry
                    }
                    check(count > 0 && propertyFound) { "RRO 패키지가 완전하지 않습니다." }
                }
            }
            val path = "'" + zipFile.absolutePath.replace("'", "'\"'\"'") + "'"
            val result = root.run("""if command -v ksud >/dev/null 2>&1; then ksud module install $path
elif [ -x /data/adb/ksu/bin/ksud ]; then /data/adb/ksu/bin/ksud module install $path
elif [ -x /data/adb/ksud ]; then /data/adb/ksud module install $path
elif command -v apd >/dev/null 2>&1; then apd module install $path
elif [ -x /data/adb/ap/bin/apd ]; then /data/adb/ap/bin/apd module install $path
elif [ -x /data/adb/apd ]; then /data/adb/apd module install $path
elif command -v magisk >/dev/null 2>&1; then magisk --install-module $path
else echo '지원하지 않는 root 관리자입니다.' >&2; exit 1; fi""", 180_000)
            check(result.exitCode == 0 && !result.timedOut) { result.error.ifBlank { result.output.ifBlank { "모듈 설치 결과를 확인할 수 없습니다." } } }
            "모듈을 설치했습니다. 재부팅이 필요합니다."
        } finally { work.deleteRecursively() }
    }

    suspend fun migrateLegacy(): String {
        val script = """set -eu
mod=/data/adb/modules/stonecold-conf
config=${'$'}mod/config.prop
[ -f "${'$'}config" ] && [ -f "${'$'}mod/apply.sh" ] || { echo 'StoneColdConf를 찾을 수 없습니다.' >&2; exit 1; }
[ ! -f "${'$'}mod/disable" ] && [ ! -f "${'$'}mod/remove" ] || { echo 'StoneColdConf를 활성화하고 재부팅한 후 이전하세요.' >&2; exit 1; }
[ ! -f /data/adb/modules_update/stonecold-conf/module.prop ] || { echo 'StoneColdConf 업데이트 후 재부팅하세요.' >&2; exit 1; }
backup=${'$'}mod/.zuitweak-migration-backup
[ ! -e "${'$'}backup" ] || { echo '이전 백업을 확인해야 합니다.' >&2; exit 1; }
cp -p "${'$'}config" "${'$'}backup"
awk '/^zui_(korean_patch|block_promotions|google_play|debloat_apps|keyboard_mapping|pen_service|gps_feature)=[YN]${'$'}/{sub(/=Y${'$'}/,"=N")} {print}' "${'$'}backup" > "${'$'}mod/.zuitweak-migration-new"
cat "${'$'}mod/.zuitweak-migration-new" > "${'$'}config"
if ! MODDIR="${'$'}mod" OLD_MODDIR="${'$'}mod" sh "${'$'}mod/apply.sh"; then
  cat "${'$'}backup" > "${'$'}config"
  rm -f "${'$'}mod/.zuitweak-migration-new"
  echo 'StoneColdConf 적용 실패: 기존 설정을 복원했습니다.' >&2
  exit 1
fi
cat /proc/sys/kernel/random/boot_id > /data/adb/zuitweak-migration-boot
rm -f "${'$'}backup" "${'$'}mod/.zuitweak-migration-new"
"""
        val result = root.run(script, 180_000)
        check(result.exitCode == 0 && !result.timedOut) { result.error.ifBlank { result.output.ifBlank { "이전 결과를 확인할 수 없습니다." } } }
        return "StoneColdConf의 ZUI 설정을 해제했습니다. 재부팅 후 모듈을 설치하세요."
    }

    suspend fun remove(): String {
        val result = root.run("""set -e
id=zuitweak-zui
dir=/data/adb/modules/${'$'}id
pending=/data/adb/modules_update/${'$'}id
found=0
if [ -d "${'$'}pending" ]; then [ ! -L "${'$'}pending" ] && grep -Fxq "id=${'$'}id" "${'$'}pending/module.prop"; rm -rf "${'$'}pending"; found=1; fi
if [ -f "${'$'}dir/module.prop" ]; then
  found=1
  [ ! -L "${'$'}dir" ] && grep -Fxq "id=${'$'}id" "${'$'}dir/module.prop"
  if command -v ksud >/dev/null 2>&1; then ksud module uninstall "${'$'}id"
  elif [ -x /data/adb/ksu/bin/ksud ]; then /data/adb/ksu/bin/ksud module uninstall "${'$'}id"
  elif [ -x /data/adb/ksud ]; then /data/adb/ksud module uninstall "${'$'}id"
  elif command -v apd >/dev/null 2>&1; then apd module uninstall "${'$'}id"
  elif [ -x /data/adb/ap/bin/apd ]; then /data/adb/ap/bin/apd module uninstall "${'$'}id"
  elif [ -x /data/adb/apd ]; then /data/adb/apd module uninstall "${'$'}id"
  elif command -v magisk >/dev/null 2>&1; then touch "${'$'}dir/remove"
  else echo '지원하지 않는 root 관리자입니다.' >&2; exit 1; fi
fi
[ "${'$'}found" = 1 ] || { echo '삭제할 모듈이 없습니다.' >&2; exit 1; }""", 30_000)
        check(result.exitCode == 0 && !result.timedOut) { result.error.ifBlank { "모듈 삭제에 실패했습니다." } }
        return "모듈 삭제를 예약했습니다. 재부팅이 필요합니다."
    }

    companion object { const val MODULE_VERSION = 1 }
}
