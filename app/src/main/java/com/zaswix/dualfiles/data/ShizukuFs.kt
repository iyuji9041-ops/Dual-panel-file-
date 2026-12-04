package com.zaswix.dualfiles.data

import android.content.ComponentName
import android.content.Context
import android.content.IBinder
import android.content.ServiceConnection
import android.content.pm.PackageManager
import com.zaswix.dualfiles.BuildConfig
import com.zaswix.dualfiles.shizuku.IPrivilegedFs
import com.zaswix.dualfiles.shizuku.PrivilegedFsService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku

/**
 * Optional bridge to Shizuku. When Shizuku is running and the user granted permission, a small
 * "user service" is started in the shell process. FileRepository then uses it ONLY for
 * <storage>/Android/data and Android/obb. If Shizuku is missing, everything behaves as before.
 */
object ShizukuFs {

    enum class State { NOT_INSTALLED, NOT_RUNNING, NEEDS_PERMISSION, CONNECTING, READY }

    private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    private const val PERMISSION_REQUEST_CODE = 4711

    private val _state = MutableStateFlow(State.NOT_INSTALLED)
    val state: StateFlow<State> = _state.asStateFlow()

    @Volatile
    private var service: IPrivilegedFs? = null
    private var appContext: Context? = null
    private var initialised = false
    private var bindRequested = false

    val isReady: Boolean get() = service?.asBinder()?.isBinderAlive == true

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(appContext!!.packageName, PrivilegedFsService::class.java.name)
        )
            .daemon(false) // the shell process ends together with our app, nothing is left running
            .processNameSuffix("fs")
            .debuggable(BuildConfig.DEBUG)
            .version(1)
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            service = if (binder != null && binder.pingBinder()) IPrivilegedFs.Stub.asInterface(binder) else null
            refreshState()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            bindRequested = false
            refreshState()
        }
    }

    private val binderReceived = Shizuku.OnBinderReceivedListener { refreshState() }
    private val binderDead = Shizuku.OnBinderDeadListener {
        service = null
        bindRequested = false
        refreshState()
    }
    private val permissionResult =
        Shizuku.OnRequestPermissionResultListener { requestCode, _ ->
            if (requestCode == PERMISSION_REQUEST_CODE) refreshState()
        }

    /** Call once (Application / ViewModel init). Never asks for permission by itself. */
    @Synchronized
    fun init(context: Context) {
        if (initialised) return
        initialised = true
        appContext = context.applicationContext
        Shizuku.addBinderReceivedListener(binderReceived)
        Shizuku.addBinderDeadListener(binderDead)
        Shizuku.addRequestPermissionResultListener(permissionResult)
        refreshState()
    }

    /** User tapped "Enable with Shizuku". Asks for permission, then connects the service. */
    fun requestAccess() {
        val ctx = appContext ?: return
        if (!isInstalled(ctx) || !Shizuku.pingBinder()) {
            refreshState()
            return
        }
        if (permissionGranted()) {
            bindIfNeeded()
        } else if (!Shizuku.shouldShowRequestPermissionRationale()) {
            Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
        }
        refreshState()
    }

    private fun refreshState() {
        val ctx = appContext ?: return
        val newState = when {
            !isInstalled(ctx) -> State.NOT_INSTALLED
            !Shizuku.pingBinder() -> State.NOT_RUNNING
            !permissionGranted() -> State.NEEDS_PERMISSION
            isReady -> State.READY
            else -> {
                bindIfNeeded()
                State.CONNECTING
            }
        }
        _state.value = newState
    }

    private fun bindIfNeeded() {
        if (bindRequested || isReady) return
        bindRequested = true
        runCatching { Shizuku.bindUserService(userServiceArgs, connection) }
            .onFailure { bindRequested = false }
    }

    private fun permissionGranted(): Boolean =
        runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }.getOrDefault(false)

    private fun isInstalled(context: Context): Boolean =
        runCatching { context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0) }.isSuccess

    // ---------------------------------------------------------------- repository-facing API

    /** True for <storage>/Android/data|obb (internal or SD card), where scoped storage blocks the app. */
    fun isRestrictedPath(path: String): Boolean = RESTRICTED_REGEX.containsMatchIn(path)

    class Entry(val isDirectory: Boolean, val size: Long, val lastModified: Long, val name: String)

    /** Null = listing failed. Names with control separators are skipped by the service. */
    fun list(path: String): List<Entry>? {
        val raw = service?.list(path) ?: return null
        if (raw.isEmpty()) return emptyList()
        return raw.split('\u001E').mapNotNull { rec ->
            val f = rec.split('\u001F')
            if (f.size < 4) null
            else Entry(
                isDirectory = f[0] == "D",
                size = f[1].toLongOrNull() ?: 0L,
                lastModified = f[2].toLongOrNull() ?: 0L,
                name = f.drop(3).joinToString("\u001F")
            )
        }
    }

    fun exists(path: String): Boolean = service?.exists(path) == true
    fun sizeOf(path: String): Long = service?.sizeOf(path) ?: -1L

    fun copy(src: String, dst: String): Int = service?.copy(src, dst) ?: CODE_UNAVAILABLE
    fun move(src: String, dst: String): Int = service?.move(src, dst) ?: CODE_UNAVAILABLE
    fun delete(path: String): Int = service?.delete(path) ?: CODE_UNAVAILABLE
    fun mkdirs(path: String): Int = service?.mkdirs(path) ?: CODE_UNAVAILABLE
    fun rename(path: String, newName: String): Int = service?.rename(path, newName) ?: CODE_UNAVAILABLE

    const val CODE_OK = 0
    const val CODE_UNAVAILABLE = -1

    fun describe(code: Int): String = when (code) {
        0 -> "OK"
        1 -> "Path not allowed"
        2 -> "Not found"
        3 -> "Destination already exists"
        4 -> "I/O error"
        5 -> "Verification failed, nothing was removed"
        6 -> "Copied, but the source could not be fully removed"
        else -> "Shizuku is not connected"
    }

    private val RESTRICTED_REGEX = Regex("(^|/)Android/(data|obb)(/|$)")
}
