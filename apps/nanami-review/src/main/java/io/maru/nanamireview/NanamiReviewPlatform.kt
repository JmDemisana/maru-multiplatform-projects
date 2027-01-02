package io.maru.nanamireview

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.painter.Painter
import java.io.File

interface NanamiReviewPlatform {
    val isDesktop: Boolean
    val appVersionName: String
    val appVersionCode: Long
    val isRotatorChannel: Boolean
    val appDataDir: File

    fun showToast(message: String)
    fun copyToClipboard(label: String, text: String)
    fun openUrl(url: String)

    /** Opens a native file chooser for .md, .txt, .json, .csv, .pdf, .png, .jpg, .webp */
    suspend fun pickStudyFile(): PickedStudyFile?

    /** Optional folder import (Desktop supports batch-importing a whole reviewer folder of .md/.txt/.json) */
    suspend fun pickStudyFolderFiles(): List<PickedStudyFile> = emptyList()

    /** Rasterizes a 1-indexed inclusive page range of a PDF file into compressed JPEG images for AI ingestion. */
    suspend fun rasterizePdfPages(
        file: PickedStudyFile,
        startPage: Int,
        endPage: Int
    ): Result<List<RenderedPageImage>>

    /** Extracts embedded text from a text-based PDF (returns blank string for scanned image PDFs). */
    suspend fun extractPdfText(file: PickedStudyFile): String = ""

    /** Converts a picked image file (PNG/JPG/WEBP) into a single compressed RenderedPageImage for AI ingestion. */
    suspend fun prepareImageAttachment(file: PickedStudyFile): Result<RenderedPageImage>

    /** Saves a full JSON backup to Documents/Downloads or via Android document picker. */
    suspend fun exportBackupJson(suggestedFileName: String, jsonContent: String): Result<String>

    /** Loads a JSON backup file picked by the user. */
    suspend fun importBackupJson(): Result<String?>

    suspend fun checkStableUpdate(): NanamiReviewUpdate?
    suspend fun checkRotatorUpdate(): NanamiReviewUpdate?
    suspend fun checkUpdate(): NanamiReviewUpdate?
    suspend fun downloadAndInstallUpdate(
        update: NanamiReviewUpdate,
        allowSameCode: Boolean,
        onProgress: (Float) -> Unit
    ): Result<String>
}

val LocalChibiNamiPainter = staticCompositionLocalOf<Painter?> { null }
