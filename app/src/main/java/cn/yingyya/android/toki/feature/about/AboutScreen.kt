package cn.yingyya.android.toki.feature.about

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.yingyya.android.toki.BuildConfig
import cn.yingyya.android.toki.R
import cn.yingyya.android.toki.core.ui.openUriSafely
import cn.yingyya.android.toki.feature.about.effect.BgEffectBackground
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext

private const val LogoSpacerKey = "logoSpacer"
private const val TokiContactUrl = "mailto:u@yingyya.cn"
private const val TokiRepositoryUrl = "https://github.com/Yingyya/Toki"
private const val MiuixRepositoryUrl = "https://github.com/compose-miuix-ui/miuix"

@Composable
fun AboutScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onOpenThirdPartyLicenses: () -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val scrollProgressState = remember(lazyListState) {
        derivedStateOf { calculateScrollProgress(lazyListState) }
    }
    val collapsed by remember(scrollProgressState) {
        derivedStateOf { scrollProgressState.value >= 1f }
    }
    val showTitle by remember(scrollProgressState) {
        derivedStateOf { scrollProgressState.value >= 0.45f }
    }
    val titleAlpha by animateFloatAsState(
        targetValue = if (showTitle) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "aboutTitleAlpha",
    )

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = stringResource(R.string.about_title),
                expandable = false,
                scrollBehavior = scrollBehavior,
                color = if (collapsed) MiuixTheme.colorScheme.surface else Color.Transparent,
                titleColor = MiuixTheme.colorScheme.onSurface.copy(alpha = titleAlpha),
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
        val layoutDirection = LocalLayoutDirection.current
        val topPadding = padding.calculateTopPadding()
        val bottomPadding = padding.calculateBottomPadding()
        val startPadding = padding.calculateStartPadding(layoutDirection)
        val endPadding = padding.calculateEndPadding(layoutDirection)
        val listContentPadding = remember(topPadding, bottomPadding, startPadding, endPadding) {
            object : PaddingValues {
                override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp =
                    startPadding

                override fun calculateTopPadding(): Dp = topPadding

                override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp =
                    endPadding

                override fun calculateBottomPadding(): Dp = 0.dp
            }
        }
        val logoContentPadding = remember(topPadding, startPadding, endPadding) {
            PaddingValues(
                start = startPadding,
                top = topPadding + 92.dp,
                end = endPadding,
                bottom = 0.dp,
            )
        }

        AboutContent(
            listContentPadding = listContentPadding,
            logoContentPadding = logoContentPadding,
            scrollPadding = PaddingValues(
                start = startPadding,
                top = topPadding,
                end = endPadding,
                bottom = bottomPadding,
            ),
            scrollBehavior = scrollBehavior,
            lazyListState = lazyListState,
            scrollProgress = { scrollProgressState.value },
            onOpenThirdPartyLicenses = onOpenThirdPartyLicenses,
        )
    }
}

@OptIn(ExperimentalScrollBarApi::class)
@Composable
private fun AboutContent(
    listContentPadding: PaddingValues,
    logoContentPadding: PaddingValues,
    scrollPadding: PaddingValues,
    scrollBehavior: ScrollBehavior,
    lazyListState: LazyListState,
    scrollProgress: () -> Float,
    onOpenThirdPartyLicenses: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val appName = stringResource(R.string.app_name)
    val logoHeightPx = remember { mutableIntStateOf(0) }
    var activeInfoDialog by remember { mutableStateOf<AboutInfoDialogType?>(null) }
    val topPadding = scrollPadding.calculateTopPadding()
    val bottomPadding = scrollPadding.calculateBottomPadding()

    BgEffectBackground(
        dynamicBackground = true,
        modifier = Modifier.fillMaxSize(),
        isFullSize = true,
        alpha = { (1f - scrollProgress()).coerceIn(0f, 1f) },
    ) {
        Layout(
            modifier = Modifier.fillMaxSize(),
            content = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(logoContentPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .graphicsLayer {
                                val logoProgress = ((scrollProgress() - 0.35f) / 0.15f)
                                    .coerceIn(0f, 1f)
                                val scale = 1f - logoProgress * 0.05f
                                alpha = 1f - logoProgress
                                scaleX = scale
                                scaleY = scale
                            }
                            .squircleSurface(Color.White, cornerRadius = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            modifier = Modifier.size(74.dp),
                            painter = painterResource(R.mipmap.ic_launcher_foreground),
                            contentDescription = null,
                        )
                    }
                    Text(
                        modifier = Modifier
                            .padding(top = 12.dp, bottom = 4.dp)
                            .graphicsLayer {
                                val nameProgress = ((scrollProgress() - 0.20f) / 0.15f)
                                    .coerceIn(0f, 1f)
                                val scale = 1f - nameProgress * 0.05f
                                alpha = 1f - nameProgress
                                scaleX = scale
                                scaleY = scale
                            },
                        text = appName,
                        color = MiuixTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold,
                        fontSize = 35.sp,
                    )
                    Text(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 5.dp)
                            .graphicsLayer {
                                val versionProgress = ((scrollProgress() - 0.05f) / 0.15f)
                                    .coerceIn(0f, 1f)
                                val scale = 1f - versionProgress * 0.05f
                                alpha = 1f - versionProgress
                                scaleX = scale
                                scaleY = scale
                            },
                        text = stringResource(R.string.about_tagline),
                        color = MiuixTheme.colorScheme.onSurfaceSecondary,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                val versionProgress = ((scrollProgress() - 0.05f) / 0.15f)
                                    .coerceIn(0f, 1f)
                                val scale = 1f - versionProgress * 0.05f
                                alpha = 1f - versionProgress
                                scaleX = scale
                                scaleY = scale
                            },
                        text = stringResource(
                            R.string.about_version_format,
                            BuildConfig.VERSION_NAME,
                            BuildConfig.VERSION_CODE,
                        ),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                    )
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = lazyListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(scrollBehavior.nestedScrollConnection),
                        contentPadding = listContentPadding,
                    ) {
                        item(key = LogoSpacerKey) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .layout { measurable, constraints ->
                                        val totalHeight = (
                                                logoHeightPx.intValue -
                                                        topPadding.roundToPx() +
                                                        126.dp.roundToPx()
                                                ).coerceAtLeast(0)
                                        val placeable = measurable.measure(
                                            constraints.copy(
                                                minHeight = totalHeight,
                                                maxHeight = totalHeight,
                                            ),
                                        )
                                        layout(placeable.width, placeable.height) {
                                            placeable.place(0, 0)
                                        }
                                    },
                            )
                        }

                        item(key = "about") {
                            Box {
                                Spacer(Modifier.fillParentMaxHeight())
                                Column(
                                    modifier = Modifier.padding(bottom = bottomPadding),
                                ) {
                                    Card(modifier = Modifier.padding(horizontal = 12.dp)) {
                                        AboutLinkPreference(
                                            titleRes = R.string.about_faq_title,
                                            valueRes = R.string.common_view,
                                            onClick = {
                                                activeInfoDialog = AboutInfoDialogType.Faq
                                            },
                                        )
                                        AboutLinkPreference(
                                            titleRes = R.string.about_privacy_title,
                                            valueRes = R.string.common_view,
                                            onClick = {
                                                activeInfoDialog = AboutInfoDialogType.Privacy
                                            },
                                        )
                                        AboutLinkPreference(
                                            titleRes = R.string.about_author_title,
                                            valueRes = R.string.about_value_email,
                                            onClick = {
                                                uriHandler.openUriSafely(TokiContactUrl) {
                                                    Toast.makeText(
                                                        context,
                                                        R.string.about_link_open_failed,
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                }
                                            },
                                        )
                                    }
                                    Card(
                                        modifier = Modifier
                                            .padding(horizontal = 12.dp)
                                            .padding(top = 12.dp),
                                    ) {
                                        AboutLinkPreference(
                                            titleRes = R.string.about_repository_title,
                                            valueRes = R.string.about_value_repository,
                                            onClick = {
                                                uriHandler.openUriSafely(TokiRepositoryUrl) {
                                                    Toast.makeText(
                                                        context,
                                                        R.string.about_link_open_failed,
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                }
                                            },
                                        )
                                        AboutLinkPreference(
                                            titleRes = R.string.about_ui_library_title,
                                            valueRes = R.string.about_value_miuix,
                                            onClick = {
                                                uriHandler.openUriSafely(MiuixRepositoryUrl) {
                                                    Toast.makeText(
                                                        context,
                                                        R.string.about_link_open_failed,
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                }
                                            },
                                        )
                                        AboutLinkPreference(
                                            titleRes = R.string.third_party_licenses_title,
                                            valueRes = R.string.common_view,
                                            onClick = onOpenThirdPartyLicenses,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                }
                            }
                        }
                    }

                    VerticalScrollBar(
                        adapter = rememberScrollBarAdapter(lazyListState),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight(),
                        trackPadding = scrollPadding,
                        topAppBarScrollBehavior = scrollBehavior,
                    )
                }
            },
        ) { measurables, constraints ->
            val relaxed = constraints.copy(minWidth = 0, minHeight = 0)
            val logoPlaceable = measurables[0].measure(relaxed)
            if (logoHeightPx.intValue != logoPlaceable.height) {
                logoHeightPx.intValue = logoPlaceable.height
            }
            val listPlaceable = measurables[1].measure(relaxed)
            val width = constraints.constrainWidth(maxOf(logoPlaceable.width, listPlaceable.width))
            val height =
                constraints.constrainHeight(maxOf(logoPlaceable.height, listPlaceable.height))
            layout(width, height) {
                logoPlaceable.placeRelative(0, 0)
                listPlaceable.placeRelative(0, 0)
            }
        }
    }

    AboutInfoDialog(
        type = activeInfoDialog,
        onDismissRequest = { activeInfoDialog = null },
    )
}

@Composable
private fun AboutLinkPreference(
    @StringRes titleRes: Int,
    @StringRes valueRes: Int,
    onClick: () -> Unit,
) {
    ArrowPreference(
        title = stringResource(titleRes),
        endActions = {
            Text(
                text = stringResource(valueRes),
                fontSize = MiuixTheme.textStyles.body2.fontSize,
                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        },
        onClick = onClick,
    )
}

private fun calculateScrollProgress(state: LazyListState): Float {
    if (state.firstVisibleItemIndex > 0) return 1f
    val spacer = state.layoutInfo.visibleItemsInfo.firstOrNull { it.key == LogoSpacerKey }
    if (spacer == null || spacer.size <= 0) return 0f
    return (state.firstVisibleItemScrollOffset.toFloat() / spacer.size).coerceIn(0f, 1f)
}
