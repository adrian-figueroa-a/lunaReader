package com.lector.epubcomics.core.files

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri
import com.lector.epubcomics.core.database.AuthorizedFolderDao
import com.lector.epubcomics.core.database.AuthorizedFolderEntity
import com.lector.epubcomics.core.model.BookFormat
import com.lector.epubcomics.core.model.ContentCategory
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class FileEntry(
    val documentId: String,
    val uri: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val format: BookFormat?,
    val parentFolderName: String? = null
)

@Singleton
class SafFileRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authorizedFolderDao: AuthorizedFolderDao
) {
    private val contentResolver: ContentResolver get() = context.contentResolver

    suspend fun persistFolder(treeUri: Uri, defaultCategory: ContentCategory? = null) = withContext(Dispatchers.IO) {
        runCatching {
            contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val displayName = resolveTreeDisplayName(treeUri)
        authorizedFolderDao.upsert(
            AuthorizedFolderEntity(
                treeUri = treeUri.toString(),
                displayName = displayName,
                defaultCategory = defaultCategory,
                addedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun removeFolder(treeUri: String) = withContext(Dispatchers.IO) {
        runCatching {
            contentResolver.releasePersistableUriPermission(
                treeUri.toUri(),
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        authorizedFolderDao.delete(treeUri)
    }

    fun persistFileReadPermission(fileUri: Uri) {
        runCatching {
            contentResolver.takePersistableUriPermission(
                fileUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    suspend fun listChildren(
        treeUri: Uri,
        parentDocumentId: String? = null
    ): List<FileEntry> = withContext(Dispatchers.IO) {
        val targetDocId = parentDocumentId ?: DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, targetDocId)

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )

        val entries = mutableListOf<FileEntry>()
        contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

            while (cursor.moveToNext()) {
                val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: continue else continue
                val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else ""
                val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                val modified = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L

                val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                val format = if (isDir) null else detectBookFormat(name, mime)

                if (isDir || format != null) {
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    entries.add(
                        FileEntry(
                            documentId = docId,
                            uri = docUri.toString(),
                            name = name,
                            isDirectory = isDir,
                            sizeBytes = size,
                            lastModified = modified,
                            format = format
                        )
                    )
                }
            }
        }

        entries.sortedWith(
            compareByDescending<FileEntry> { it.isDirectory }
                .thenBy { it.name.lowercase() }
        )
    }

    /**
     * Recorre una carpeta autorizada y todas sus subcarpetas y devuelve todos los
     * archivos compatibles junto con el nombre exacto de su carpeta de colección.
     * - Si hay subcarpetas, cada subcarpeta es una colección y los archivos sueltos en raíz llevan null.
     * - Si no hay subcarpetas y la carpeta vinculada no tiene un nombre genérico ("Manga", "Cómics", etc.),
     *   se usa el nombre de esa carpeta como colección.
     */
    suspend fun listBooksRecursively(treeUri: Uri): List<FileEntry> = withContext(Dispatchers.IO) {
        val result = mutableListOf<FileEntry>()
        val rootChildren = runCatching { listChildren(treeUri, null) }.getOrDefault(emptyList())
        val hasSubfolders = rootChildren.any { it.isDirectory }
        val rootName = resolveTreeDisplayName(treeUri)
        val genericRoots = setOf("comics", "cómics", "comic", "cómic", "manga", "mangas", "libros", "books", "descargas", "downloads")
        val rootCollectionName = if (!hasSubfolders && rootName.trim().lowercase() !in genericRoots) {
            rootName
        } else {
            null
        }

        val pending = ArrayDeque<Pair<String?, String?>>()
        for (child in rootChildren) {
            if (child.isDirectory) {
                pending.add(child.documentId to child.name)
            } else {
                result.add(child.copy(parentFolderName = rootCollectionName))
            }
        }

        while (pending.isNotEmpty()) {
            val (currentDocId, currentPath) = pending.removeFirst()
            val children = runCatching { listChildren(treeUri, currentDocId) }
                .getOrDefault(emptyList())
            for (child in children) {
                if (child.isDirectory) {
                    val nextPath = if (currentPath.isNullOrBlank()) child.name else "$currentPath/${child.name}"
                    pending.add(child.documentId to nextPath)
                } else {
                    result.add(child.copy(parentFolderName = currentPath))
                }
            }
        }
        result
    }

    fun queryDisplayName(uri: Uri): String? {
        val projection = arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        return contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    }

    private fun resolveTreeDisplayName(treeUri: Uri): String {
        val docId = DocumentsContract.getTreeDocumentId(treeUri)
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        return queryDisplayName(docUri)
            ?: docId.substringAfterLast(':').substringAfterLast('/').ifBlank { "Carpeta" }
    }

    companion object {
        fun detectBookFormat(fileName: String, mimeType: String? = null): BookFormat? {
            val lower = fileName.lowercase()
            return when {
                lower.endsWith(".epub") || mimeType == "application/epub+zip" -> BookFormat.EPUB
                lower.endsWith(".pdf") || mimeType == "application/pdf" -> BookFormat.PDF
                lower.endsWith(".cbr") ||
                    mimeType == "application/x-cbr" ||
                    mimeType == "application/vnd.comicbook-rar" -> BookFormat.CBR
                lower.endsWith(".cbz") ||
                    mimeType == "application/x-cbz" ||
                    mimeType == "application/vnd.comicbook+zip" -> BookFormat.CBZ
                lower.endsWith(".txt") || mimeType == "text/plain" -> BookFormat.TXT
                lower.endsWith(".fb2") || mimeType == "application/x-fictionbook+xml" -> BookFormat.FB2
                lower.endsWith(".html") || lower.endsWith(".htm") || mimeType == "text/html" -> BookFormat.HTML
                else -> null
            }
        }
    }
}
