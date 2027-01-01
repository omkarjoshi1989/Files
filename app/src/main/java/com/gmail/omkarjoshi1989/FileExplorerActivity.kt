package com.gmail.omkarjoshi1989

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.ActivityNotFoundException
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Process
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gmail.omkarjoshi1989.model.CollectionType
import com.gmail.omkarjoshi1989.model.SmbConnectionConfig
import com.gmail.omkarjoshi1989.ui.screens.ApplicationsScreen
import com.gmail.omkarjoshi1989.ui.screens.BackgroundOperationsScreen
import com.gmail.omkarjoshi1989.ui.screens.FavoritesScreen
import com.gmail.omkarjoshi1989.ui.screens.FileExplorerScreen
import com.gmail.omkarjoshi1989.ui.screens.GlobalSearchScreen
import com.gmail.omkarjoshi1989.ui.screens.PinLockScreen
import com.gmail.omkarjoshi1989.ui.screens.RecycleBinScreen
import com.gmail.omkarjoshi1989.ui.screens.SettingsScreen
import com.gmail.omkarjoshi1989.ui.screens.SmbConnectionDialog
import com.gmail.omkarjoshi1989.ui.screens.SmbFileExplorerScreen
import com.gmail.omkarjoshi1989.ui.screens.ZipViewerScreen
import com.gmail.omkarjoshi1989.ui.theme.FilesTheme
import com.gmail.omkarjoshi1989.util.FileUtils
import com.gmail.omkarjoshi1989.util.MusicResumeManager
import com.gmail.omkarjoshi1989.util.SettingsManager
import com.gmail.omkarjoshi1989.util.SmbConnectionsManager
import com.gmail.omkarjoshi1989.util.ThemeMode
import androidx.core.content.ContextCompat
import com.gmail.omkarjoshi1989.service.MusicPlaybackService
import com.gmail.omkarjoshi1989.viewmodel.FileExplorerViewModel
import com.gmail.omkarjoshi1989.viewmodel.ZipViewModel
import com.gmail.timerapp.TimerNotificationService

enum class Screen {
    FILE_EXPLORER, FAVORITES, APPLICATIONS, SETTINGS, ZIP_VIEWER, RECYCLE_BIN, COLLECTION, GLOBAL_SEARCH, SMB_BROWSER, BACKGROUND_OPERATIONS
}

class FileExplorerActivity : ComponentActivity() {

    companion object {
        const val EXTRA_OPEN_BACKGROUND_OPERATIONS = "extra_open_background_operations"
        /** Absolute folder path to navigate to as soon as the FILE_EXPLORER screen appears. */
        const val EXTRA_NAVIGATE_TO_FOLDER = "extra_navigate_to_folder"
    }

    /** One-shot folder path pulled from the launching intent — consumed by a LaunchedEffect. */
    private var pendingNavigatePath by mutableStateOf<String?>(null)

    private var hasStoragePermission by mutableStateOf(false)
    private var isAuthenticated by mutableStateOf(false)
    private var masterPasswordEnabled by mutableStateOf(true)
    private var currentScreen by mutableStateOf(Screen.FILE_EXPLORER)
    private var currentCollection by mutableStateOf<CollectionType?>(null)
    private var themeMode by mutableStateOf(ThemeMode.SYSTEM)
    private var zipFileToView by mutableStateOf<java.io.File?>(null)
    private var smbConnectionToBrowse by mutableStateOf<SmbConnectionConfig?>(null)
    private var showSmbDialogGlobal by mutableStateOf(false)
    private var editingSmbConnectionGlobal by mutableStateOf<SmbConnectionConfig?>(null)

    /** Timestamp of the last back-press when at the explorer root (for double-back-to-exit). */
    private var lastBackPressTime = 0L

    /**
     * Guards the one-shot auto-launch of [MusicPlayerActivity] when the app is
     * opened while music from this app is already playing.  Set to true the first
     * time the FILE_EXPLORER screen is composed so the check never fires again for
     * the lifetime of this activity instance.
     */
    private var hasAutoLaunchedMusicPlayer = false

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "theme_mode") themeMode = SettingsManager.getThemeMode(this)
    }

    private val manageStorageLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        checkPermission()
    }

    private val legacyPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        hasStoragePermission = permissions.values.all { it }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            TimerNotificationService.start(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleNavigationIntent(intent)
        enableEdgeToEdge()
        checkPermission()
        startTimerNotificationIfPermitted()
        masterPasswordEnabled = SettingsManager.isMasterPasswordEnabled(this)
        themeMode = SettingsManager.getThemeMode(this)
        if (!masterPasswordEnabled) {
            isAuthenticated = true
        }
        getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            .registerOnSharedPreferenceChangeListener(prefsListener)

        setContent {
            val isDark = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT  -> false
                ThemeMode.DARK   -> true
            }
            FilesTheme(darkTheme = isDark) {
                if (!isAuthenticated) {
                    BackHandler { finish() }
                    PinLockScreen(
                        onPinCorrect = { isAuthenticated = true }
                    )
                } else if (hasStoragePermission) {
                    // Hoist the main file-explorer view-model above the `when` block so that
                    // other screens (e.g. GlobalSearchScreen) can navigate into a folder.
                    val fileViewModel: FileExplorerViewModel = viewModel()

                    // If launched with EXTRA_NAVIGATE_TO_FOLDER, jump the file explorer
                    // to that folder as soon as the view-model exists.
                    LaunchedEffect(pendingNavigatePath) {
                        pendingNavigatePath?.let { path ->
                            fileViewModel.navigateTo(path)
                            pendingNavigatePath = null
                        }
                    }
                    when (currentScreen) {
                        Screen.FILE_EXPLORER -> {

                            // Auto-launch music player once if music from this app is already
                            // playing when the file explorer first becomes visible (e.g. user
                            // opens the app while music is playing in the background).
                            // Fires only once per activity instance because hasAutoLaunchedMusicPlayer
                            // is an activity-level flag (not Compose state), so it survives
                            // screen navigations within the same task.
                            LaunchedEffect(Unit) {
                                if (!hasAutoLaunchedMusicPlayer) {
                                    hasAutoLaunchedMusicPlayer = true
                                    if (MusicPlaybackService.isCurrentlyPlaying) {
                                        val filePath = MusicResumeManager.getLastFilePath(this@FileExplorerActivity)
                                        val folderPath = MusicResumeManager.getLastFolderPath(this@FileExplorerActivity)
                                        if (filePath != null && folderPath != null) {
                                            val musicIntent = Intent(
                                                this@FileExplorerActivity,
                                                MusicPlayerActivity::class.java
                                            ).apply {
                                                putExtra(MusicPlayerActivity.EXTRA_FILE_PATH, filePath)
                                                putExtra(MusicPlayerActivity.EXTRA_FOLDER_PATH, folderPath)
                                            }
                                            startActivity(musicIntent)
                                        }
                                    }
                                }
                            }

                            BackHandler {
                                val state = fileViewModel.uiState.value
                                when {
                                    state.isSearchActive -> fileViewModel.toggleSearch()
                                    !fileViewModel.navigateUp() -> handleExitBackPress()
                                }
                            }
                            FileExplorerScreen(
                                viewModel = fileViewModel,
                                onOpenFile = { file -> openFile(file, null) },
                                onNavigateBack = {
                                    if (!fileViewModel.navigateUp()) {
                                        handleExitBackPress()
                                    }
                                },
                                onNavigateToFavorites = { currentScreen = Screen.FAVORITES },
                                onNavigateToGallery = { openGallery() },
                                onNavigateToApplications = { currentScreen = Screen.APPLICATIONS },
                                onNavigateToSettings = { currentScreen = Screen.SETTINGS },
                                onNavigateToRecycleBin = { currentScreen = Screen.RECYCLE_BIN },
                                onNavigateToBackgroundOperations = { currentScreen = Screen.BACKGROUND_OPERATIONS },
                                onNavigateToCollection = { type ->
                                    currentCollection = type
                                    currentScreen = Screen.COLLECTION
                                },
                                onNavigateToInternalStorage = null,
                                onNavigateToGlobalSearch = { currentScreen = Screen.GLOBAL_SEARCH },
                                onNavigateToSmbConnection = { connection ->
                                    smbConnectionToBrowse = connection
                                    currentScreen = Screen.SMB_BROWSER
                                },
                                onShowToast = { msg -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() }
                            )
                        }
                        Screen.COLLECTION -> {
                            val cType = currentCollection ?: CollectionType.MUSIC
                            val collectionViewModel: FileExplorerViewModel = viewModel(key = "collection_${cType.name}")
                            val internalStorageRoot = Environment.getExternalStorageDirectory().absolutePath
                            LaunchedEffect(cType) {
                                collectionViewModel.navigateTo(internalStorageRoot)
                            }
                            BackHandler {
                                val state = collectionViewModel.uiState.value
                                when {
                                    state.isSearchActive -> collectionViewModel.toggleSearch()
                                    !collectionViewModel.navigateUp() -> currentScreen = Screen.FILE_EXPLORER
                                }
                            }
                            FileExplorerScreen(
                                viewModel = collectionViewModel,
                                collectionFilter = cType,
                                collectionTitle = cType.displayName,
                                onOpenFile = { file -> openFile(file, cType) },
                                onNavigateBack = {
                                    if (!collectionViewModel.navigateUp()) {
                                        currentScreen = Screen.FILE_EXPLORER
                                    }
                                },
                                onNavigateToFavorites = { currentScreen = Screen.FAVORITES },
                                onNavigateToGallery = { openGallery() },
                                onNavigateToApplications = { currentScreen = Screen.APPLICATIONS },
                                onNavigateToSettings = { currentScreen = Screen.SETTINGS },
                                onNavigateToRecycleBin = { currentScreen = Screen.RECYCLE_BIN },
                                onNavigateToBackgroundOperations = { currentScreen = Screen.BACKGROUND_OPERATIONS },
                                onNavigateToCollection = { type ->
                                    currentCollection = type
                                    // Stay on COLLECTION screen, LaunchedEffect will reset path
                                },
                                onNavigateToInternalStorage = { currentScreen = Screen.FILE_EXPLORER },
                                onNavigateToGlobalSearch = { currentScreen = Screen.GLOBAL_SEARCH },
                                onNavigateToSmbConnection = { connection ->
                                    smbConnectionToBrowse = connection
                                    currentScreen = Screen.SMB_BROWSER
                                },
                                onShowToast = { msg -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() }
                            )
                        }
                        Screen.FAVORITES -> {
                            BackHandler { currentScreen = Screen.FILE_EXPLORER }
                            FavoritesScreen(
                                onOpenFile = { file -> openFile(file) },
                                onOpenFolder = { folder ->
                                    fileViewModel.navigateTo(folder.absolutePath)
                                    currentScreen = Screen.FILE_EXPLORER
                                },
                                onNavigateBack = { currentScreen = Screen.FILE_EXPLORER }
                            )
                        }
                        Screen.APPLICATIONS -> {
                            BackHandler { currentScreen = Screen.FILE_EXPLORER }
                            ApplicationsScreen(
                                onNavigateBack = { currentScreen = Screen.FILE_EXPLORER }
                            )
                        }
                        Screen.SETTINGS -> {
                            BackHandler { currentScreen = Screen.FILE_EXPLORER }
                            SettingsScreen(
                                onNavigateBack = {
                                    masterPasswordEnabled = SettingsManager.isMasterPasswordEnabled(this@FileExplorerActivity)
                                    currentScreen = Screen.FILE_EXPLORER
                                }
                            )
                        }
                        Screen.ZIP_VIEWER -> {
                            val zipViewModel: ZipViewModel = viewModel()
                            zipFileToView?.let { zipViewModel.loadZipFile(it) }
                            BackHandler {
                                if (!zipViewModel.navigateUp()) {
                                    currentScreen = Screen.FILE_EXPLORER
                                }
                            }
                            ZipViewerScreen(
                                viewModel = zipViewModel,
                                onNavigateBack = {
                                    if (!zipViewModel.navigateUp()) {
                                        currentScreen = Screen.FILE_EXPLORER
                                    }
                                }
                            )
                        }
                        Screen.RECYCLE_BIN -> {
                            BackHandler { currentScreen = Screen.FILE_EXPLORER }
                            RecycleBinScreen(
                                onNavigateBack = { currentScreen = Screen.FILE_EXPLORER }
                            )
                        }
                        Screen.GLOBAL_SEARCH -> {
                            BackHandler { currentScreen = Screen.FILE_EXPLORER }
                            GlobalSearchScreen(
                                viewModel = fileViewModel,
                                onOpenFile = { file -> openFile(file) },
                                onOpenFolder = { folder ->
                                    fileViewModel.navigateTo(folder.absolutePath)
                                    currentScreen = Screen.FILE_EXPLORER
                                },
                                onNavigateBack = { currentScreen = Screen.FILE_EXPLORER }
                            )
                        }
                        Screen.SMB_BROWSER -> {
                            val connection = smbConnectionToBrowse
                            if (connection == null) {
                                currentScreen = Screen.FILE_EXPLORER
                            } else {
                                SmbFileExplorerScreen(
                                    connection = connection,
                                    onNavigateBack = { currentScreen = Screen.FILE_EXPLORER },
                                    onOpenFile = { file -> openFile(file, null) },
                                    onNavigateToFavorites = { currentScreen = Screen.FAVORITES },
                                    onNavigateToGallery = { openGallery() },
                                    onNavigateToApplications = { currentScreen = Screen.APPLICATIONS },
                                    onNavigateToSettings = { currentScreen = Screen.SETTINGS },
                                    onNavigateToRecycleBin = { currentScreen = Screen.RECYCLE_BIN },
                                    onNavigateToBackgroundOperations = { currentScreen = Screen.BACKGROUND_OPERATIONS },
                                    onNavigateToCollection = { type ->
                                        currentCollection = type
                                        currentScreen = Screen.COLLECTION
                                    },
                                    onNavigateToSmbConnection = { conn ->
                                        smbConnectionToBrowse = conn
                                    },
                                    onAddSmbConnection = {
                                        editingSmbConnectionGlobal = null
                                        showSmbDialogGlobal = true
                                    },
                                    onEditSmbConnection = { conn ->
                                        editingSmbConnectionGlobal = conn
                                        showSmbDialogGlobal = true
                                    },
                                    onShowToast = { msg ->
                                        Toast.makeText(this@FileExplorerActivity, msg, Toast.LENGTH_SHORT).show()
                                    }
                                )

                                if (showSmbDialogGlobal) {
                                    SmbConnectionDialog(
                                        initialValue = editingSmbConnectionGlobal,
                                        onDismiss = {
                                            showSmbDialogGlobal = false
                                            editingSmbConnectionGlobal = null
                                        },
                                        onSave = { config ->
                                            SmbConnectionsManager.saveConnection(this@FileExplorerActivity, config)
                                            showSmbDialogGlobal = false
                                            editingSmbConnectionGlobal = null
                                        },
                                        onDelete = { config ->
                                            SmbConnectionsManager.deleteConnection(this@FileExplorerActivity, config.id)
                                            showSmbDialogGlobal = false
                                            editingSmbConnectionGlobal = null
                                        }
                                    )
                                }
                            }
                        }
                        Screen.BACKGROUND_OPERATIONS -> {
                            BackHandler { currentScreen = Screen.FILE_EXPLORER }
                            BackgroundOperationsScreen(
                                onNavigateBack = { currentScreen = Screen.FILE_EXPLORER }
                            )
                        }
                    }
                } else {
                    PermissionScreen(
                        onRequestPermission = { requestStoragePermission() }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNavigationIntent(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            .unregisterOnSharedPreferenceChangeListener(prefsListener)
    }


    override fun onResume() {
        super.onResume()
        checkPermission()
    }

    private fun startTimerNotificationIfPermitted() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            TimerNotificationService.start(this)
        } else {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun checkPermission() {
        hasStoragePermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    private fun handleNavigationIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_BACKGROUND_OPERATIONS, false) == true) {
            currentScreen = Screen.BACKGROUND_OPERATIONS
        }
        intent?.getStringExtra(EXTRA_NAVIGATE_TO_FOLDER)?.let { path ->
            pendingNavigatePath = path
            currentScreen = Screen.FILE_EXPLORER
        }
    }

    private fun requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val appPackage = applicationContext.packageName
            val packagesForUid = packageManager.getPackagesForUid(Process.myUid()).orEmpty()
            val packageBelongsToUid = packagesForUid.contains(appPackage)

            val packageSpecificIntent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.fromParts("package", appPackage, null)
            }
            val fallbackIntent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)

            val intentToLaunch = when {
                packageBelongsToUid && packageSpecificIntent.resolveActivity(packageManager) != null -> packageSpecificIntent
                fallbackIntent.resolveActivity(packageManager) != null -> fallbackIntent
                else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", appPackage, null)
                }
            }

            try {
                manageStorageLauncher.launch(intentToLaunch)
            } catch (_: SecurityException) {
                manageStorageLauncher.launch(fallbackIntent)
            } catch (_: ActivityNotFoundException) {
                manageStorageLauncher.launch(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", appPackage, null)
                    }
                )
            }
        } else {
            legacyPermissionLauncher.launch(
                arrayOf(
                    android.Manifest.permission.READ_EXTERNAL_STORAGE,
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE
                )
            )
        }
    }

    private fun openFile(file: java.io.File, collectionType: CollectionType? = null) {
        val isSmbTempFile = file.absolutePath.startsWith(cacheDir.absolutePath) &&
            (file.name.startsWith("smb_open_") || file.name.startsWith("smb_stream_"))

        if (FileUtils.isZipFile(file)) {
            zipFileToView = file
            currentScreen = Screen.ZIP_VIEWER
        } else if (FileUtils.isPdfFile(file)) {
            // Open single PDF in the built-in viewer — no sibling swiping
            val intent = Intent(this, PdfViewerActivity::class.java).apply {
                putExtra(PdfViewerActivity.EXTRA_FILE_PATH, file.absolutePath)
            }
            startActivity(intent)
        } else if (FileUtils.isMediaFile(file)) {
            if (FileUtils.isAudioFile(file)) {
                // Audio files open in the dedicated music player
                val intent = Intent(this, MusicPlayerActivity::class.java).apply {
                    putExtra(MusicPlayerActivity.EXTRA_FILE_PATH, file.absolutePath)
                    putExtra(MusicPlayerActivity.EXTRA_SINGLE_FILE_MODE, isSmbTempFile)
                    if (!isSmbTempFile && file.parentFile != null) {
                        putExtra(MusicPlayerActivity.EXTRA_FOLDER_PATH, file.parentFile!!.absolutePath)
                    }
                }
                startActivity(intent)
            } else {
                // Images and videos open in the built-in media viewer.
                // Mix images and videos together unless we are inside an Images-only
                // or Videos-only collection (where swiping should stay within that type).
                val mixImagesVideos = collectionType == null ||
                    collectionType == CollectionType.IMAGES_VIDEOS
                val intent = Intent(this, MediaViewerActivity::class.java).apply {
                    putExtra(MediaViewerActivity.EXTRA_FILE_PATH, file.absolutePath)
                    putExtra(MediaViewerActivity.EXTRA_SINGLE_FILE_MODE, isSmbTempFile)
                    if (!isSmbTempFile && file.parentFile != null) {
                        putExtra(MediaViewerActivity.EXTRA_FOLDER_PATH, file.parentFile!!.absolutePath)
                    }
                    putExtra(MediaViewerActivity.EXTRA_MIX_IMAGES_VIDEOS, mixImagesVideos)
                }
                startActivity(intent)
            }
        } else {
            try {
                val intent = FileUtils.getOpenFileIntent(this, file)
                startActivity(intent)
            } catch (e: Exception) {
                Toast.makeText(this, "No app found to open this file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun openGallery() {
        startActivity(Intent(this, GalleryActivity::class.java))
    }

    /**
     * Double-back-press to exit: first press shows a toast hint,
     * a second press within 2 seconds exits the app.
     */
    private fun handleExitBackPress() {
        val now = System.currentTimeMillis()
        if (now - lastBackPressTime < 2000) {
            finish()
        } else {
            lastBackPressTime = now
            Toast.makeText(this, "Press back again to exit", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
fun PermissionScreen(onRequestPermission: () -> Unit) {
    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Storage Permission Required",
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "This app needs access to your device storage to browse and manage files. Please grant the \"All files access\" permission.",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(onClick = onRequestPermission) {
                Text("Grant Permission")
            }
        }
    }
}

