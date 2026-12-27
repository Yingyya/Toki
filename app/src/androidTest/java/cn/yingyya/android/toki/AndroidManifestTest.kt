/**
 * 验证权限范围、可选相机能力、`.toki` 备份文件和 `otpauth://` 链接关联。
 */
package cn.yingyya.android.toki

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.pm.FeatureInfo
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.yingyya.android.toki.core.backup.BackupFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidManifestTest {
    @Test
    fun `manifest requests optional camera without network permission`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val requestedFlags = PackageManager.GET_PERMISSIONS or
            PackageManager.GET_CONFIGURATIONS
        val packageInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.PackageInfoFlags.of(
                requestedFlags.toLong(),
            ),
        )
        val permissions = packageInfo.requestedPermissions
            ?.toSet()
            .orEmpty()
        val cameraFeature = packageInfo.reqFeatures
            ?.firstOrNull { feature ->
                feature.name == PackageManager.FEATURE_CAMERA
            }

        assertEquals("cn.yingyya.android.toki", context.packageName)
        assertTrue(cameraFeature != null)
        assertEquals(
            0,
            cameraFeature!!.flags and FeatureInfo.FLAG_REQUIRED,
        )
        assertTrue(permissions.contains(Manifest.permission.CAMERA))
        assertFalse(
            permissions.contains(Manifest.permission.ACCESS_NETWORK_STATE),
        )
        assertFalse(permissions.contains(Manifest.permission.INTERNET))
    }

    @Test
    fun `toki backups open through the custom backup mime type`() {
        assertTrue(
            resolvesToMainActivity(
                uri = "content://com.example.provider/document/backup-data",
                mimeType = BackupFormat.MIME_TYPE,
            ),
        )
    }

    @Test
    fun `generic binary backups open by toki path suffix`() {
        assertTrue(
            resolvesToMainActivity(
                uri = "content://com.example.provider/document/" +
                    "primary%3ADownload%2Fbackup.toki",
                mimeType = BackupFormat.GENERIC_MIME_TYPE,
            ),
        )
    }

    @Test
    fun `opening without a mime type resolves by toki path suffix`() {
        assertTrue(
            resolvesToMainActivity(
                uri = "content://com.example.provider/document/backup.toki",
                mimeType = null,
            ),
        )
    }

    @Test
    fun `generic binary files without toki suffix are not claimed`() {
        assertFalse(
            resolvesToMainActivity(
                uri = "content://com.example.provider/document/photo.bin",
                mimeType = BackupFormat.GENERIC_MIME_TYPE,
            ),
        )
    }

    @Test
    fun `otpauth totp links resolve to main activity from browsers`() {
        assertTrue(
            resolvesToMainActivity(
                uri = "otpauth://totp/Example%3Aalice" +
                    "?secret=JBSWY3DPEHPK3PXP&issuer=Example",
                mimeType = null,
                browsable = true,
            ),
        )
    }

    @Test
    fun `unrelated web links are not claimed by the otpauth handler`() {
        assertFalse(
            resolvesToMainActivity(
                uri = "https://example.com/otpauth",
                mimeType = null,
                browsable = true,
            ),
        )
    }

    @Test
    fun `main activity handles new backups in a single task`() {
        val activityInfo = ApplicationProvider
            .getApplicationContext<Context>()
            .packageManager
            .getActivityInfo(
                android.content.ComponentName(
                    ApplicationProvider.getApplicationContext(),
                    MainActivity::class.java,
                ),
                0,
            )

        assertEquals(
            ActivityInfo.LAUNCH_SINGLE_TASK,
            activityInfo.launchMode,
        )
    }

    private fun resolvesToMainActivity(
        uri: String,
        mimeType: String?,
        browsable: Boolean = false,
    ): Boolean {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(uri), mimeType)
            addCategory(Intent.CATEGORY_DEFAULT)
            if (browsable) {
                addCategory(Intent.CATEGORY_BROWSABLE)
            }
        }
        val resolved = context.packageManager.queryIntentActivities(
            intent,
            PackageManager.ResolveInfoFlags.of(
                PackageManager.MATCH_DEFAULT_ONLY.toLong(),
            ),
        )
        return resolved.any { info ->
            info.activityInfo.name == MainActivity::class.java.name
        }
    }
}
