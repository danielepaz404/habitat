package app.phonehome.apps

import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AppEntry(
    val label: String,
    val component: ComponentName,
    val user: UserHandle,
    val category: Int,
    val icon: ImageBitmap,
    /** Preinstalled system apps cannot be uninstalled, only disabled in system settings. */
    val system: Boolean = false,
) {
    val packageName get() = component.packageName
    val key get() = component.flattenToString() + "#" + user.hashCode()
    // Accents are dropped first, so "Época" files under E (29 Nov 2026, for Portuguese names).
    val letter: Char get() = java.text.Normalizer.normalize(label.trim().take(1), java.text.Normalizer.Form.NFD)
        .firstOrNull()?.uppercaseChar()?.takeIf { it in 'A'..'Z' } ?: '#'
}

/**
 * The folder names are the ASSUMED ones from the spec. He moves apps between folders by
 * holding and dragging (HomeModel.folderOf); an app he has not placed falls into a folder
 * by the category it declares to Android. Every app is reachable from the letter row.
 */
object Folders {
    val names = listOf("Work", "Talk", "Money", "Media", "Go", "Photos", "Tools", "Health", "Shop", "Games", "Home")

    fun folderFor(category: Int): String? = when (category) {
        ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Work"
        ApplicationInfo.CATEGORY_SOCIAL -> "Talk"
        ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_NEWS -> "Media"
        ApplicationInfo.CATEGORY_MAPS -> "Go"
        ApplicationInfo.CATEGORY_IMAGE -> "Photos"
        ApplicationInfo.CATEGORY_ACCESSIBILITY -> "Tools"
        ApplicationInfo.CATEGORY_GAME -> "Games"
        else -> null
    }
}

/** Installed launchable apps for every profile, kept fresh through LauncherApps callbacks. */
class AppsRepository(private val context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps.asStateFlow()
    private val iconPx = (48 * context.resources.displayMetrics.density).toInt()

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String?, user: UserHandle?) = reload()
        override fun onPackageAdded(packageName: String?, user: UserHandle?) = reload()
        override fun onPackageChanged(packageName: String?, user: UserHandle?) = reload()
        override fun onPackagesAvailable(p: Array<out String>?, user: UserHandle?, replacing: Boolean) = reload()
        override fun onPackagesUnavailable(p: Array<out String>?, user: UserHandle?, replacing: Boolean) = reload()
    }

    init {
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        reload()
    }

    fun reload() {
        io.launch {
            val own = context.packageName
            val list = userManager.userProfiles.flatMap { user ->
                launcherApps.getActivityList(null, user).mapNotNull { info ->
                    if (info.componentName.packageName == own) return@mapNotNull null
                    AppEntry(
                        label = info.label.toString(),
                        component = info.componentName,
                        user = user,
                        category = info.applicationInfo.category,
                        icon = info.getBadgedIcon(0).toBitmap(iconPx).asImageBitmap(),
                        system = info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0 &&
                            info.applicationInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP == 0,
                    )
                }
            }.sortedBy { it.label.lowercase() }
            _apps.value = list
        }
    }

    /** Hands over to Android's own uninstall confirmation. */
    fun uninstall(app: AppEntry) {
        runCatching {
            context.startActivity(
                android.content.Intent(android.content.Intent.ACTION_DELETE, android.net.Uri.fromParts("package", app.packageName, null))
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun launch(app: AppEntry) {
        runCatching { launcherApps.startMainActivity(app.component, app.user, null, null) }
    }

    private fun Drawable.toBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        setBounds(0, 0, size, size)
        draw(canvas)
        return bmp
    }
}
