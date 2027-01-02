package io.maru.nanamireview

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.Base64
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.res.painterResource
import androidx.core.view.WindowCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.min

class MainActivity : ComponentActivity() {
    private lateinit var repository: NanamiReviewRepository
    private var pendingOpenFile: CompletableDeferred<Uri?>? = null
    private var pendingExportBackup: CompletableDeferred<Uri?>? = null
    private var pendingImportBackup: CompletableDeferred<Uri?>? = null

    private lateinit var openStudyFileLauncher: ActivityResultLauncher<Array<String>>
    private lateinit var createBackupLauncher: ActivityResultLauncher<String>
    private lateinit var openBackupLauncher: ActivityResultLauncher<Array<String>>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        val appDir = File(filesDir, "nanami_review").also { it.mkdirs() }
        repository = NanamiReviewRepository(appDir)

        openStudyFileLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            pendingOpenFile?.complete(uri)
            pendingOpenFile = null
        }
        createBackupLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            pendingExportBackup?.complete(uri)
            pendingExportBackup = null
        }
        openBackupLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            pendingImportBackup?.complete(uri)
            pendingImportBackup = null
        }

        val platform = AndroidNanamiReviewPlatform(
            activity = this,
            appDataDir = appDir,
            pickUri = { mimes ->
                val def = CompletableDeferred<Uri?>()
                pendingOpenFile = def
                runOnUiThread { openStudyFileLauncher.launch(mimes) }
                def.await()
            },
            createBackupUri = { name ->
                val def = CompletableDeferred<Uri?>()
                pendingExportBackup = def
                runOnUiThread { createBackupLauncher.launch(name) }
                def.await()
            },
            openBackupUri = {
                val def = CompletableDeferred<Uri?>()
                pendingImportBackup = def
                runOnUiThread { openBackupLauncher.launch(arrayOf("application/json", "*/*")) }
                def.await()
            }
        )

        setContent {
            val backController = remember { NanamiReviewBackController() }
            val chibiPainter = painterResource(id = R.drawable.chibi_nami)

            BackHandler {
                if (!backController.handleBack()) {
                    finish()
                }
            }

            CompositionLocalProvider(LocalChibiNamiPainter provides chibiPainter) {
                NanamiReviewApp(
                    repository = repository,
                    platform = platform,
                    backController = backController
                )
            }
        }
    }
}

private class AndroidNanamiReviewPlatform(
    private val activity: ComponentActivity,
    override val appDataDir: File,
    private val pickUri: suspend (Array<String>) -> Uri?,
    private val createBackupUri: suspend (String) -> Uri?,
    private val openBackupUri: suspend () -> Uri?
) : NanamiReviewPlatform {
    override val isDesktop: Boolean = false
    override val appVersionName: String = BuildConfig.VERSION_NAME
    override val appVersionCode: Long = BuildConfig.VERSION_CODE.toLong()
    override val isRotatorChannel: Boolean = NanamiReviewVersion.isRotatorVersion(BuildConfig.VERSION_NAME)

    override fun showToast(message: String) {
        activity.runOnUiThread {
            Toast.makeText(activity, message, Toast.LENGTH_SHORT).show()
        }
    }

    override fun copyToClipboard(label: String, text: String) {
        val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    override fun openUrl(url: String) {
        runCatching {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    override suspend fun pickStudyFile(): PickedStudyFile? {
        val uri = pickUri(arrayOf("*/*")) ?: return null
        return withContext(Dispatchers.IO) {
            val name = queryDisplayName(uri) ?: "study_file"
            val ext = name.substringAfterLast('.', "").lowercase()
            val stagingDir = File(activity.cacheDir, "study_imports").also { it.mkdirs() }
            val localCopy = File(stagingDir, "picked_${System.currentTimeMillis()}_${name.replace(Regex("[^A-Za-z0-9._-]"), "_")}")
            activity.contentResolver.openInputStream(uri)?.use { input ->
                localCopy.outputStream().use { out -> input.copyTo(out) }
            } ?: return@withContext null

            val isText = ext in setOf("md", "markdown", "txt", "csv", "tsv", "json")
            val text = if (isText) runCatching { localCopy.readText(Charsets.UTF_8) }.getOrNull() else null
            val pages = if (ext == "pdf") countPdfPages(localCopy) else 0

            PickedStudyFile(
                name = name,
                extension = ext,
                textContent = text,
                localPath = localCopy.absolutePath,
                pageCount = pages
            )
        }
    }

    override suspend fun rasterizePdfPages(
        file: PickedStudyFile,
        startPage: Int,
        endPage: Int
    ): Result<List<RenderedPageImage>> = withContext(Dispatchers.IO) {
        runCatching {
            val path = file.localPath ?: error("No local PDF path available.")
            val pdfFile = File(path)
            val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val out = mutableListOf<RenderedPageImage>()
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val safeStart = startPage.coerceIn(1, renderer.pageCount)
                    val safeEnd = endPage.coerceIn(safeStart, renderer.pageCount)
                    for (p in safeStart..safeEnd) {
                        renderer.openPage(p - 1).use { page ->
                            val maxDim = 1400f
                            val scale = min(maxDim / page.width.coerceAtLeast(1), maxDim / page.height.coerceAtLeast(1)).coerceAtLeast(1f)
                            val w = (page.width * scale).toInt().coerceIn(300, 1600)
                            val h = (page.height * scale).toInt().coerceIn(300, 2200)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(AndroidColor.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val baos = ByteArrayOutputStream()
                            bmp.compress(Bitmap.CompressFormat.JPEG, 76, baos)
                            bmp.recycle()
                            out += RenderedPageImage(
                                pageNumber = p,
                                mimeType = "image/jpeg",
                                base64Data = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP),
                                label = "Page $p of ${renderer.pageCount}"
                            )
                        }
                    }
                }
            }
            out
        }
    }

    override suspend fun prepareImageAttachment(file: PickedStudyFile): Result<RenderedPageImage> = withContext(Dispatchers.IO) {
        runCatching {
            val path = file.localPath ?: error("No local image path.")
            val rawBmp = BitmapFactory.decodeFile(path) ?: error("Unable to decode image.")
            val maxDim = 1500f
            val scale = min(1f, min(maxDim / rawBmp.width.coerceAtLeast(1), maxDim / rawBmp.height.coerceAtLeast(1)))
            val bmp = if (scale < 0.99f) {
                Bitmap.createScaledBitmap(rawBmp, (rawBmp.width * scale).toInt(), (rawBmp.height * scale).toInt(), true)
                    .also { rawBmp.recycle() }
            } else rawBmp
            val baos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 80, baos)
            bmp.recycle()
            RenderedPageImage(
                pageNumber = 1,
                mimeType = "image/jpeg",
                base64Data = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP),
                label = file.name
            )
        }
    }

    override suspend fun exportBackupJson(suggestedFileName: String, jsonContent: String): Result<String> {
        val uri = createBackupUri(suggestedFileName) ?: return Result.failure(IllegalStateException("Export canceled."))
        return withContext(Dispatchers.IO) {
            runCatching {
                activity.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(jsonContent.toByteArray(Charsets.UTF_8))
                } ?: error("Unable to open output stream.")
                queryDisplayName(uri) ?: suggestedFileName
            }
        }
    }

    override suspend fun importBackupJson(): Result<String?> {
        val uri = openBackupUri() ?: return Result.success(null)
        return withContext(Dispatchers.IO) {
            runCatching {
                activity.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("Unable to read backup file.")
            }
        }
    }

    override suspend fun checkStableUpdate(): NanamiReviewUpdate? =
        AndroidNanamiReviewUpdater.checkStableUpdate(appVersionName, appVersionCode)

    override suspend fun checkRotatorUpdate(): NanamiReviewUpdate? =
        AndroidNanamiReviewUpdater.checkRotatorUpdate(appVersionName, appVersionCode)

    override suspend fun checkUpdate(): NanamiReviewUpdate? =
        AndroidNanamiReviewUpdater.checkUpdate(appVersionName, appVersionCode)

    override suspend fun downloadAndInstallUpdate(
        update: NanamiReviewUpdate,
        allowSameCode: Boolean,
        onProgress: (Float) -> Unit
    ): Result<String> = AndroidNanamiReviewUpdater.downloadAndInstall(activity, update, onProgress)

    private fun countPdfPages(file: File): Int = runCatching {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { it.pageCount }
        }
    }.getOrDefault(0)

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        activity.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()
}
