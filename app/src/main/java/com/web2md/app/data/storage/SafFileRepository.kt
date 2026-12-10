package com.web2md.app.data.storage

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.web2md.app.domain.usecase.MarkdownStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Storage Access Framework(SAF)를 통해 사용자가 선택한 기기 폴더에
 * .md 파일을 안전하게 UTF-8로 기록합니다.
 */
class SafFileRepository(
    private val context: Context
) : MarkdownStorage {

    fun persistTreePermission(treeUri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        context.contentResolver.takePersistableUriPermission(treeUri, flags)
    }

    fun getReadableFolderLabel(treeUriString: String?): String {
        if (treeUriString.isNullOrBlank()) return "선택되지 않음"
        return runCatching {
            val uri = Uri.parse(treeUriString)
            val doc = DocumentFile.fromTreeUri(context, uri)
            val displayName = doc?.name
            val decoded = Uri.decode(uri.lastPathSegment ?: "")
            when {
                decoded.isNotBlank() -> decoded
                !displayName.isNullOrBlank() -> displayName
                else -> treeUriString
            }
        }.getOrDefault(treeUriString)
    }

    override suspend fun listExistingFileNames(treeUriString: String): Result<Set<String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val treeUri = Uri.parse(treeUriString)
                val root = DocumentFile.fromTreeUri(context, treeUri)
                    ?: throw IllegalStateException("선택한 저장 폴더에 접근할 수 없습니다.")
                if (!root.exists() || !root.canWrite()) {
                    throw IllegalStateException("저장 폴더 쓰기 권한이 없습니다. 설정 탭에서 폴더를 다시 선택해 주세요.")
                }
                root.listFiles().mapNotNull { it.name }.toSet()
            }
        }

    override suspend fun writeMarkdownFile(
        treeUriString: String,
        fileName: String,
        content: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val treeUri = Uri.parse(treeUriString)
            val root = DocumentFile.fromTreeUri(context, treeUri)
                ?: throw IllegalStateException("선택한 저장 폴더에 접근할 수 없습니다.")

            // 일부 기기 SAF 구현체는 MIME 타입으로 .md 확장자를 중복 추가할 수 있어 보정
            val created = root.createFile("text/markdown", fileName)
                ?: root.createFile("application/octet-stream", fileName)
                ?: throw IllegalStateException("파일 생성에 실패했습니다: $fileName")

            context.contentResolver.openOutputStream(created.uri, "wt")?.use { output ->
                output.write(content.toByteArray(Charsets.UTF_8))
                output.flush()
            } ?: throw IllegalStateException("파일 출력 스트림을 열 수 없습니다.")

            created.uri.toString()
        }
    }
}
