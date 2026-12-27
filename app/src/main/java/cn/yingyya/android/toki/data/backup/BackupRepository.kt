package cn.yingyya.android.toki.data.backup

import android.net.Uri
import cn.yingyya.android.toki.core.backup.BackupImportResult
import java.io.InputStream
import java.io.OutputStream

interface BackupRepository {
    /**
     * 将全部账户导出到 SAF 文档 URI
     */
    suspend fun export(uri: Uri, password: CharArray)

    /**
     * 从 SAF 文档 URI 导入数据，并以原子方式替换账户
     */
    suspend fun import(uri: Uri, password: CharArray): BackupImportResult

    /**
     * 将全部账户以流式方式写入 [output]
     */
    suspend fun export(output: OutputStream, password: CharArray)

    /**
     * 从 [input] 校验并导入数据。
     *
     * 账户写入发生在同一个事务中，只有完整数据流（包括 END）全部通过认证后才会提交。
     */
    suspend fun import(input: InputStream, password: CharArray): BackupImportResult
}
