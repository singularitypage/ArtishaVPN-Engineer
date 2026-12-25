package com.artisha.engineer.ota

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.artisha.engineer.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.security.MessageDigest
import javax.net.ssl.SSLException

enum class OtaPhase { IDLE, CHECKING, UP_TO_DATE, AVAILABLE, DOWNLOADING, VERIFYING, READY_TO_INSTALL, INSTALLING, AWAITING_CONFIRMATION, INSTALLED, ERROR }

data class OtaState(
    val phase: OtaPhase = OtaPhase.IDLE,
    val manifest: OtaManifest? = null,
    val progress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val error: String? = null,
    val lastCheckedAt: Long = 0L,
) {
    val isUpdateAvailable: Boolean get() = manifest?.isNewerThan(BuildConfig.VERSION_CODE) == true
    val isBusy: Boolean get() = phase == OtaPhase.CHECKING || phase == OtaPhase.DOWNLOADING || phase == OtaPhase.VERIFYING || phase == OtaPhase.INSTALLING || phase == OtaPhase.AWAITING_CONFIRMATION
}

object OtaHashes {
    private val hex = "0123456789abcdef".toCharArray()
    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val out = CharArray(digest.size * 2)
        for (i in digest.indices) { val v = digest[i].toInt() and 0xFF; out[i * 2] = hex[v ushr 4]; out[i * 2 + 1] = hex[v and 0x0F] }
        return String(out)
    }
    fun sha256Hex(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input -> val buf = ByteArray(64 * 1024); while (true) { val n = input.read(buf); if (n < 0) break; md.update(buf, 0, n) } }
        val digest = md.digest(); val out = CharArray(digest.size * 2)
        for (i in digest.indices) { val v = digest[i].toInt() and 0xFF; out[i * 2] = hex[v ushr 4]; out[i * 2 + 1] = hex[v and 0x0F] }
        return String(out)
    }
    fun matches(file: File, expected: String): Boolean = sha256Hex(file).equals(expected.trim(), ignoreCase = true)
}

private class OtaException(message: String) : Exception(message)

/**
 * OTA updater for Artisha Continuum Engineer.
 *
 * Flow: latest.json (GitHub Releases) -> versionCode compare -> direct APK download from HTTPS ->
 * size/SHA-256/package/versionCode/signing-certificate verification -> Android package installer.
 * Silent install is never attempted: Android always asks the user to confirm and may require the
 * "install unknown apps" permission for this app.
 */
class AppUpdater private constructor(
    private val appContext: Context,
    private val currentVersionCode: Int = BuildConfig.VERSION_CODE,
    private val manifestUrl: String = BuildConfig.UPDATE_MANIFEST_URL,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(OtaState())
    val state: StateFlow<OtaState> = _state.asStateFlow()
    private val updatesDir = File(appContext.filesDir, "updates")
    private var checkJob: Job? = null
    private var downloadJob: Job? = null
    private var installJob: Job? = null
    private var pendingInstall = false
    private var autoInstallAfterDownload = false
    @Volatile private var autoCheckRequested = false

    fun autoCheckOnLaunch() {
        if (autoCheckRequested) return
        autoCheckRequested = true
        if (_state.value.phase == OtaPhase.IDLE) checkForUpdates()
    }

    fun checkForUpdates() {
        if (checkJob?.isActive == true || downloadJob?.isActive == true || installJob?.isActive == true) return
        val previous = _state.value
        if (previous.phase == OtaPhase.CHECKING || previous.phase == OtaPhase.DOWNLOADING || previous.phase == OtaPhase.VERIFYING || previous.phase == OtaPhase.READY_TO_INSTALL || previous.phase == OtaPhase.INSTALLING || previous.phase == OtaPhase.AWAITING_CONFIRMATION) return
        checkJob = scope.launch {
            _state.update { it.copy(phase = OtaPhase.CHECKING, error = null) }
            try {
                val manifest = fetchManifest()
                val now = System.currentTimeMillis()
                if (manifest.isNewerThan(currentVersionCode)) {
                    val file = apkFile(manifest)
                    val ready = file.isFile && isVerified(file, manifest)
                    cleanupOldDownloads(if (ready) file.name else null)
                    if (!ready && file.isFile) file.delete()
                    _state.value = OtaState(
                        phase = if (ready) OtaPhase.READY_TO_INSTALL else OtaPhase.AVAILABLE,
                        manifest = manifest, progress = if (ready) 1f else 0f,
                        downloadedBytes = if (ready) file.length() else 0L,
                        totalBytes = if (ready) file.length() else (manifest.apk.sizeBytes ?: 0L),
                        lastCheckedAt = now,
                    )
                } else {
                    cleanupOldDownloads(null)
                    _state.value = OtaState(phase = OtaPhase.UP_TO_DATE, manifest = manifest, lastCheckedAt = now)
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { _state.value = previous.copy(phase = OtaPhase.ERROR, error = userMessage(e)) }
        }
    }

    fun downloadUpdate(autoInstall: Boolean = false) {
        val snapshot = _state.value
        val manifest = snapshot.manifest ?: return
        if (!manifest.isNewerThan(currentVersionCode)) return
        if (snapshot.phase != OtaPhase.AVAILABLE && snapshot.phase != OtaPhase.ERROR) return
        if (downloadJob?.isActive == true) return
        autoInstallAfterDownload = autoInstall
        downloadJob = scope.launch {
            updatesDir.mkdirs()
            val target = apkFile(manifest)
            val part = File(updatesDir, target.name + ".part")
            cleanupOldDownloads(target.name)
            part.delete()
            _state.update { it.copy(phase = OtaPhase.DOWNLOADING, progress = 0f, downloadedBytes = 0L, totalBytes = manifest.apk.sizeBytes ?: 0L, error = null) }
            UpdateStatusService.start(appContext)
            try {
                val connection = openHttps(manifest.apk.url, "application/vnd.android.package-archive")
                try {
                    val headerTotal = connection.contentLengthLong.takeIf { it > 0L } ?: 0L
                    val total = maxOf(headerTotal, manifest.apk.sizeBytes ?: 0L)
                    _state.update { it.copy(totalBytes = total) }
                    var downloaded = 0L
                    var lastReport = 0L
                    connection.inputStream.use { input ->
                        FileOutputStream(part).use { output ->
                            val buffer = ByteArray(32 * 1024)
                            while (true) {
                                val read = input.read(buffer); if (read < 0) break
                                output.write(buffer, 0, read); downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastReport >= 120L) {
                                    lastReport = now
                                    val fraction = if (total > 0L) (downloaded.toFloat() / total).coerceIn(0f, 0.995f) else 0f
                                    _state.update { it.copy(progress = fraction, downloadedBytes = downloaded, totalBytes = total) }
                                }
                            }
                        }
                    }
                    _state.update { it.copy(phase = OtaPhase.VERIFYING, progress = 1f) }
                    if (manifest.apk.sizeBytes != null && part.length() != manifest.apk.sizeBytes) throw OtaException("Размер скачанного APK не совпадает с манифестом — файл удалён")
                    if (!OtaHashes.matches(part, manifest.apk.sha256)) throw OtaException("Контрольная сумма APK не совпала — файл удалён")
                    validateApk(part, manifest.versionCode)
                    if (target.exists() && !target.delete()) throw OtaException("Не удалось заменить предыдущую загрузку")
                    if (!part.renameTo(target)) { part.copyTo(target, overwrite = true); part.delete() }
                    _state.update { it.copy(phase = OtaPhase.READY_TO_INSTALL, progress = 1f, downloadedBytes = target.length(), totalBytes = target.length(), error = null) }
                    if (autoInstallAfterDownload) { autoInstallAfterDownload = false; installUpdate(appContext) }
                } finally { connection.disconnect() }
            } catch (e: CancellationException) { part.delete(); throw e }
            catch (e: Exception) { part.delete(); _state.update { it.copy(phase = OtaPhase.ERROR, progress = 0f, downloadedBytes = 0L, error = userMessage(e)) } }
        }
    }

    fun installUpdate(context: Context): Boolean {
        val snapshot = _state.value
        if (snapshot.phase != OtaPhase.READY_TO_INSTALL) return false
        val manifest = snapshot.manifest ?: return false
        val file = apkFile(manifest)
        if (!file.isFile) { _state.update { it.copy(phase = OtaPhase.ERROR, error = "Загрузка обновления не найдена — начните обновление заново") }; return false }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            pendingInstall = true
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + context.packageName))
            if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try { context.startActivity(intent) } catch (_: Exception) { pendingInstall = false; _state.update { it.copy(phase = OtaPhase.ERROR, error = "Не удалось открыть разрешение на установку") } }
            return false
        }
        pendingInstall = false
        return startInstallerSession(file, manifest)
    }

    /** Called from MainActivity.onResume: after the user enables install permission we continue with PackageInstaller. */
    fun onHostResumed(activity: Activity) {
        if (!pendingInstall) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !activity.packageManager.canRequestPackageInstalls()) return
        pendingInstall = false
        val snapshot = _state.value
        val manifest = snapshot.manifest ?: return
        if (snapshot.phase != OtaPhase.READY_TO_INSTALL) return
        val file = apkFile(manifest)
        if (!file.isFile) { _state.update { it.copy(phase = OtaPhase.ERROR, error = "Загрузка обновления не найдена — начните обновление заново") }; return }
        startInstallerSession(file, manifest)
    }

    /**
     * Hands the verified bytes to Android's PackageInstaller session. The user sees only the normal
     * system "Update app" confirmation (like Discord), not a file picker or a file path. The private
     * download is deleted as soon as the session owns the bytes.
     */
    private fun startInstallerSession(file: File, manifest: OtaManifest): Boolean {
        if (installJob?.isActive == true) return false
        _state.update { it.copy(phase = OtaPhase.INSTALLING, error = null) }
        UpdateStatusService.start(appContext)
        installJob = scope.launch {
            val installer = appContext.packageManager.packageInstaller
            var sessionId = -1
            try {
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                    setAppPackageName(appContext.packageName)
                    setSize(file.length())
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
                sessionId = installer.createSession(params)
                installer.openSession(sessionId).use { session ->
                    session.openWrite("base.apk", 0, file.length()).use { output ->
                        file.inputStream().use { input -> input.copyTo(output, 64 * 1024) }
                        session.fsync(output)
                    }
                    val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE else PendingIntent.FLAG_UPDATE_CURRENT
                    val statusIntent = Intent(appContext, UpdateInstallReceiver::class.java).setAction(UpdateInstallReceiver.ACTION_INSTALL_STATUS)
                    val sender = PendingIntent.getBroadcast(appContext, sessionId, statusIntent, flags).intentSender
                    session.commit(sender)
                }
                file.delete()
            } catch (e: Exception) {
                if (sessionId >= 0) try { installer.abandonSession(sessionId) } catch (_: Exception) {}
                _state.update { it.copy(phase = OtaPhase.ERROR, error = "Не удалось запустить установку: " + (e.message ?: "PackageInstaller")) }
            }
        }
        return true
    }

    /** Called by UpdateInstallReceiver after PackageInstaller returns a session status. */
    fun handleInstallerStatus(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java) else intent.getParcelableExtra(Intent.EXTRA_INTENT)
                if (confirm != null) {
                    _state.update { it.copy(phase = OtaPhase.AWAITING_CONFIRMATION, error = null) }
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    try { context.startActivity(confirm) } catch (e: Exception) { _state.update { it.copy(phase = OtaPhase.ERROR, error = "Не удалось открыть системное подтверждение установки") } }
                } else _state.update { it.copy(phase = OtaPhase.ERROR, error = "Система не вернула окно подтверждения установки") }
            }
            PackageInstaller.STATUS_SUCCESS -> _state.update { it.copy(phase = OtaPhase.INSTALLED, progress = 1f, error = null) }
            else -> {
                val reason = message.ifBlank { "код $status" }
                _state.update { it.copy(phase = OtaPhase.ERROR, error = "Установка не завершена: " + reason) }
            }
        }
    }

    private fun fetchManifest(): OtaManifest = OtaManifestParser.parse(fetchText(manifestUrl, 64 * 1024))

    private fun fetchText(url: String, limitChars: Int): String {
        val connection = openHttps(url, "application/json"); try {
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val builder = StringBuilder(); val buffer = CharArray(4096)
                while (true) { val read = reader.read(buffer); if (read < 0) break; builder.append(buffer, 0, read); if (builder.length > limitChars) throw OtaException("Ответ сервера обновлений слишком большой") }
                return builder.toString()
            }
        } finally { connection.disconnect() }
    }

    private fun openHttps(urlString: String, accept: String): HttpURLConnection {
        var current = URL(urlString); var redirects = 0
        while (true) {
            if (current.protocol != "https") throw OtaException("Обновления загружаются только по HTTPS")
            val connection = current.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"; connection.connectTimeout = 15000; connection.readTimeout = 30000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept", accept); connection.setRequestProperty("Cache-Control", "no-cache")
            connection.setRequestProperty("User-Agent", "ArtishaContinuumEngineer/" + BuildConfig.VERSION_NAME + " (Android " + Build.VERSION.SDK_INT + ")")
            val code = connection.responseCode
            if (code in 300..399) {
                val location = connection.getHeaderField("Location"); connection.disconnect()
                if (location.isNullOrBlank() || ++redirects > 7) throw OtaException("Сервер обновлений вернул некорректный редирект")
                current = URL(current, location); continue
            }
            if (code != HttpURLConnection.HTTP_OK) { connection.disconnect(); throw OtaException(when (code) { 404 -> "Обновления ещё не опубликованы (404)"; 403 -> "Доступ к обновлениям ограничен сервером (403)"; else -> "Сервер обновлений вернул ошибку " + code }) }
            return connection
        }
    }

    private fun apkFile(manifest: OtaManifest): File = File(updatesDir, "ArtishaContinuum-Engineer-update-" + manifest.versionCode + ".apk")

    private fun cleanupOldDownloads(keepName: String?) {
        val files = updatesDir.listFiles() ?: return
        for (file in files) if (file.name != keepName && (file.name.endsWith(".apk") || file.name.endsWith(".apk.part"))) file.delete()
    }

    private fun isVerified(file: File, manifest: OtaManifest): Boolean {
        if (manifest.apk.sizeBytes != null && file.length() != manifest.apk.sizeBytes) return false
        if (!OtaHashes.matches(file, manifest.apk.sha256)) return false
        return try { validateApk(file, manifest.versionCode); true } catch (_: Exception) { false }
    }

    private fun validateApk(file: File, expectedVersionCode: Int) {
        val pm = appContext.packageManager; val flags = certificateFlags()
        val archive = pm.getPackageArchiveInfo(file.absolutePath, flags) ?: throw OtaException("Скачанный файл не является корректным APK")
        if (archive.packageName != appContext.packageName) throw OtaException("Скачанный APK принадлежит другому приложению")
        val archiveCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) archive.longVersionCode else { @Suppress("DEPRECATION") archive.versionCode.toLong() }
        if (archiveCode != expectedVersionCode.toLong()) throw OtaException("Версия скачанного APK не совпадает с манифестом")
        val current = pm.getPackageInfo(appContext.packageName, flags)
        val currentSigners = certificateDigests(current); val newSigners = certificateDigests(archive)
        if (currentSigners.isEmpty() || newSigners.isEmpty() || currentSigners.none { it in newSigners }) throw OtaException("Подпись скачанного APK не совпадает с установленным приложением")
    }

    private fun certificateFlags(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES else { @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES }

    private fun certificateDigests(info: PackageInfo): Set<String> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signing = info.signingInfo ?: return emptySet()
            val signatures = signing.apkContentsSigners.takeIf { it.isNotEmpty() } ?: signing.signingCertificateHistory ?: emptyArray()
            return signatures.mapNotNull { runCatching { OtaHashes.sha256Hex(it.toByteArray()) }.getOrNull() }.toSet()
        }
        @Suppress("DEPRECATION") val signatures = info.signatures ?: return emptySet()
        return signatures.mapNotNull { runCatching { OtaHashes.sha256Hex(it.toByteArray()) }.getOrNull() }.toSet()
    }

    private fun userMessage(e: Exception): String {
        val raw = e.message?.trim().orEmpty()
        return when (e) {
            is OtaFormatException, is OtaException -> raw.ifEmpty { "Некорректные данные обновления" }
            is UnknownHostException, is ConnectException -> "Нет связи с сервером обновлений. Проверьте интернет и повторите."
            is SocketTimeoutException -> "Сервер обновлений не отвечает. Попробуйте позже."
            is SSLException -> "Не удалось установить защищённое соединение с сервером обновлений."
            else -> raw.ifEmpty { "Не удалось проверить обновления. Попробуйте позже." }
        }
    }

    companion object {
        @Volatile private var instance: AppUpdater? = null
        fun get(context: Context): AppUpdater = instance ?: synchronized(this) { instance ?: AppUpdater(context.applicationContext).also { instance = it } }
        internal fun forTest(context: Context, currentVersionCode: Int, manifestUrl: String = BuildConfig.UPDATE_MANIFEST_URL): AppUpdater = AppUpdater(context.applicationContext, currentVersionCode, manifestUrl)
    }
}
