/**
 * 验证新备份密码的强度规则以及旧备份密码的导入兼容性。
 */
package cn.yingyya.android.toki.feature.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupPasswordPolicyTest {
    @Test
    fun `new password must be at least eight characters`() {
        assertEquals(
            BackupPasswordValidationIssue.TooShort,
            BackupPasswordPolicy.validationIssue("abc1234"),
        )
        assertFalse(
            BackupPasswordPolicy.canConfirm(
                password = "abc1234",
                confirmation = "abc1234",
                requireConfirmation = true,
            ),
        )
    }

    @Test
    fun `new password must contain both letters and digits`() {
        assertEquals(
            BackupPasswordValidationIssue.MissingRequiredCharacterTypes,
            BackupPasswordPolicy.validationIssue("abcdefgh"),
        )
        assertEquals(
            BackupPasswordValidationIssue.MissingRequiredCharacterTypes,
            BackupPasswordPolicy.validationIssue("12345678"),
        )
    }

    @Test
    fun `valid new password requires matching confirmation`() {
        assertNull(BackupPasswordPolicy.validationIssue("toki2026"))
        assertTrue(
            BackupPasswordPolicy.canConfirm(
                password = "toki2026",
                confirmation = "toki2026",
                requireConfirmation = true,
            ),
        )
        assertFalse(
            BackupPasswordPolicy.canConfirm(
                password = "toki2026",
                confirmation = "toki2027",
                requireConfirmation = true,
            ),
        )
    }

    @Test
    fun `importing legacy backup accepts any non empty password`() {
        assertTrue(
            BackupPasswordPolicy.canConfirm(
                password = "a",
                confirmation = "",
                requireConfirmation = false,
            ),
        )
        assertFalse(
            BackupPasswordPolicy.canConfirm(
                password = "",
                confirmation = "",
                requireConfirmation = false,
            ),
        )
    }
}
