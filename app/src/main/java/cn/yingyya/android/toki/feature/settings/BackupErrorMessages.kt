package cn.yingyya.android.toki.feature.settings

import androidx.annotation.StringRes
import cn.yingyya.android.toki.R
import cn.yingyya.android.toki.core.backup.BackupErrorCode
import cn.yingyya.android.toki.core.backup.BackupException

/**
 * 将备份错误码转换为可安全展示给用户的字符串资源。
 *
 * @return 与稳定错误码对应的用户提示，不包含密码或其他备份敏感信息。
 */
@StringRes
internal fun BackupException.toUserMessageRes(): Int =
    when (code) {
        BackupErrorCode.INVALID_FORMAT -> R.string.backup_error_invalid_format
        BackupErrorCode.UNSUPPORTED_VERSION -> R.string.backup_error_unsupported_version
        BackupErrorCode.UNSUPPORTED_ALGORITHM -> R.string.backup_error_unsupported_algorithm
        BackupErrorCode.INVALID_KDF_PARAMETERS -> R.string.backup_error_invalid_kdf_parameters
        BackupErrorCode.INVALID_PASSWORD -> R.string.backup_error_invalid_password
        BackupErrorCode.CORRUPTED_DATA -> R.string.backup_error_corrupted_data
        BackupErrorCode.INVALID_RECORD_LENGTH -> R.string.backup_error_invalid_record_length
        BackupErrorCode.RECORD_TOO_LARGE -> R.string.backup_error_record_too_large
        BackupErrorCode.FILE_TOO_LARGE -> R.string.backup_error_file_too_large
        BackupErrorCode.MISSING_END -> R.string.backup_error_missing_end
        BackupErrorCode.UNSUPPORTED_RECORD_TYPE -> R.string.backup_error_unsupported_record_type
        BackupErrorCode.INVALID_ACCOUNT_DATA -> R.string.backup_error_invalid_account_data
        BackupErrorCode.DUPLICATE_ACCOUNT -> R.string.backup_error_duplicate_account
        BackupErrorCode.SECRET_UNREADABLE -> R.string.backup_error_secret_unreadable
        BackupErrorCode.FILE_ACCESS -> R.string.backup_error_file_access
    }
