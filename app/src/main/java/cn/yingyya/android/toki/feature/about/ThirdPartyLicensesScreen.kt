package cn.yingyya.android.toki.feature.about

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cn.yingyya.android.toki.R
import cn.yingyya.android.toki.core.ui.openUriSafely
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

@OptIn(ExperimentalScrollBarApi::class)
@Composable
fun ThirdPartyLicensesScreen(
    onBack: () -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.third_party_licenses_title),
                expandable = false,
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            rememberSymbolPainter(MiuixIcons.Symbol.Back),
                            contentDescription = stringResource(R.string.common_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        val contentPadding = remember(padding) {
            PaddingValues(
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding(),
            )
        }

        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = contentPadding,
                overscrollEffect = null,
            ) {
                items(
                    items = ThirdPartyLibraries,
                    key = { "${it.name}:${it.version}" },
                ) { library ->
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(top = 12.dp),
                    ) {
                        ArrowPreference(
                            title = library.name,
                            summary = "${library.version} · ${library.license}",
                            onClick = {
                                uriHandler.openUriSafely(library.website) {
                                    Toast.makeText(
                                        context,
                                        R.string.about_link_open_failed,
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                        )
                    }
                }
                item("trademark-notice") {
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(top = 12.dp),
                        insideMargin = PaddingValues(16.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.about_trademark_notice),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
                item {
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            VerticalScrollBar(
                adapter = rememberScrollBarAdapter(lazyListState),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight(),
                trackPadding = contentPadding,
                topAppBarScrollBehavior = scrollBehavior,
            )
        }
    }
}

private data class ThirdPartyLibrary(
    val name: String,
    val version: String,
    val license: String,
    val website: String,
)

private val ThirdPartyLibraries = listOf(
    ThirdPartyLibrary(
        name = "Kotlin",
        version = "2.5.0",
        license = "Apache-2.0",
        website = "https://kotlinlang.org/",
    ),
    ThirdPartyLibrary(
        name = "Compose Multiplatform",
        version = "1.13.0",
        license = "Apache-2.0",
        website = "https://github.com/JetBrains/compose-multiplatform",
    ),
    ThirdPartyLibrary(
        name = "kotlinx.coroutines",
        version = "1.11.0",
        license = "Apache-2.0",
        website = "https://github.com/Kotlin/kotlinx.coroutines",
    ),
    ThirdPartyLibrary(
        name = "kotlinx.serialization",
        version = "1.13.0",
        license = "Apache-2.0",
        website = "https://github.com/Kotlin/kotlinx.serialization",
    ),
    ThirdPartyLibrary(
        name = "AndroidX Core",
        version = "1.20.0",
        license = "Apache-2.0",
        website = "https://developer.android.com/jetpack/androidx/releases/core",
    ),
    ThirdPartyLibrary(
        name = "AndroidX SplashScreen",
        version = "1.2.0",
        license = "Apache-2.0",
        website = "https://developer.android.com/develop/ui/views/launch/splash-screen",
    ),
    ThirdPartyLibrary(
        name = "AndroidX Activity",
        version = "1.13.1",
        license = "Apache-2.0",
        website = "https://developer.android.com/jetpack/androidx/releases/activity",
    ),
    ThirdPartyLibrary(
        name = "AndroidX Lifecycle",
        version = "2.11.1",
        license = "Apache-2.0",
        website = "https://developer.android.com/jetpack/androidx/releases/lifecycle",
    ),
    ThirdPartyLibrary(
        name = "AndroidX Biometric",
        version = "1.4.0",
        license = "Apache-2.0",
        website = "https://developer.android.com/jetpack/androidx/releases/biometric",
    ),
    ThirdPartyLibrary(
        name = "AndroidX Fragment",
        version = "1.8.9",
        license = "Apache-2.0",
        website = "https://developer.android.com/jetpack/androidx/releases/fragment",
    ),
    ThirdPartyLibrary(
        name = "Jetpack Compose",
        version = "BOM 2026.12.00 (1.13.1)",
        license = "Apache-2.0",
        website = "https://developer.android.com/develop/ui/compose",
    ),
    ThirdPartyLibrary(
        name = "Dagger Hilt",
        version = "2.61",
        license = "Apache-2.0",
        website = "https://dagger.dev/hilt/",
    ),
    ThirdPartyLibrary(
        name = "AndroidX Hilt",
        version = "1.4.0",
        license = "Apache-2.0",
        website = "https://developer.android.com/jetpack/androidx/releases/hilt",
    ),
    ThirdPartyLibrary(
        name = "Miuix",
        version = "0.9.5-rc06",
        license = "Apache-2.0",
        website = "https://github.com/compose-miuix-ui/miuix",
    ),
    ThirdPartyLibrary(
        name = "AndroidX Room",
        version = "2.8.5",
        license = "Apache-2.0",
        website = "https://developer.android.com/jetpack/androidx/releases/room",
    ),
    ThirdPartyLibrary(
        name = "AndroidX CameraX",
        version = "1.7.0",
        license = "Apache-2.0",
        website = "https://developer.android.com/media/camera/camerax",
    ),
    ThirdPartyLibrary(
        name = "AndroidX DataStore",
        version = "1.3.0",
        license = "Apache-2.0",
        website = "https://developer.android.com/topic/libraries/architecture/datastore",
    ),
    ThirdPartyLibrary(
        name = "ML Kit Barcode Scanning",
        version = "17.3.0",
        license = "ML Kit Terms of Service",
        website = "https://developers.google.com/ml-kit/vision/barcode-scanning/android",
    ),
    ThirdPartyLibrary(
        name = "Coil",
        version = "3.7.0",
        license = "Apache-2.0",
        website = "https://github.com/coil-kt/coil",
    ),
    ThirdPartyLibrary(
        name = "MaterialKolor",
        version = "6.1.0",
        license = "MIT; Apache-2.0",
        website = "https://github.com/jordond/materialkolor",
    ),
    ThirdPartyLibrary(
        name = "Okio",
        version = "3.18.2",
        license = "Apache-2.0",
        website = "https://github.com/lysine-dev/okio/",
    ),
    ThirdPartyLibrary(
        name = "AndroidSVG",
        version = "1.4",
        license = "Apache-2.0",
        website = "https://github.com/BigBadaboom/androidsvg",
    ),
    ThirdPartyLibrary(
        name = "Accompanist DrawablePainter",
        version = "0.37.3",
        license = "Apache-2.0",
        website = "https://github.com/google/accompanist",
    ),
    ThirdPartyLibrary(
        name = "kotlinx.collections.immutable",
        version = "0.5.2",
        license = "Apache-2.0",
        website = "https://github.com/Kotlin/kotlinx.collections.immutable",
    ),
    ThirdPartyLibrary(
        name = "AndroidX AppCompat",
        version = "1.7.1",
        license = "Apache-2.0",
        website = "https://developer.android.com/jetpack/androidx/releases/appcompat",
    ),
    ThirdPartyLibrary(
        name = "AndroidX Media3",
        version = "1.9.0",
        license = "Apache-2.0",
        website = "https://developer.android.com/media/media3",
    ),
    ThirdPartyLibrary(
        name = "AndroidX SQLite",
        version = "2.6.2",
        license = "Apache-2.0",
        website = "https://developer.android.com/jetpack/androidx/releases/sqlite",
    ),
    ThirdPartyLibrary(
        name = "Google Guava",
        version = "33.3.1-android",
        license = "Apache-2.0",
        website = "https://github.com/google/guava",
    ),
)
