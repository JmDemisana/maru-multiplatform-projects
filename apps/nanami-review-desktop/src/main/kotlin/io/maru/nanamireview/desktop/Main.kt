package io.maru.nanamireview.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.maru.nanamireview.LocalChibiNamiPainter
import io.maru.nanamireview.NanamiReviewApp
import io.maru.nanamireview.NanamiReviewBackController
import io.maru.nanamireview.NanamiReviewPlatform
import io.maru.nanamireview.NanamiReviewRepository
import io.maru.nanamireview.NanamiReviewUpdate
import io.maru.nanamireview.NanamiReviewVersion
import io.maru.nanamireview.PickedStudyFile
import io.maru.nanamireview.RenderedPageImage
import io.maru.nanamireview.ReviewAccent
import io.maru.nanamireview.ReviewPanel
import io.maru.nanamireview.ReviewShape
import io.maru.nanamireview.ReviewTextStrong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.withContext
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.rendering.ImageType
import org.apache.pdfbox.rendering.PDFRenderer
import org.apache.pdfbox.text.PDFTextStripper
import java.awt.Desktop
import java.awt.Dimension
import java.awt.Image
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.net.URI
import java.nio.channels.FileLock
import java.util.Base64
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import javax.swing.JFileChooser
import javax.swing.SwingUtilities
import javax.swing.UIManager
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.math.min

private object DesktopPaths {
    fun appDataDir(): File {
        val base = System.getenv("APPDATA")?.takeIf { it.isNotBlank() } ?: System.getProperty("user.home")
        return File(base, "NanamiReview").also { it.mkdirs() }
    }
}

private object DesktopSingleInstance {
    private var raf: RandomAccessFile? = null
    private var lock: FileLock? = null

    fun acquire(): Boolean = runCatching {
        val f = File(DesktopPaths.appDataDir(), ".instance.lock")
        val r = RandomAccessFile(f, "rw")
        val l = r.channel.tryLock()
        if (l == null) {
            r.close()
            false
        } else {
            raf = r
            lock = l
            true
        }
    }.getOrDefault(true)

    fun release() {
        runCatching { lock?.release() }
        runCatching { raf?.close() }
    }
}

fun main() {
    if (!DesktopSingleInstance.acquire()) return
    runCatching { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) }

    val dataDir = DesktopPaths.appDataDir()
    val repository = NanamiReviewRepository(dataDir)
    val toastBus = MutableSharedFlow<String>(extraBufferCapacity = 8)

    val platform = DesktopNanamiReviewPlatform(
        appDataDir = dataDir,
        emitToast = { msg -> toastBus.tryEmit(msg) }
    )

    val windowIconPainter = runCatching {
        DesktopPaths::class.java.getResourceAsStream("/icon.png")?.use { stream ->
            ImageIO.read(stream)?.let { BitmapPainter(it.toComposeImageBitmap()) }
        }
    }.getOrNull()

    val chibiPainter = runCatching {
        DesktopPaths::class.java.getResourceAsStream("/chibi_nami.png")?.use { stream ->
            ImageIO.read(stream)?.let { BitmapPainter(it.toComposeImageBitmap()) }
        }
    }.getOrNull()

    application {
        val windowState = rememberWindowState(
            size = DpSize(1120.dp, 780.dp),
            position = WindowPosition(Alignment.Center)
        )
        val backController = remember { NanamiReviewBackController() }
        var toastText by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(Unit) {
            toastBus.collect { msg ->
                toastText = msg
                delay(2400)
                if (toastText == msg) toastText = null
            }
        }

        Window(
            onCloseRequest = {
                DesktopSingleInstance.release()
                exitApplication()
            },
            title = "Nanami Review",
            icon = windowIconPainter,
            state = windowState,
            onKeyEvent = { ev ->
                if (ev.type == KeyEventType.KeyDown && ev.key == Key.Escape) {
                    backController.handleBack()
                } else {
                    false
                }
            }
        ) {
            window.minimumSize = Dimension(760, 560)
            CompositionLocalProvider(LocalChibiNamiPainter provides chibiPainter) {
                Box(Modifier.fillMaxSize()) {
                    NanamiReviewApp(
                        repository = repository,
                        platform = platform,
                        backController = backController
                    )

                    AnimatedVisibility(
                        visible = toastText != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 18.dp)
                    ) {
                        Surface(
                            shape = ReviewShape,
                            color = ReviewPanel,
                            border = BorderStroke(1.dp, ReviewAccent)
                        ) {
                            Text(
                                text = toastText.orEmpty(),
                                color = ReviewTextStrong,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private class DesktopNanamiReviewPlatform(
    override val appDataDir: File,
    private val emitToast: (String) -> Unit
) : NanamiReviewPlatform {
    override val isDesktop: Boolean = true
    override val appVersionName: String = NanamiReviewDesktopBuildInfo.VERSION_NAME
    override val appVersionCode: Long = NanamiReviewDesktopBuildInfo.VERSION_CODE
    override val isRotatorChannel: Boolean = NanamiReviewVersion.isRotatorVersion(appVersionName)

    override fun showToast(message: String) = emitToast(message)

    override fun copyToClipboard(label: String, text: String) {
        runCatching {
            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
        }
    }

    override fun openUrl(url: String) {
        runCatching {
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(URI(url))
        }
    }

    override suspend fun pickStudyFile(): PickedStudyFile? {
        val chosen = pickSwingFile(
            title = "Select Study File (.md, .txt, .csv, .json, .pdf, .png, .jpg)",
            filter = FileNameExtensionFilter("Study Files", "md", "markdown", "txt", "csv", "tsv", "json", "pdf", "png", "jpg", "jpeg", "webp")
        ) ?: return null
        return withContext(Dispatchers.IO) { buildPickedStudyFile(chosen) }
    }

    override suspend fun pickStudyFolderFiles(): List<PickedStudyFile> {
        val dir = pickSwingFolder("Select Reviewer Folder (.md / .txt / .csv / .json)") ?: return emptyList()
        return withContext(Dispatchers.IO) {
            dir.listFiles()
                ?.filter { it.isFile && it.extension.lowercase() in setOf("md", "markdown", "txt", "csv", "tsv", "json") }
                ?.sortedBy { it.name.lowercase() }
                ?.map { buildPickedStudyFile(it) }
                .orEmpty()
        }
    }

    private fun buildPickedStudyFile(file: File): PickedStudyFile {
        val ext = file.extension.lowercase()
        val isText = ext in setOf("md", "markdown", "txt", "csv", "tsv", "json")
        val text = if (isText) runCatching { file.readText(Charsets.UTF_8) }.getOrNull() else null
        val pageCount = if (ext == "pdf") {
            runCatching { PDDocument.load(file).use { it.numberOfPages } }.getOrDefault(0)
        } else 0
        return PickedStudyFile(
            name = file.name,
            extension = ext,
            textContent = text,
            localPath = file.absolutePath,
            pageCount = pageCount
        )
    }

    override suspend fun extractPdfText(file: PickedStudyFile): String = withContext(Dispatchers.IO) {
        val path = file.localPath ?: return@withContext ""
        runCatching {
            PDDocument.load(File(path)).use { doc ->
                PDFTextStripper().getText(doc).trim()
            }
        }.getOrDefault("")
    }

    override suspend fun rasterizePdfPages(
        file: PickedStudyFile,
        startPage: Int,
        endPage: Int
    ): Result<List<RenderedPageImage>> = withContext(Dispatchers.IO) {
        runCatching {
            val path = file.localPath ?: error("Missing local PDF path.")
            val out = mutableListOf<RenderedPageImage>()
            PDDocument.load(File(path)).use { doc ->
                val renderer = PDFRenderer(doc)
                val safeStart = startPage.coerceIn(1, doc.numberOfPages)
                val safeEnd = endPage.coerceIn(safeStart, doc.numberOfPages)
                for (p in safeStart..safeEnd) {
                    val img = renderer.renderImageWithDPI(p - 1, 130f, ImageType.RGB)
                    val jpegBytes = encodeResizedJpeg(img, maxDim = 1450, quality = 0.78f)
                    out += RenderedPageImage(
                        pageNumber = p,
                        mimeType = "image/jpeg",
                        base64Data = Base64.getEncoder().encodeToString(jpegBytes),
                        label = "Page $p of ${doc.numberOfPages}"
                    )
                }
            }
            out
        }
    }

    override suspend fun prepareImageAttachment(file: PickedStudyFile): Result<RenderedPageImage> = withContext(Dispatchers.IO) {
        runCatching {
            val path = file.localPath ?: error("Missing local image path.")
            val src = ImageIO.read(File(path)) ?: error("Unable to read image file.")
            val jpegBytes = encodeResizedJpeg(src, maxDim = 1500, quality = 0.80f)
            RenderedPageImage(
                pageNumber = 1,
                mimeType = "image/jpeg",
                base64Data = Base64.getEncoder().encodeToString(jpegBytes),
                label = file.name
            )
        }
    }

    override suspend fun exportBackupJson(suggestedFileName: String, jsonContent: String): Result<String> {
        var target: File? = null
        withContext(Dispatchers.IO) {
            SwingUtilities.invokeAndWait {
                val fc = JFileChooser().apply {
                    dialogTitle = "Save Nanami Review Backup JSON"
                    selectedFile = File(System.getProperty("user.home"), suggestedFileName)
                    fileFilter = FileNameExtensionFilter("JSON Backup", "json")
                }
                if (fc.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
                    target = fc.selectedFile
                }
            }
        }
        val file = target ?: return Result.failure(IllegalStateException("Export canceled."))
        return withContext(Dispatchers.IO) {
            runCatching {
                file.writeText(jsonContent, Charsets.UTF_8)
                file.absolutePath
            }
        }
    }

    override suspend fun importBackupJson(): Result<String?> {
        val chosen = pickSwingFile(
            title = "Restore Nanami Review Backup JSON",
            filter = FileNameExtensionFilter("JSON Backup", "json")
        ) ?: return Result.success(null)
        return withContext(Dispatchers.IO) {
            runCatching { chosen.readText(Charsets.UTF_8) }
        }
    }

    override suspend fun checkStableUpdate(): NanamiReviewUpdate? = DesktopNanamiReviewUpdater.checkStableUpdate()
    override suspend fun checkRotatorUpdate(): NanamiReviewUpdate? = DesktopNanamiReviewUpdater.checkRotatorUpdate()
    override suspend fun checkUpdate(): NanamiReviewUpdate? = DesktopNanamiReviewUpdater.checkUpdate()

    override suspend fun downloadAndInstallUpdate(
        update: NanamiReviewUpdate,
        allowSameCode: Boolean,
        onProgress: (Float) -> Unit
    ): Result<String> = DesktopNanamiReviewUpdater.downloadAndRunInstaller(appDataDir, update, onProgress)

    private suspend fun pickSwingFile(title: String, filter: FileNameExtensionFilter?): File? = withContext(Dispatchers.IO) {
        var chosen: File? = null
        SwingUtilities.invokeAndWait {
            val fc = JFileChooser().apply {
                dialogTitle = title
                if (filter != null) fileFilter = filter
                val studyDir = File("D:\\study")
                if (studyDir.isDirectory) currentDirectory = studyDir
            }
            if (fc.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                chosen = fc.selectedFile
            }
        }
        chosen
    }

    private suspend fun pickSwingFolder(title: String): File? = withContext(Dispatchers.IO) {
        var chosen: File? = null
        SwingUtilities.invokeAndWait {
            val fc = JFileChooser().apply {
                dialogTitle = title
                fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                val studyDir = File("D:\\study")
                if (studyDir.isDirectory) currentDirectory = studyDir
            }
            if (fc.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                chosen = fc.selectedFile
            }
        }
        chosen
    }

    private fun encodeResizedJpeg(src: BufferedImage, maxDim: Int, quality: Float): ByteArray {
        val scale = min(1.0, min(maxDim.toDouble() / src.width.coerceAtLeast(1), maxDim.toDouble() / src.height.coerceAtLeast(1)))
        val w = (src.width * scale).toInt().coerceAtLeast(1)
        val h = (src.height * scale).toInt().coerceAtLeast(1)
        val rgb = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        val g = rgb.createGraphics()
        g.color = java.awt.Color.WHITE
        g.fillRect(0, 0, w, h)
        g.drawImage(src.getScaledInstance(w, h, Image.SCALE_SMOOTH), 0, 0, null)
        g.dispose()

        val baos = ByteArrayOutputStream()
        val writers = ImageIO.getImageWritersByFormatName("jpeg")
        if (writers.hasNext()) {
            val writer = writers.next()
            val param = writer.defaultWriteParam.apply {
                compressionMode = ImageWriteParam.MODE_EXPLICIT
                compressionQuality = quality
            }
            ImageIO.createImageOutputStream(baos).use { ios ->
                writer.output = ios
                writer.write(null, IIOImage(rgb, null, null), param)
            }
            writer.dispose()
        } else {
            ImageIO.write(rgb, "jpg", baos)
        }
        return baos.toByteArray()
    }
}
