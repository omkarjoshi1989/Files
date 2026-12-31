package com.gmail.omkarjoshi1989.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer as NativePdfRenderer
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.io.File

// ── Open document holder ─────────────────────────────────────────────────────
//
// RENDERING STRATEGY (all paths use the native PDFium engine):
//   • Normal PDF        → open directly with NativePdfRenderer.
//   • Password PDF      → PDFBox decrypts in-memory → saves an unencrypted
//                         copy to cacheDir → NativePdfRenderer opens the copy.
//
// This gives perfect rendering quality for ALL fonts and scripts, including
// Devanagari, Arabic, CJK, complex layouts, embedded images, etc.

private class OpenPdfDocument(
    val pfd: ParcelFileDescriptor,
    val renderer: NativePdfRenderer,
    val pageCount: Int,
    /** Non-null when we created a temporary decrypted copy – deleted on close. */
    val tempFile: File? = null
) {
    fun close() {
        runCatching { renderer.close() }
        runCatching { pfd.close() }
        runCatching { tempFile?.delete() }
    }
}

// ── Convenience overload for a plain File ───────────────────────────────────

@Composable
fun PdfViewerScreen(file: File, onClose: () -> Unit, onExport: () -> Unit) {
    PdfViewerScreen(
        displayName = file.name,
        pdfKey      = file.absolutePath,
        openPfd     = { ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY) },
        onClose     = onClose,
        onExport    = onExport
    )
}

// ── Main composable ─────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(
    displayName: String,
    openPfd: () -> ParcelFileDescriptor?,
    onClose: () -> Unit,
    onExport: () -> Unit,
    /**
     * Stable unique key used to persist the scroll position across sessions.
     * Use the absolute file path for local files, or the URI string for content:// sources.
     * Defaults to [displayName] so existing call-sites stay source-compatible.
     */
    pdfKey: String = displayName
) {
    val context = LocalContext.current

    // ── Scroll persistence ────────────────────────────────────────────────
    // Key stored in SharedPreferences: combine length + hashCode to minimise
    // collisions while keeping the key short and safe for any path length.
    val scrollPrefs = remember(pdfKey) {
        context.getSharedPreferences("pdf_scroll_positions", android.content.Context.MODE_PRIVATE)
    }
    val prefKey     = remember(pdfKey) { "${pdfKey.length}_${pdfKey.hashCode()}" }
    val savedPage   = remember(pdfKey) { scrollPrefs.getInt("${prefKey}_p", 0) }
    val savedOffset = remember(pdfKey) { scrollPrefs.getInt("${prefKey}_o", 0) }

    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex        = savedPage,
        initialFirstVisibleItemScrollOffset = savedOffset
    )

    // ── Core state ───────────────────────────────────────────────────────
    var loadTrigger       by remember { mutableIntStateOf(0) }
    var submittedPassword by remember { mutableStateOf<String?>(null) }
    var isLoaded          by remember { mutableStateOf(false) }
    var isPasswordError   by remember { mutableStateOf(false) }
    var isPasswordProtected by remember { mutableStateOf(false) }
    var isError           by remember { mutableStateOf(false) }
    var openDoc           by remember { mutableStateOf<OpenPdfDocument?>(null) }
    /** NativePdfRenderer must not be called concurrently — serialise via this mutex. */
    val renderMutex = remember { Mutex() }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showGoToPageDialog by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    // ── Save a copy without password ─────────────────────────────────────
    val savePasswordlessCopyLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val decryptedFile = openDoc?.tempFile
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val source = checkNotNull(decryptedFile) { "PDF is not unlocked" }
                    source.inputStream().use { input ->
                        checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { output ->
                            input.copyTo(output)
                        }
                    }
                }.onFailure {
                    // Don't leave an empty or partial PDF behind.
                    runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
                }.isSuccess
            }
            Toast.makeText(
                context,
                if (saved) "Saved copy without password" else "Could not save copy without password",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // ── Immersive / system-bar state ─────────────────────────────────────
    var isImmersive by remember { mutableStateOf(false) }
    val view     = LocalView.current
    val activity = view.context as? android.app.Activity

    LaunchedEffect(isImmersive) {
        activity?.window?.let { window ->
            val ctrl = WindowCompat.getInsetsController(window, view)
            if (isImmersive) {
                ctrl.hide(WindowInsetsCompat.Type.systemBars())
                ctrl.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                ctrl.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            // Persist last scroll position immediately on close / back-press.
            scrollPrefs.edit()
                .putInt("${prefKey}_p", listState.firstVisibleItemIndex)
                .putInt("${prefKey}_o", listState.firstVisibleItemScrollOffset)
                .apply()
            activity?.window?.let { window ->
                WindowCompat.getInsetsController(window, view)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
            openDoc?.close()
        }
    }

    // ── Load / reload document ───────────────────────────────────────────
    LaunchedEffect(loadTrigger) {
        isLoaded = false
        isError  = false

        withContext(Dispatchers.IO) {

            if (submittedPassword == null) {
                // ── PATH A: no password – open directly with native renderer ──
                val pfd = openPfd()
                if (pfd == null) {
                    withContext(Dispatchers.Main) { isError = true }
                    return@withContext
                }
                try {
                    val native = NativePdfRenderer(pfd)
                    val holder = OpenPdfDocument(pfd, native, native.pageCount)
                    // Persist total page count so the file list can show % completed cheaply.
                    scrollPrefs.edit().putInt("${prefKey}_total", native.pageCount).apply()
                    withContext(Dispatchers.Main) {
                        openDoc?.close()
                        openDoc = holder
                        isPasswordProtected = false
                        isPasswordError     = false
                        isLoaded            = true
                    }
                } catch (e: SecurityException) {
                    // Encrypted PDF – prompt for password
                    runCatching { pfd.close() }
                    withContext(Dispatchers.Main) {
                        isPasswordProtected = true
                        isPasswordError     = false
                        showPasswordDialog  = true
                    }
                } catch (_: Exception) {
                    runCatching { pfd.close() }
                    withContext(Dispatchers.Main) { isError = true }
                }

            } else {
                // ── PATH B: password supplied ─────────────────────────────
                //
                // 1. PDFBox opens+decrypts the PDF in memory (the ONLY thing
                //    PDFBox is used for here).
                // 2. We strip the encryption and save an unencrypted copy to
                //    a temp file in cacheDir.
                // 3. NativePdfRenderer (PDFium) opens the temp file →
                //    perfect rendering quality for all fonts and scripts.
                //
                val inputPfd = openPfd()
                var pdfBoxDoc: PDDocument? = null
                try {
                    // Step 1: decrypt
                    ParcelFileDescriptor.AutoCloseInputStream(inputPfd).use { stream ->
                        pdfBoxDoc = PDDocument.load(stream, submittedPassword)
                    }
                    val doc = pdfBoxDoc!!

                    // Step 2: remove encryption and write unencrypted temp file
                    doc.setAllSecurityToBeRemoved(true)
                    val tempFile = File(
                        context.cacheDir,
                        "pdf_unlocked_${System.currentTimeMillis()}.pdf"
                    )
                    doc.save(tempFile)
                    doc.close()
                    pdfBoxDoc = null

                    // Step 3: open temp file with native renderer
                    val tempPfd = ParcelFileDescriptor.open(
                        tempFile, ParcelFileDescriptor.MODE_READ_ONLY
                    )
                    val native = NativePdfRenderer(tempPfd)
                    val holder = OpenPdfDocument(tempPfd, native, native.pageCount, tempFile)
                    // Persist total page count so the file list can show % completed cheaply.
                    scrollPrefs.edit().putInt("${prefKey}_total", native.pageCount).apply()

                    withContext(Dispatchers.Main) {
                        openDoc?.close()
                        openDoc = holder
                        isPasswordProtected = true
                        isPasswordError     = false
                        isLoaded            = true
                    }
                } catch (e: InvalidPasswordException) {
                    pdfBoxDoc?.close()
                    withContext(Dispatchers.Main) {
                        isPasswordError    = true
                        showPasswordDialog = true
                    }
                } catch (_: Exception) {
                    pdfBoxDoc?.close()
                    withContext(Dispatchers.Main) { isError = true }
                }
            }
        }
    }

    // ── Save scroll position whenever it changes ─────────────────────────
    // Gated by isLoaded so we never overwrite a valid saved position with 0
    // while the document is still being rendered on first open.
    LaunchedEffect(listState, prefKey, isLoaded) {
        if (!isLoaded) return@LaunchedEffect
        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }
            .distinctUntilChanged()
            .collect { (page, offset) ->
                scrollPrefs.edit()
                    .putInt("${prefKey}_p", page)
                    .putInt("${prefKey}_o", offset)
                    .apply()
            }
    }

    // ── Password dialog ──────────────────────────────────────────────────
    if (showPasswordDialog) {
        PdfPasswordDialog(
            fileName        = displayName,
            isWrongPassword = isPasswordError,
            onConfirm = { enteredPassword ->
                showPasswordDialog = false
                isPasswordError    = false
                submittedPassword  = enteredPassword
                loadTrigger++
            },
            onDismiss = {
                showPasswordDialog = false
                onClose()
            }
        )
    }

    // ── Main UI ──────────────────────────────────────────────────────────
    val pageCount = if (isLoaded) openDoc?.pageCount ?: 0 else 0
    var currentPageNumber by remember(pageCount) {
        mutableIntStateOf(if (pageCount > 0) 1 else 0)
    }

    // ── Go to page dialog ────────────────────────────────────────────────
    if (showGoToPageDialog && pageCount > 0) {
        GoToPageDialog(
            pageCount   = pageCount,
            currentPage = currentPageNumber,
            onConfirm   = { page ->
                showGoToPageDialog = false
                scope.launch {
                    listState.scrollToItem(page - 1)
                }
            },
            onDismiss = { showGoToPageDialog = false }
        )
    }

    LaunchedEffect(listState, pageCount) {
        if (pageCount <= 0) {
            currentPageNumber = 0
            return@LaunchedEffect
        }
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { firstVisibleIndex ->
                currentPageNumber = (firstVisibleIndex + 1).coerceIn(1, pageCount)
            }
    }

    val statusBarPadding  = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarPadding     = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topContentPadding = statusBarPadding + 64.dp   // 64 dp = Material3 TopAppBar height

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF424242))
    ) {
        when {
            isError -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(64.dp)
                    )
                    Text(
                        text  = "Could not open PDF",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }

            isLoaded && pageCount > 0 -> {
                // ── Zoom / pan state ──────────────────────────────────────
                // Pinch (2-finger) zooms; when zoomed, 2-finger pan translates.
                // Double-tap toggles between 1x and 2.5x.
                // Single-finger drag is left untouched so LazyColumn scrolling
                // continues to work in both zoomed and un-zoomed states.
                var scale   by remember { mutableFloatStateOf(1f) }
                var offsetX by remember { mutableFloatStateOf(0f) }
                var offsetY by remember { mutableFloatStateOf(0f) }
                val minScale = 1f
                val maxScale = 5f

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        // Double-tap to toggle zoom
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1f) {
                                        scale = 1f
                                        offsetX = 0f
                                        offsetY = 0f
                                    } else {
                                        scale = 2.5f
                                    }
                                }
                            )
                        }
                        // Two-finger pinch-to-zoom + pan
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                do {
                                    val event = awaitPointerEvent()
                                    if (event.changes.size >= 2) {
                                        val zoom = event.calculateZoom()
                                        val pan  = event.calculatePan()
                                        val newScale = (scale * zoom).coerceIn(minScale, maxScale)
                                        scale = newScale
                                        if (scale > 1f) {
                                            offsetX += pan.x
                                            offsetY += pan.y
                                        } else {
                                            offsetX = 0f
                                            offsetY = 0f
                                        }
                                        event.changes.forEach { it.consume() }
                                    }
                                } while (event.changes.any { it.pressed })
                            }
                        }
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offsetX
                                translationY = offsetY
                            },
                        contentPadding = PaddingValues(
                            top    = topContentPadding,
                            bottom = navBarPadding + 8.dp,
                            start  = 8.dp,
                            end    = 8.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(pageCount) { pageIndex ->
                            PdfPageItem(
                                displayName       = displayName,
                                pageIndex         = pageIndex,
                                confirmedPassword = submittedPassword,
                                openDoc           = openDoc,
                                renderMutex       = renderMutex,
                                onTap             = { isImmersive = !isImmersive }
                            )
                        }
                    }
                }
            }

            else -> {
                if (!showPasswordDialog) {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color    = Color.White
                    )
                }
            }
        }

        // ── Top bar overlay ───────────────────────────────────────────────
        AnimatedVisibility(
            visible = !isImmersive,
            enter   = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit    = slideOutVertically(targetOffsetY = { -it }) + fadeOut()
        ) {
            val toolbarOverlayColor = Color(0x80424242) // 50% opaque grey
            TopAppBar(
                title = {
                    Column(
                        modifier = Modifier
                            .clickable(
                                enabled = pageCount > 0,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                showGoToPageDialog = true
                            }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isPasswordProtected && isLoaded) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Password protected",
                                    tint = Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                            }
                            Text(
                                text       = displayName,
                                maxLines   = 1,
                                overflow   = TextOverflow.Ellipsis,
                                style      = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (pageCount > 0) {
                            Text(
                                text  = "$currentPageNumber/$pageCount pages",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close")
                    }
                },
                actions = {
                    if (isLoaded && openDoc?.tempFile != null) {
                        IconButton(
                            onClick = {
                                val baseName = displayName.replace(Regex("\\.pdf$", RegexOption.IGNORE_CASE), "")
                                savePasswordlessCopyLauncher.launch("${baseName}_unlocked.pdf")
                            }
                        ) {
                            Icon(
                                Icons.Default.LockOpen,
                                contentDescription = "Save copy without password",
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(onClick = onExport) {
                        Icon(Icons.Default.Download, contentDescription = "Export")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor             = toolbarOverlayColor,
                    scrolledContainerColor     = toolbarOverlayColor,
                    titleContentColor          = Color.White,
                    navigationIconContentColor = Color.White
                ),
                modifier = Modifier.systemBarsPadding()
            )
        }
    }
}

// ── Password dialog ─────────────────────────────────────────────────────────

@Composable
private fun PdfPasswordDialog(
    fileName: String,
    isWrongPassword: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var password     by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon  = { Icon(Icons.Default.Lock, contentDescription = null) },
        title = { Text("Password Required") },
        text  = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text  = "\"$fileName\" is password protected.",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (isWrongPassword) {
                    Text(
                        text  = "Incorrect password. Please try again.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                OutlinedTextField(
                    value         = password,
                    onValueChange = { password = it },
                    label         = { Text("Password") },
                    singleLine    = true,
                    isError       = isWrongPassword,
                    visualTransformation = if (showPassword)
                        VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction    = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { if (password.isNotEmpty()) onConfirm(password) }
                    ),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword)
                                    Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPassword) "Hide" else "Show"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick  = { if (password.isNotEmpty()) onConfirm(password) },
                enabled  = password.isNotEmpty()
            ) { Text("Open") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

// ── Go to page dialog ───────────────────────────────────────────────────────

@Composable
private fun GoToPageDialog(
    pageCount: Int,
    currentPage: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var pageInput by remember { mutableStateOf(currentPage.toString()) }
    val isValid = pageInput.toIntOrNull()?.let { it in 1..pageCount } ?: false

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Go to Page") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text  = "Enter page number (1-$pageCount)",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value         = pageInput,
                    onValueChange = { if (it.all { char -> char.isDigit() }) pageInput = it },
                    label         = { Text("Page") },
                    singleLine    = true,
                    isError       = pageInput.isNotEmpty() && !isValid,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction    = ImeAction.Go
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = { if (isValid) onConfirm(pageInput.toInt()) }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick  = { if (isValid) onConfirm(pageInput.toInt()) },
                enabled  = isValid
            ) { Text("Go") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

// ── Per-page composable ─────────────────────────────────────────────────────

@Composable
private fun PdfPageItem(
    displayName: String,
    pageIndex: Int,
    confirmedPassword: String?,
    openDoc: OpenPdfDocument?,
    renderMutex: Mutex,
    onTap: () -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                indication        = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onTap() }
    ) {
        val targetWidthPx = with(LocalDensity.current) { maxWidth.roundToPx() }
        val docKey        = "$displayName|${confirmedPassword ?: ""}"

        val bitmap by produceState<Bitmap?>(
            initialValue = null,
            key1 = docKey,
            key2 = pageIndex,
            key3 = targetWidthPx
        ) {
            value = withContext(Dispatchers.IO) {
                val doc = openDoc ?: return@withContext null
                renderMutex.withLock { renderPage(doc, pageIndex, targetWidthPx) }
            }
        }

        if (bitmap != null) {
            Image(
                bitmap             = bitmap!!.asImageBitmap(),
                contentDescription = "Page ${pageIndex + 1}",
                modifier           = Modifier.fillMaxWidth(),
                contentScale       = ContentScale.FillWidth
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(400.dp)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
    }
}

// ── Rendering ────────────────────────────────────────────────────────────────

/**
 * Renders [pageIndex] from [doc] into a [Bitmap] scaled to [targetWidthPx].
 * Uses Android's native PDFium engine — perfect quality for all fonts/scripts.
 * Must be called from a background thread and serialised via [renderMutex].
 */
private fun renderPage(doc: OpenPdfDocument, pageIndex: Int, targetWidthPx: Int): Bitmap? {
    if (targetWidthPx <= 0) return null
    return try {
        val page           = doc.renderer.openPage(pageIndex)
        val pageWidthPts   = page.width.coerceAtLeast(1)
        val pageHeightPts  = page.height.coerceAtLeast(1)
        val scale          = targetWidthPx.toFloat() / pageWidthPts
        val targetHeightPx = (pageHeightPts * scale).toInt().coerceAtLeast(1)

        val bitmap = Bitmap.createBitmap(targetWidthPx, targetHeightPx, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawColor(AndroidColor.WHITE)
        page.render(bitmap, null, null, NativePdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        page.close()
        bitmap
    } catch (_: Exception) { null }
}

