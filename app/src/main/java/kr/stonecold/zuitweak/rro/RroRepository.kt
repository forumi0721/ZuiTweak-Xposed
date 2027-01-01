package kr.stonecold.zuitweak.rro

import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class RroPackage(
    val id: String,
    val version: String,
    val versionCode: Int,
    val path: String,
    val sha256: String,
    val size: Long,
    val minModuleVersion: Int,
)

data class RroCatalog(val repositoryVersion: Int, val packages: List<RroPackage>)

class RroRepository(private val cacheDir: File) {
    suspend fun catalog(model: String, region: String, major: Int): RroCatalog = withContext(Dispatchers.IO) {
        val bytes = get("manifest.json", 256 * 1024)
        val root = JSONObject(bytes.toString(Charsets.UTF_8))
        require(root.getInt("schemaVersion") == 1) { "Unsupported RRO catalog" }
        val packages = root.getJSONArray("packages")
        val compatible = buildList {
            for (i in 0 until packages.length()) {
                val item = packages.getJSONObject(i)
                if (item.getString("model") != model || item.getString("region") != region || item.getInt("zuiMajor") != major) continue
                val path = item.getString("path")
                val hash = item.getString("sha256")
                val size = item.getLong("size")
                require(path.matches(Regex("packages/[A-Za-z0-9_./-]+\\.zip")) && path.split('/').none { it == ".." })
                require(hash.matches(Regex("[0-9a-f]{64}")) && size in 1..MAX_PACKAGE_BYTES)
                add(RroPackage(item.getString("id"), item.getString("version"), item.getInt("versionCode"), path, hash, size, item.getInt("minModuleVersion")))
            }
        }
        RroCatalog(root.getInt("repositoryVersion"), compatible)
    }

    suspend fun download(pkg: RroPackage): File = withContext(Dispatchers.IO) {
        require(pkg.path.matches(Regex("packages/[A-Za-z0-9_./-]+\\.zip")) && pkg.path.split('/').none { it == ".." })
        require(pkg.sha256.matches(Regex("[0-9a-f]{64}")) && pkg.size in 1..MAX_PACKAGE_BYTES)
        check(cacheDir.exists() || cacheDir.mkdirs())
        val destination = File(cacheDir, "${pkg.sha256}.zip")
        if (destination.isFile && destination.length() == pkg.size && verify(destination.readBytes(), pkg)) return@withContext destination
        val bytes = get(pkg.path, pkg.size.toInt())
        check(verify(bytes, pkg)) { "RRO package integrity check failed" }
        val temporary = File.createTempFile("rro-", ".tmp", cacheDir)
        try {
            temporary.writeBytes(bytes)
            check(temporary.renameTo(destination)) { "Cannot store RRO package" }
        } finally {
            temporary.delete()
        }
        destination
    }

    private fun get(path: String, limit: Int): ByteArray {
        val connection = URL(BASE_URL + path).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        connection.instanceFollowRedirects = false
        try {
            check(connection.responseCode == HttpURLConnection.HTTP_OK) { "RRO download failed: HTTP ${connection.responseCode}" }
            return connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val count = input.read(buffer)
                    if (count == -1) break
                    check(output.size().toLong() + count <= limit) { "RRO download exceeds size limit" }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val BASE_URL = "https://raw.githubusercontent.com/forumi0721/ZuiTweak-Xposed/rro/"
        const val MAX_PACKAGE_BYTES = 32L * 1024 * 1024
        internal fun verify(bytes: ByteArray, pkg: RroPackage): Boolean {
            if (bytes.size.toLong() != pkg.size) return false
            val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            return hash == pkg.sha256
        }
    }
}
