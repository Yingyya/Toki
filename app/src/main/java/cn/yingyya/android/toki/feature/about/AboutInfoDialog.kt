package cn.yingyya.android.toki.feature.about

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.yingyya.android.toki.R
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal enum class AboutInfoDialogType {
    Faq,
    Privacy,
}

private data class AboutDialogContent(
    @StringRes val titleRes: Int,
    @StringRes val summaryRes: Int,
    val sections: List<AboutDialogSection>,
)

private data class AboutDialogSection(
    @StringRes val titleRes: Int,
    @StringRes val bodyRes: Int,
)

@Composable
internal fun AboutInfoDialog(
    type: AboutInfoDialogType?,
    onDismissRequest: () -> Unit,
) {
    var displayedType by remember { mutableStateOf(type) }
    LaunchedEffect(type) {
        if (type != null) {
            displayedType = type
        }
    }

    val content = (type ?: displayedType)?.content()
    val title = if (content != null) {
        stringResource(content.titleRes)
    } else {
        null
    }
    val summary = if (content != null) {
        stringResource(content.summaryRes)
    } else {
        null
    }

    OverlayDialog(
        show = type != null,
        title = title,
        summary = summary,
        onDismissRequest = onDismissRequest,
    ) {
        content?.let {
            AboutInfoDialogContent(
                content = it,
                onDismissRequest = onDismissRequest,
            )
        }
    }
}

@Composable
private fun AboutInfoDialogContent(
    content: AboutDialogContent,
    onDismissRequest: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 400.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                content.sections.forEachIndexed { index, section ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(section.titleRes),
                            style = MiuixTheme.textStyles.body2.copy(
                                fontWeight = FontWeight.Medium,
                                lineHeight = 21.sp,
                            ),
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(section.bodyRes),
                            style = MiuixTheme.textStyles.body1.copy(
                                fontSize = 15.sp,
                                lineHeight = 23.sp,
                            ),
                            color = MiuixTheme.colorScheme.onSurfaceSecondary,
                        )
                    }
                    if (index != content.sections.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 14.dp),
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        TextButton(
            text = stringResource(R.string.common_close),
            onClick = onDismissRequest,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.textButtonColorsPrimary(),
        )
    }
}

private fun AboutInfoDialogType.content(): AboutDialogContent = when (this) {
    AboutInfoDialogType.Faq -> AboutDialogContent(
        titleRes = R.string.about_faq_title,
        summaryRes = R.string.about_faq_summary,
        sections = listOf(
            AboutDialogSection(
                titleRes = R.string.about_faq_totp_title,
                bodyRes = R.string.about_faq_totp_body,
            ),
            AboutDialogSection(
                titleRes = R.string.about_faq_hidden_codes_title,
                bodyRes = R.string.about_faq_hidden_codes_body,
            ),
            AboutDialogSection(
                titleRes = R.string.account_delete_title,
                bodyRes = R.string.about_faq_delete_account_body,
            ),
            AboutDialogSection(
                titleRes = R.string.about_faq_app_lock_title,
                bodyRes = R.string.about_faq_app_lock_body,
            ),
            AboutDialogSection(
                titleRes = R.string.about_faq_data_storage_title,
                bodyRes = R.string.about_faq_data_storage_body,
            ),
            AboutDialogSection(
                titleRes = R.string.about_faq_camera_title,
                bodyRes = R.string.about_faq_camera_body,
            ),
        ),
    )

    AboutInfoDialogType.Privacy -> AboutDialogContent(
        titleRes = R.string.about_privacy_dialog_title,
        summaryRes = R.string.about_privacy_summary,
        sections = listOf(
            AboutDialogSection(
                titleRes = R.string.about_privacy_local_storage_title,
                bodyRes = R.string.about_privacy_local_storage_body,
            ),
            AboutDialogSection(
                titleRes = R.string.about_privacy_network_title,
                bodyRes = R.string.about_privacy_network_body,
            ),
            AboutDialogSection(
                titleRes = R.string.about_privacy_external_links_title,
                bodyRes = R.string.about_privacy_external_links_body,
            ),
            AboutDialogSection(
                titleRes = R.string.about_privacy_permissions_title,
                bodyRes = R.string.about_privacy_permissions_body,
            ),
            AboutDialogSection(
                titleRes = R.string.about_privacy_system_backup_title,
                bodyRes = R.string.about_privacy_system_backup_body,
            ),
            AboutDialogSection(
                titleRes = R.string.about_privacy_security_tip_title,
                bodyRes = R.string.about_privacy_security_tip_body,
            ),
            AboutDialogSection(
                titleRes = R.string.about_privacy_contact_title,
                bodyRes = R.string.about_privacy_contact_body,
            ),
        ),
    )
}
