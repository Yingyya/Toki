package cn.yingyya.android.toki.core.backup

/**
 * 标识创建或恢复 Toki 备份时可处理的失败类型。
 *
 * 界面层应将这些稳定错误码映射为用户可读的消息。异常消息仅用于诊断，
 * 绝不能包含密码、派生密钥、Salt、IV 或明文 TOTP 密钥。
 */
enum class BackupErrorCode {
    INVALID_FORMAT,
    UNSUPPORTED_VERSION,
    UNSUPPORTED_ALGORITHM,
    INVALID_KDF_PARAMETERS,
    INVALID_PASSWORD,
    CORRUPTED_DATA,
    INVALID_RECORD_LENGTH,
    RECORD_TOO_LARGE,
    FILE_TOO_LARGE,
    MISSING_END,
    UNSUPPORTED_RECORD_TYPE,
    INVALID_ACCOUNT_DATA,
    DUPLICATE_ACCOUNT,
    SECRET_UNREADABLE,
    FILE_ACCESS,
}

/**
 * 可安全传递给界面层的类型化备份异常。
 *
 * @property code 用于选择用户提示的稳定错误类别。
 * @property message 不包含敏感备份数据的诊断消息。
 * @property cause 便于调试而保留的可选底层异常。
 */
class BackupException(
    val code: BackupErrorCode,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
