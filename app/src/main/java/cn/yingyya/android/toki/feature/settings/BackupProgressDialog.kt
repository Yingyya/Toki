package cn.yingyya.android.toki.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cn.yingyya.android.toki.R
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.overlay.OverlayDialog

enum class BackupOperation {
    Export,
    Import,
}

/**
 * 在执行备份任务期间展示不可误关闭的进度对话框。
 *
 * @param operation 当前正在执行的操作；传入 `null` 时隐藏对话框。
 */
@Composable
fun BackupProgressDialog(operation: BackupOperation?) {
    OverlayDialog(
        show = operation != null,
        title = when (operation) {
            BackupOperation.Export -> stringResource(R.string.backup_export_progress_title)
            BackupOperation.Import -> stringResource(R.string.backup_import_progress_title)
            null -> null
        },
        summary = when (operation) {
            BackupOperation.Export ->
                stringResource(R.string.backup_export_progress_summary)

            BackupOperation.Import ->
                stringResource(R.string.backup_import_progress_summary)

            null -> null
        },
        onDismissRequest = null,
        content = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                InfiniteProgressIndicator(
                    size = 28.dp
                )
            }
        }
    )
}
