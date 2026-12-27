package cn.yingyya.android.toki.feature.add

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Log
import android.view.Surface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.LifecycleEventEffect
import cn.yingyya.android.toki.R
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Flashlight
import top.yukonga.miuix.kmp.icon.symbol.IcReference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

internal enum class CameraPermissionUiState {
    Granted,
    Request,
    DeniedCanRequestAgain,
    DeniedOpenSettings,
}

internal fun resolveCameraPermissionUiState(
    granted: Boolean,
    hasRequestedPermission: Boolean,
    shouldShowRationale: Boolean,
): CameraPermissionUiState = when {
    granted -> CameraPermissionUiState.Granted
    !hasRequestedPermission -> CameraPermissionUiState.Request
    shouldShowRationale -> CameraPermissionUiState.DeniedCanRequestAgain
    else -> CameraPermissionUiState.DeniedOpenSettings
}

@SuppressLint("ConfigurationScreenWidthHeight")
@Composable
fun QRCodeAddPage(modifier: Modifier = Modifier, viewModel: AddAccountViewModel) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var granted by remember { mutableStateOf(context.hasCameraPermission()) }
    var hasRequestedPermission by rememberSaveable { mutableStateOf(false) }
    var shouldShowRationale by remember {
        mutableStateOf(activity.shouldShowCameraPermissionRationale())
    }
    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var showCameraError by remember { mutableStateOf(false) }
    var duplicateAccountDialogVisible by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        hasRequestedPermission = true
        granted = isGranted
        shouldShowRationale =
            !isGranted && activity.shouldShowCameraPermissionRationale()
    }
    val permissionUiState = resolveCameraPermissionUiState(
        granted = granted,
        hasRequestedPermission = hasRequestedPermission,
        shouldShowRationale = shouldShowRationale,
    )

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val wasGranted = granted
        granted = context.hasCameraPermission()
        if (granted) {
            shouldShowRationale = false
        } else {
            if (wasGranted) {
                hasRequestedPermission = true
            }
            shouldShowRationale = activity.shouldShowCameraPermissionRationale()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        PermissionGateContent(
            uiState = permissionUiState,
            onRequestPermission = {
                hasRequestedPermission = true
                permissionLauncher.launch(Manifest.permission.CAMERA)
            },
            onOpenSettings = {
                if (!context.openApplicationSettings()) {
                    Log.w(TAG, "Failed to open application settings.")
                }
            },
        ) {
            val scannerHeight = (
                LocalConfiguration.current.screenHeightDp.dp * 0.45f
            ).coerceIn(220.dp, 320.dp)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val scannerModifier = Modifier
                    .fillMaxWidth()
                    .height(scannerHeight)
                    .clip(RoundedCornerShape(16.dp))
                if (!showCameraError) {
                    QRCodeScanner(
                        modifier = scannerModifier,
                        isAnalysisPaused = duplicateAccountDialogVisible,
                        onQrCodeScanned = { rawValue, onScanComplete ->
                            viewModel.addQRCodeAccount(rawValue) { result ->
                                when (result) {
                                    QRCodeAddResult.Added -> {
                                        onScanComplete(true)
                                    }

                                    QRCodeAddResult.Duplicate -> {
                                        duplicateAccountDialogVisible = true
                                    }

                                    QRCodeAddResult.Failed -> {
                                        onScanComplete(false)
                                    }
                                }
                            }
                        },
                        onError = {
                            torchEnabled = false
                            hasFlashUnit = false
                            showCameraError = true
                        },
                        torchEnabled = torchEnabled,
                        onTorchAvailabilityChanged = {
                            hasFlashUnit = it
                        },
                    )
                } else {
                    CameraErrorPanel(
                        onRetry = {
                            showCameraError = false
                        },
                        modifier = scannerModifier,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        enabled = hasFlashUnit,
                        onClick = { torchEnabled = !torchEnabled },
                        modifier = Modifier.animateContentSize(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            )
                        )
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Flashlight),
                            contentDescription = stringResource(
                                if (torchEnabled) {
                                    R.string.camera_torch_turn_off
                                } else {
                                    R.string.camera_torch_turn_on
                                }
                            )
                        )

                        AnimatedVisibility(
                            visible = torchEnabled,
                            enter = expandHorizontally(
                                expandFrom = Alignment.Start,
                                animationSpec = tween(durationMillis = 220),
                            ) + fadeIn(animationSpec = tween(durationMillis = 180)),
                            exit = shrinkHorizontally(
                                shrinkTowards = Alignment.Start,
                                animationSpec = tween(durationMillis = 180),
                            ) + fadeOut(animationSpec = tween(durationMillis = 140))
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.camera_torch_on),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        DuplicateAccountDialog(
            show = duplicateAccountDialogVisible,
            onContinueRequest = {
                duplicateAccountDialogVisible = false
            },
        )
    }
}

@Composable
private fun CameraErrorPanel(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .background(
                color = MiuixTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.camera_unavailable_title),
                style = MiuixTheme.textStyles.title3,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.camera_error_message),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = onRetry,
            ) {
                Text(stringResource(R.string.common_retry))
            }
        }
    }
}

@Composable
private fun PermissionGateContent(
    uiState: CameraPermissionUiState,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    AnimatedContent(
        targetState = uiState, transitionSpec = {
            fadeIn(tween(200)) togetherWith fadeOut(tween(150))
        }, modifier = modifier.fillMaxSize()
    ) { permissionState ->
        if (permissionState == CameraPermissionUiState.Granted) {
            // 已授权时交给上层内容
            content()
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(MiuixTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.IcReference),
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = stringResource(R.string.camera_permission_title),
                        style = MiuixTheme.textStyles.title3,
                        color = MiuixTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = stringResource(
                            if (permissionState == CameraPermissionUiState.Request) {
                                R.string.camera_permission_summary
                            } else {
                                R.string.camera_permission_denied_summary
                            }
                        ),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(22.dp))

                    when (permissionState) {
                        CameraPermissionUiState.Request -> Button(
                            onClick = onRequestPermission,
                            modifier = Modifier.fillMaxWidth(0.65f)
                        ) {
                            Text(stringResource(R.string.camera_permission_grant))
                        }

                        CameraPermissionUiState.DeniedCanRequestAgain -> Column(
                            modifier = Modifier.fillMaxWidth(0.72f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = onRequestPermission,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.camera_permission_grant))
                            }
                            TextButton(
                                text = stringResource(
                                    R.string.camera_permission_open_settings
                                ),
                                onClick = onOpenSettings,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        CameraPermissionUiState.DeniedOpenSettings -> Button(
                            onClick = onOpenSettings,
                            modifier = Modifier.fillMaxWidth(0.72f)
                        ) {
                            Text(
                                stringResource(
                                    R.string.camera_permission_open_settings
                                )
                            )
                        }

                        else -> Unit
                    }
                }
            }
        }
    }
}

private fun Context.hasCameraPermission(): Boolean =
    ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.CAMERA,
    ) == PackageManager.PERMISSION_GRANTED

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun Activity?.shouldShowCameraPermissionRationale(): Boolean =
    this != null && ActivityCompat.shouldShowRequestPermissionRationale(
        this,
        Manifest.permission.CAMERA,
    )

private fun Context.openApplicationSettings(): Boolean = runCatching {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", packageName, null),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    startActivity(intent)
}.isSuccess

private const val TAG = "QRCodeScanner"

@Composable
private fun QRCodeScanner(
    modifier: Modifier = Modifier,
    isAnalysisPaused: Boolean = false,
    onQrCodeScanned: (String, (Boolean) -> Unit) -> Unit,
    onError: (Throwable) -> Unit,
    torchEnabled: Boolean = false,
    onTorchAvailabilityChanged: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // 获取最新的回调，避免 LaunchedEffect / DisposableEffect 持有旧的回调引用
    val currentOnQrCodeScanned by rememberUpdatedState(onQrCodeScanned)
    val currentOnError by rememberUpdatedState(onError)
    // 防止多个相机帧同时触发解析和写入
    val scanGate = remember { QRCodeScanGate() }
    val analysisPaused = remember { AtomicBoolean(isAnalysisPaused) }
    var wasAnalysisPaused by remember { mutableStateOf(isAnalysisPaused) }
    var previewView by remember {
        mutableStateOf<PreviewView?>(null)
    }
    // 保存当前绑定的 Camera 实例。
    var boundCamera by remember {
        mutableStateOf<Camera?>(null)
    }

// 获取最新的回调，避免持有旧引用。
    val currentOnTorchAvailabilityChanged by rememberUpdatedState(
        onTorchAvailabilityChanged
    )

    SideEffect {
        analysisPaused.set(isAnalysisPaused)
    }

    LaunchedEffect(isAnalysisPaused) {
        if (isAnalysisPaused) {
            scanGate.pause()
        } else if (wasAnalysisPaused) {
            scanGate.resume()
        }
        wasAnalysisPaused = isAnalysisPaused
    }

    DisposableEffect(lifecycleOwner, previewView) {
        // PreviewView 尚未创建，不需要初始化相机
        val view = previewView ?: return@DisposableEffect onDispose {}
        // 为本次相机生命周期创建独立的资源
        val scanner = BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build(),
        )
        // 图像分析线程
        val analysisExecutor = Executors.newSingleThreadExecutor()
        // 标记当前相机资源是否已经释放
        val isDisposed = AtomicBoolean(false)
        // 保存当前绑定的资源，方便精准解绑。
        var cameraProvider: ProcessCameraProvider? = null
        var preview: Preview? = null
        var analysis: ImageAnalysis? = null
        // CameraProvider 的异步获取与初始化
        val mainExecutor = ContextCompat.getMainExecutor(context)

        try {
            val future = ProcessCameraProvider.getInstance(context.applicationContext)

            future.addListener({
                // 如果组件已经销毁，不再初始化相机
                if (isDisposed.get()) {
                    return@addListener
                }

                try {
                    val provider = future.get()
                    cameraProvider = provider

                    // 获取当前屏幕旋转角度
                    val rotation = view.display?.rotation ?: Surface.ROTATION_0

                    // 相机预览
                    val previewUseCase =
                        Preview.Builder().setTargetRotation(rotation).build().also {
                            it.surfaceProvider = view.surfaceProvider
                        }

                    // 图像分析
                    val analysisUseCase =
                        ImageAnalysis.Builder().setTargetRotation(rotation)
                            .setBackpressureStrategy(
                                ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
                            ).build()

                    // 设置二维码分析器
                    analysisUseCase.setAnalyzer(analysisExecutor) { imageProxy ->

                        // 防止销毁之后继续处理图像
                        if (isDisposed.get()) {
                            imageProxy.close()
                            return@setAnalyzer
                        }

                        if (analysisPaused.get()) {
                            imageProxy.close()
                            return@setAnalyzer
                        }

                        processImageProxy(
                            scanner = scanner,
                            imageProxy = imageProxy,
                        ) { rawValue ->

                            // 同一时刻只允许一个识别结果进入解析流程，失败后由门闩重新开放
                            if (!isDisposed.get() && scanGate.tryStart()) {
                                currentOnQrCodeScanned(rawValue) { succeeded ->
                                    if (!isDisposed.get()) {
                                        scanGate.finish(succeeded)
                                    }
                                }
                            }
                        }
                    }

                    // 保存 UseCase，确保销毁时可以精准解绑
                    preview = previewUseCase
                    analysis = analysisUseCase

                    // 绑定生命周期并启动相机
                    // 绑定相机，并获取 Camera 实例。
                    val camera = provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        previewUseCase,
                        analysisUseCase,
                    )

// 保存 Camera，供后续控制闪光灯使用。
                    boundCamera = camera

// 判断当前相机是否具有闪光灯。
                    currentOnTorchAvailabilityChanged(
                        camera.cameraInfo.hasFlashUnit()
                    )
                } catch (exception: Exception) {
                    Log.e(TAG, "Failed to initialize camera.", exception)
                    if (!isDisposed.get()) {
                        currentOnError(exception)
                    }
                }
            }, mainExecutor)
        } catch (exception: Exception) {
            Log.e(TAG, "Failed to obtain camera provider.", exception)
            if (!isDisposed.get()) {
                currentOnError(exception)
            }
        }

        onDispose {
            // 首先标记为已销毁，阻止后续任务继续处理
            isDisposed.set(true)

            runCatching {
                boundCamera?.cameraControl?.enableTorch(false)
            }

            // 停止图像分析
            analysis?.clearAnalyzer()
            // 只解绑当前组件使用的 UseCase
            val provider = cameraProvider
            val previewUseCase = preview
            val analysisUseCase = analysis

            if (provider != null && previewUseCase != null && analysisUseCase != null) {
                runCatching {
                    provider.unbind(previewUseCase, analysisUseCase)
                }.onFailure {
                    Log.w(TAG, "Failed to unbind camera use cases.", it)
                }
            }

            // 释放 ML Kit 资源
            scanner.close()

            // 关闭分析线程
            analysisExecutor.shutdown()
        }
    }

    // 监听闪光灯状态变化。
    DisposableEffect(boundCamera, torchEnabled) {
        val camera = boundCamera

        // 相机尚未初始化，或者不支持闪光灯时，不执行操作。
        if (camera != null && camera.cameraInfo.hasFlashUnit()) {

            // 开启或关闭闪光灯。
            val future = camera.cameraControl.enableTorch(torchEnabled)

            future.addListener(
                {
                    runCatching {
                        // 获取执行结果，捕获控制失败的异常。
                        future.get()
                    }.onFailure { exception ->
                        val error = exception.cause ?: exception

                        Log.e(TAG, "Failed to control camera torch.", error)
                        currentOnError(error)
                    }
                },
                ContextCompat.getMainExecutor(context),
            )
        }

        onDispose {}
    }

    AndroidView(modifier = modifier, factory = { viewContext ->
        PreviewView(viewContext).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            previewView = this
        }
    }, update = { view ->
        if (previewView !== view) {
            previewView = view
        }
    })
}

@androidx.annotation.OptIn(ExperimentalGetImage::class)
private fun processImageProxy(
    scanner: BarcodeScanner,
    imageProxy: ImageProxy,
    onResult: (String) -> Unit,
) {
    // 防止同一个 ImageProxy 被重复关闭
    val isClosed = AtomicBoolean(false)

    fun closeImage() {
        if (isClosed.compareAndSet(false, true)) {
            imageProxy.close()
        }
    }

    try {
        // 获取 CameraX 的原始图像
        val mediaImage = imageProxy.image

        if (mediaImage == null) {
            closeImage()
            return
        }

        // 将相机图像转换为 ML Kit 所需要的 InputImage
        val inputImage = InputImage.fromMediaImage(
            mediaImage,
            imageProxy.imageInfo.rotationDegrees,
        )

        // 二维码识别
        scanner.process(inputImage).addOnSuccessListener { barcodes ->

            // 获取第一个有效的二维码内容
            val rawValue = barcodes.firstNotNullOfOrNull { barcode ->
                barcode.rawValue?.takeIf { it.isNotBlank() }
            }

            rawValue?.let(onResult)
        }.addOnFailureListener { exception ->
            Log.w(TAG, "QR code recognition failed.", exception)
        }.addOnCompleteListener {
            // 无论识别成功还是失败，都必须释放 ImageProxy
            closeImage()
        }
    } catch (exception: Exception) {
        // 处理图像转换或任务提交时的同步异常
        Log.e(TAG, "Failed to process camera image.", exception)
        closeImage()
    }
}
