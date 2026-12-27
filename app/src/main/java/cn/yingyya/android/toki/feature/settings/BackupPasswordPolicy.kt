package cn.yingyya.android.toki.feature.settings

internal enum class BackupPasswordValidationIssue {
    TooShort,
    MissingRequiredCharacterTypes,
}

/**
 * 创建备份时使用的新密码强度规则。
 *
 * 强度校验只应用于导出新备份时的密码创建流程。导入已有备份时仅检查密码是否
 * 为空，以兼容旧版本生成的较短密码。
 */
internal object BackupPasswordPolicy {
    /**
     * 新备份密码允许的最短字符数。
     */
    const val MIN_LENGTH = 8

    /**
     * 返回新密码不满足强度规则时的原因。
     *
     * @param password 用户正在设置的备份密码。
     * @return 密码为空或满足规则时返回 `null`；否则返回对应的校验结果。
     */
    fun validationIssue(password: String): BackupPasswordValidationIssue? {
        if (password.isEmpty()) return null
        if (password.length < MIN_LENGTH) {
            return BackupPasswordValidationIssue.TooShort
        }
        if (password.none(Char::isLetter) || password.none(Char::isDigit)) {
            return BackupPasswordValidationIssue.MissingRequiredCharacterTypes
        }
        return null
    }

    /**
     * 判断当前输入是否可以确认。
     *
     * @param password 用户输入的密码。
     * @param confirmation 再次输入的确认密码。
     * @param requireConfirmation 是否为导出流程中新设密码。
     * @return 可以提交当前密码时返回 `true`。
     */
    fun canConfirm(
        password: String,
        confirmation: String,
        requireConfirmation: Boolean,
    ): Boolean {
        if (password.isEmpty()) return false
        if (!requireConfirmation) return true
        return validationIssue(password) == null && password == confirmation
    }
}
