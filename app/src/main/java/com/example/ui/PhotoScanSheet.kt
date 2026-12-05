package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.LensOcrResult
import com.example.data.PhotoScanAnalyzer
import com.example.data.ScannedBudgetRow
import com.example.data.ScannedEntryDraft
import com.example.data.ScannedTargetKind
import com.example.model.AccountBook
import com.example.model.AppLanguage
import com.example.model.BookEntryType
import com.example.model.BudgetType
import com.example.model.CategoryItem
import com.example.model.CurrencyCode
import com.example.model.GoldUnit
import com.example.model.LoanDirection
import com.example.model.PaymentChannel
import com.example.model.SavingsCategory
import com.example.model.ShopEntryType
import com.example.model.TxType
import com.example.model.UiState
import com.example.util.AppStrings
import com.example.util.CurrencyFormatter
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PhotoScanSheet(
    language: AppLanguage,
    currency: CurrencyCode,
    categories: List<CategoryItem>,
    books: List<AccountBook>,
    defaultHint: ScannedTargetKind? = null,
    defaultBookId: String = "",
    scanState: UiState<ScannedEntryDraft>?,
    previewBitmap: Bitmap?,
    ocrResult: LensOcrResult? = null,
    aiWarning: String? = null,
    onAnalyzeImage: (Uri, ScannedTargetKind?, String, Boolean) -> Unit,
    onConfirmSave: (ScannedEntryDraft) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val strings = AppStrings.get(language)

    var showLensCamera by rememberSaveable { mutableStateOf(false) }
    var autoCropEnabled by rememberSaveable { mutableStateOf(false) }
    var pendingCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var lastImageUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var noticeMessage by remember { mutableStateOf<String?>(null) }
    var copiedBlockHint by remember { mutableStateOf<String?>(null) }
    var showLensOverlayBoxes by rememberSaveable { mutableStateOf(true) }
    var ocrCardExpanded by rememberSaveable { mutableStateOf(false) }

    BackHandler {
        if (showLensCamera) {
            showLensCamera = false
        } else {
            onDismiss()
        }
    }

    val handleIncomingUri: (Uri, Boolean) -> Unit = { uri, crop ->
        if (isReadableNonEmptyUri(context, uri)) {
            lastImageUri = uri
            noticeMessage = null
            copiedBlockHint = null
            onAnalyzeImage(uri, defaultHint, defaultBookId, crop)
        } else {
            noticeMessage = if (language == AppLanguage.BN) {
                "ছবিটি পড়া যায়নি বা ফাইলটি খালি। অনুগ্রহ করে আবার চেষ্টা করুন।"
            } else {
                "Could not read the selected image or the captured file was empty."
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            pendingCameraUri?.let { uri ->
                showLensCamera = false
                val crop = autoCropEnabled
                autoCropEnabled = false
                handleIncomingUri(uri, crop)
            }
        }
    }

    val launchSystemCameraCapture: () -> Unit = {
        try {
            val uri = createTempScanUri(context)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } catch (e: Exception) {
            noticeMessage = e.localizedMessage ?: "Camera is unavailable on this device."
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            noticeMessage = null
            showLensCamera = true
        } else {
            noticeMessage = strings.cameraPermissionDenied
        }
    }

    val openAutoCropScanner: () -> Unit = {
        autoCropEnabled = true
        val hasPerm = ContextCompat.checkSelfPermission(
            context, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            noticeMessage = null
            showLensCamera = true
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val legacyGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            showLensCamera = false
            val crop = autoCropEnabled
            autoCropEnabled = false
            handleIncomingUri(uri, crop)
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            showLensCamera = false
            val crop = autoCropEnabled
            autoCropEnabled = false
            handleIncomingUri(uri, crop)
        }
    }

    val launchGalleryPicker: () -> Unit = {
        try {
            galleryPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        } catch (_: Exception) {
            runCatching { legacyGalleryLauncher.launch("image/*") }
                .onFailure { err ->
                    noticeMessage = err.localizedMessage ?: "Gallery picker is unavailable."
                }
        }
    }

    if (showLensCamera) {
        GoogleLensCameraOverlay(
            language = language,
            autoCropEnabled = autoCropEnabled,
            onToggleAutoCrop = { autoCropEnabled = !autoCropEnabled },
            onCapturedUri = { uri ->
                showLensCamera = false
                val crop = autoCropEnabled
                autoCropEnabled = false
                handleIncomingUri(uri, crop)
            },
            onPickGallery = {
                launchGalleryPicker()
            },
            onOpenSystemCamera = {
                showLensCamera = false
                launchSystemCameraCapture()
            },
            onDismiss = {
                showLensCamera = false
                autoCropEnabled = false
            }
        )
        return
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .blockBackgroundTouches()
            .statusBarsPadding()
            .navigationBarsPadding(),
        color = MaterialTheme.colorScheme.background
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    navigationIcon = {
                        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel)
                        }
                    },
                    title = {
                        Column {
                            Text(
                                strings.scanPhotoAction,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                strings.scanPhotoSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        if (lastImageUri != null && scanState !is UiState.Loading) {
                            IconButton(
                                onClick = { lastImageUri?.let { onAnalyzeImage(it, defaultHint, defaultBookId, false) } },
                                modifier = Modifier.size(48.dp).testTag("rescan_photo_button")
                            ) {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = strings.rescanAction,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Google Lens Camera, Auto-Crop Doc Scanner & Gallery Capture Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            autoCropEnabled = false
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                noticeMessage = null
                                showLensCamera = true
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        enabled = scanState !is UiState.Loading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(52.dp).testTag("scan_camera_button")
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (language == AppLanguage.BN) "লেন্স ক্যামেরা" else "Lens Camera",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            autoCropEnabled = false
                            launchGalleryPicker()
                        },
                        enabled = scanState !is UiState.Loading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(52.dp).testTag("scan_gallery_button")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.pickFromGalleryAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                // Secondary quick actions: In-App Doc Auto-Crop & System Camera
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = openAutoCropScanner,
                        enabled = scanState !is UiState.Loading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("scan_doc_crop_button")
                    ) {
                        Icon(Icons.Default.CropFree, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (language == AppLanguage.BN) "ডকুমেন্ট অটো-ক্রপ" else "Doc Auto-Crop",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            autoCropEnabled = false
                            launchSystemCameraCapture()
                        },
                        enabled = scanState !is UiState.Loading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("scan_system_camera_button")
                    ) {
                        Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (language == AppLanguage.BN) "সিস্টেম ক্যামেরা" else "System Camera",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (!noticeMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = noticeMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (previewBitmap != null) {
                    val bitmapAspect = remember(previewBitmap) {
                        (previewBitmap.width.toFloat() / previewBitmap.height.toFloat().coerceAtLeast(1f))
                            .coerceIn(0.45f, 2.2f)
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 140.dp, max = 260.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .widthIn(max = maxWidth)
                                        .aspectRatio(bitmapAspect, matchHeightConstraintsFirst = true)
                                        .clip(RoundedCornerShape(12.dp))
                                        .pointerInput(ocrResult, showLensOverlayBoxes) {
                                            detectTapGestures { offset ->
                                                val blocks = ocrResult?.blocks.orEmpty()
                                                if (!showLensOverlayBoxes || blocks.isEmpty()) return@detectTapGestures
                                                val normX = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                                                val normY = (offset.y / size.height.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                                                val hit = blocks.firstOrNull { b ->
                                                    normX in b.rect.left..b.rect.right &&
                                                        normY in b.rect.top..b.rect.bottom
                                                }
                                                if (hit != null) {
                                                    clipboard.setText(AnnotatedString(hit.text))
                                                    copiedBlockHint = hit.text
                                                }
                                            }
                                        }
                                ) {
                                    Image(
                                        bitmap = previewBitmap.asImageBitmap(),
                                        contentDescription = strings.scanPhotoAction,
                                        contentScale = ContentScale.FillBounds,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    val blocks = ocrResult?.blocks.orEmpty()
                                    if (showLensOverlayBoxes && blocks.isNotEmpty()) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            blocks.forEach { block ->
                                                val bx = block.rect.left * size.width
                                                val by = block.rect.top * size.height
                                                val bw = ((block.rect.right - block.rect.left) * size.width).coerceAtLeast(6f)
                                                val bh = ((block.rect.bottom - block.rect.top) * size.height).coerceAtLeast(6f)
                                                drawRoundRect(
                                                    color = Color(0x3838BDF8),
                                                    topLeft = Offset(bx, by),
                                                    size = Size(bw, bh),
                                                    cornerRadius = CornerRadius(6f, 6f)
                                                )
                                                drawRoundRect(
                                                    color = Color(0xCC0284C7),
                                                    topLeft = Offset(bx, by),
                                                    size = Size(bw, bh),
                                                    cornerRadius = CornerRadius(6f, 6f),
                                                    style = Stroke(width = 2f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (!ocrResult?.blocks.isNullOrEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (copiedBlockHint != null) {
                                            (if (language == AppLanguage.BN) "কপি হয়েছে: " else "Copied: ") +
                                                copiedBlockHint!!.replace("\n", " ").take(45)
                                        } else {
                                            if (language == AppLanguage.BN) {
                                                "টেক্সট কপি করতে হাইলাইট বক্সে ট্যাপ করুন"
                                            } else {
                                                "Tap any Lens text box to copy text"
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = { showLensOverlayBoxes = !showLensOverlayBoxes },
                                        modifier = Modifier.height(36.dp)
                                    ) {
                                        Icon(
                                            if (showLensOverlayBoxes) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            if (language == AppLanguage.BN) {
                                                if (showLensOverlayBoxes) "বক্স লুকান" else "বক্স দেখান"
                                            } else {
                                                if (showLensOverlayBoxes) "Hide Boxes" else "Show Boxes"
                                            },
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (scanState == null) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CropFree,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Text(
                                text = if (language == AppLanguage.BN) "গুগল লেন্স স্টাইল স্মার্ট স্ক্যান" else "Google Lens-Style Smart Scan",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.scanPromptHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Cloud AI warning banner (shown honestly if Cloud AI fell back to On-Device Lens OCR)
                if (!aiWarning.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth().testTag("scan_ai_warning_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (language == AppLanguage.BN) {
                                        "অন-ডিভাইস লেন্স ওসিআর ব্যবহৃত হয়েছে (ক্লাউড AI সতর্কতা)"
                                    } else {
                                        "Using On-Device Lens OCR (Cloud AI Warning)"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            Text(
                                text = aiWarning,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            if (lastImageUri != null && scanState !is UiState.Loading) {
                                TextButton(
                                    onClick = { lastImageUri?.let { onAnalyzeImage(it, defaultHint, defaultBookId, false) } },
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (language == AppLanguage.BN) "ক্লাউড AI আবার চেষ্টা করুন" else "Retry Cloud AI")
                                }
                            }
                        }
                    }
                }

                // Raw Extracted Google Lens Text Inspector Card
                if (ocrResult != null && ocrResult.fullText.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth().testTag("lens_ocr_text_card")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { ocrCardExpanded = !ocrCardExpanded },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Default.CropFree,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (language == AppLanguage.BN) {
                                            "শনাক্তকৃত টেক্সট (${ocrResult.lines.size} লাইন)"
                                        } else {
                                            "Lens Detected Text (${ocrResult.lines.size} lines)"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(ocrResult.fullText))
                                        copiedBlockHint = ocrResult.fullText.take(40)
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        Icons.Default.ContentCopy,
                                        contentDescription = "Copy all text",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Icon(
                                    if (ocrCardExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null
                                )
                            }
                            if (ocrCardExpanded) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                                Text(
                                    text = ocrResult.fullText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                when (scanState) {
                    is UiState.Loading -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    strings.scanningImageLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    is UiState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = scanState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                if (lastImageUri != null) {
                                    OutlinedButton(
                                        onClick = { lastImageUri?.let { onAnalyzeImage(it, defaultHint, defaultBookId, false) } },
                                        modifier = Modifier.testTag("retry_scan_button")
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.rescanAction)
                                    }
                                }
                            }
                        }
                    }

                    is UiState.Success -> {
                        EditableScannedDraftPreview(
                            initialDraft = scanState.data,
                            language = language,
                            currency = currency,
                            categories = categories,
                            books = books,
                            onConfirmSave = onConfirmSave
                        )
                    }

                    null -> Unit
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditableScannedDraftPreview(
    initialDraft: ScannedEntryDraft,
    language: AppLanguage,
    currency: CurrencyCode,
    categories: List<CategoryItem>,
    books: List<AccountBook>,
    onConfirmSave: (ScannedEntryDraft) -> Unit
) {
    val strings = AppStrings.get(language)
    var draft by remember(initialDraft) { mutableStateOf(initialDraft) }
    var amountInput by remember(initialDraft) {
        mutableStateOf(formatEditableAmount(initialDraft.amountBdt, currency))
    }
    var dueDaysInput by remember(initialDraft) { mutableStateOf(initialDraft.dueDaysFromNow.toString()) }
    var goldQtyInput by remember(initialDraft) {
        mutableStateOf(if (initialDraft.goldQuantity > 0.0) String.format(Locale.US, "%.2f", initialDraft.goldQuantity) else "")
    }

    val activeBookId = remember(draft.bookId, books) {
        draft.bookId.takeIf { id -> id.isNotBlank() && books.any { it.id == id } }
            ?: books.firstOrNull { !it.archived }?.id
            ?: ""
    }

    val effectiveItems = remember(draft.budgetItems) { draft.budgetItems }
    val itemsTotalBdt = remember(effectiveItems) { effectiveItems.sumOf { it.approxPriceBdt } }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().testTag("scan_preview_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.scanPreviewTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = draft.detectedLanguage.ifBlank { "EN/BN" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (draft.detectedSummary.isNotBlank()) {
                Text(
                    text = draft.detectedSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Target Type Switcher
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ScannedTargetKind.entries.forEach { kind ->
                    FilterChip(
                        selected = draft.targetKind == kind,
                        onClick = { draft = draft.copy(targetKind = kind) },
                        label = { Text(if (language == AppLanguage.BN) kind.labelBn else kind.labelEn, maxLines = 1) },
                        modifier = Modifier.testTag("scan_target_chip_${kind.name}")
                    )
                }
            }

            // Tabular Key-Value Summary Grid (matching Budget Table aesthetic)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth().testTag("scan_summary_table")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ScanSummaryTableHeader(language = language)

                    // Row 1: Amount
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ScanFieldTableRow(
                        label = "${strings.amount} (${currency.symbol})",
                        alternate = false
                    ) {
                        ScanTableCellInput(
                            value = amountInput,
                            placeholder = "0",
                            keyboardType = KeyboardType.Decimal,
                            onValueChange = { raw ->
                                amountInput = raw
                                val parsed = PhotoScanAnalyzer.normalizeBanglaDigits(raw).trim().toDoubleOrNull() ?: 0.0
                                draft = draft.copy(amountBdt = CurrencyFormatter.toBdt(parsed.coerceAtLeast(0.0), currency))
                            },
                            modifier = Modifier.fillMaxWidth().testTag("scan_amount_input")
                        )
                    }

                    // Row 2: Title / Person / Customer
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val titleLabel = when (draft.targetKind) {
                        ScannedTargetKind.SHOP, ScannedTargetKind.LOAN -> strings.personName
                        ScannedTargetKind.BOOK_ENTRY -> if (language == AppLanguage.BN) "ব্যক্তি / কাজ" else "Person / Title"
                        else -> strings.title
                    }
                    ScanFieldTableRow(label = titleLabel, alternate = true) {
                        ScanTableCellInput(
                            value = draft.titleOrPerson,
                            placeholder = titleLabel,
                            onValueChange = { draft = draft.copy(titleOrPerson = it) },
                            modifier = Modifier.fillMaxWidth().testTag("scan_title_input")
                        )
                    }

                    // Row 3: Channel
                    if (draft.targetKind != ScannedTargetKind.SAVINGS) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ScanFieldTableRow(label = strings.channel, alternate = false) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PaymentChannel.entries.forEach { ch ->
                                    FilterChip(
                                        selected = draft.channel == ch,
                                        onClick = { draft = draft.copy(channel = ch) },
                                        label = { Text(if (language == AppLanguage.BN) ch.labelBn else ch.labelEn, maxLines = 1) }
                                    )
                                }
                            }
                        }
                    }

                    // Row 4+: Target-specific tabular rows
                    when (draft.targetKind) {
                        ScannedTargetKind.EXPENSE, ScannedTargetKind.INCOME -> {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            val txType = if (draft.targetKind == ScannedTargetKind.INCOME) TxType.INCOME else TxType.EXPENSE
                            val matchingCats = categories.filter { it.txTypeEnum() == txType }
                            ScanFieldTableRow(label = strings.category, alternate = true) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    ScanTableCellInput(
                                        value = draft.category,
                                        placeholder = strings.category,
                                        onValueChange = { draft = draft.copy(category = it) },
                                        modifier = Modifier.fillMaxWidth().testTag("scan_category_input")
                                    )
                                    if (matchingCats.isNotEmpty()) {
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            matchingCats.take(6).forEach { cat ->
                                                FilterChip(
                                                    selected = draft.category.equals(cat.name, ignoreCase = true),
                                                    onClick = { draft = draft.copy(category = cat.name) },
                                                    label = { Text(cat.name, maxLines = 1) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        ScannedTargetKind.BUDGET -> {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ScanFieldTableRow(
                                label = if (language == AppLanguage.BN) "ধরন" else "Budget Type",
                                alternate = true
                            ) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    BudgetType.entries.forEach { bt ->
                                        FilterChip(
                                            selected = draft.budgetType == bt,
                                            onClick = { draft = draft.copy(budgetType = bt) },
                                            label = { Text(if (language == AppLanguage.BN) bt.labelBn else bt.labelEn, maxLines = 1) }
                                        )
                                    }
                                }
                            }
                        }

                        ScannedTargetKind.SHOP -> {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ScanFieldTableRow(label = if (language == AppLanguage.BN) "ধরন" else "Type", alternate = true) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ShopEntryType.entries.forEach { st ->
                                        FilterChip(
                                            selected = draft.shopEntryType == st,
                                            onClick = { draft = draft.copy(shopEntryType = st) },
                                            label = { Text(if (language == AppLanguage.BN) st.labelBn else st.labelEn, maxLines = 1) }
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ScanFieldTableRow(label = strings.itemName, alternate = false) {
                                ScanTableCellInput(
                                    value = draft.itemSummary,
                                    placeholder = strings.itemName,
                                    onValueChange = { draft = draft.copy(itemSummary = it) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ScanFieldTableRow(label = strings.phoneNumber, alternate = true) {
                                ScanTableCellInput(
                                    value = draft.phone,
                                    placeholder = strings.phoneNumber,
                                    keyboardType = KeyboardType.Phone,
                                    onValueChange = { draft = draft.copy(phone = it) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (draft.shopEntryType == ShopEntryType.DUE) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                ScanFieldTableRow(label = strings.dueDaysLabel, alternate = false) {
                                    ScanTableCellInput(
                                        value = dueDaysInput,
                                        placeholder = "3",
                                        keyboardType = KeyboardType.Number,
                                        onValueChange = {
                                            dueDaysInput = it
                                            val days = PhotoScanAnalyzer.normalizeBanglaDigits(it).trim().toIntOrNull() ?: 3
                                            draft = draft.copy(dueDaysFromNow = days.coerceIn(1, 3650))
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        ScannedTargetKind.BOOK_ENTRY -> {
                            if (books.isNotEmpty()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                ScanFieldTableRow(label = strings.targetBookLabel, alternate = true) {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        books.filter { !it.archived }.forEach { book ->
                                            FilterChip(
                                                selected = activeBookId == book.id,
                                                onClick = { draft = draft.copy(bookId = book.id) },
                                                label = { Text(book.name, maxLines = 1) }
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ScanFieldTableRow(label = if (language == AppLanguage.BN) "এন্ট্রি ধরন" else "Entry Type", alternate = false) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    BookEntryType.entries.forEach { bt ->
                                        FilterChip(
                                            selected = draft.bookEntryType == bt,
                                            onClick = { draft = draft.copy(bookEntryType = bt) },
                                            label = { Text(if (language == AppLanguage.BN) bt.labelBn else bt.labelEn, maxLines = 1) }
                                        )
                                    }
                                }
                            }
                        }

                        ScannedTargetKind.LOAN -> {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ScanFieldTableRow(label = if (language == AppLanguage.BN) "ধরন" else "Direction", alternate = true) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    LoanDirection.entries.forEach { dir ->
                                        FilterChip(
                                            selected = draft.loanDirection == dir,
                                            onClick = { draft = draft.copy(loanDirection = dir) },
                                            label = { Text(if (language == AppLanguage.BN) dir.labelBn else dir.labelEn, maxLines = 1) }
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ScanFieldTableRow(label = strings.phoneNumber, alternate = false) {
                                ScanTableCellInput(
                                    value = draft.phone,
                                    placeholder = strings.phoneNumber,
                                    keyboardType = KeyboardType.Phone,
                                    onValueChange = { draft = draft.copy(phone = it) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ScanFieldTableRow(label = strings.dueDaysLabel, alternate = true) {
                                ScanTableCellInput(
                                    value = dueDaysInput,
                                    placeholder = "7",
                                    keyboardType = KeyboardType.Number,
                                    onValueChange = {
                                        dueDaysInput = it
                                        val days = PhotoScanAnalyzer.normalizeBanglaDigits(it).trim().toIntOrNull() ?: 7
                                        draft = draft.copy(dueDaysFromNow = days.coerceIn(1, 3650))
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        ScannedTargetKind.SAVINGS -> {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ScanFieldTableRow(label = strings.category, alternate = false) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    SavingsCategory.entries.forEach { sc ->
                                        FilterChip(
                                            selected = draft.savingsCategory == sc,
                                            onClick = { draft = draft.copy(savingsCategory = sc) },
                                            label = { Text(if (language == AppLanguage.BN) sc.labelBn else sc.labelEn, maxLines = 1) }
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ScanFieldTableRow(
                                label = if (language == AppLanguage.BN) "প্রতিষ্ঠান" else "Institution",
                                alternate = true
                            ) {
                                ScanTableCellInput(
                                    value = draft.institution,
                                    placeholder = if (language == AppLanguage.BN) "ব্যাংক / প্রতিষ্ঠান" else "Bank / Institution",
                                    onValueChange = { draft = draft.copy(institution = it) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (draft.savingsCategory == SavingsCategory.GOLD || draft.goldQuantity > 0.0) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                ScanFieldTableRow(label = strings.goldQtyLabel, alternate = false) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        ScanTableCellInput(
                                            value = goldQtyInput,
                                            placeholder = "0.00",
                                            keyboardType = KeyboardType.Decimal,
                                            onValueChange = { raw ->
                                                goldQtyInput = raw
                                                val qty = PhotoScanAnalyzer.normalizeBanglaDigits(raw).trim().toDoubleOrNull() ?: 0.0
                                                draft = draft.copy(goldQuantity = qty.coerceAtLeast(0.0))
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            GoldUnit.entries.filter { it != GoldUnit.NONE }.forEach { gu ->
                                                FilterChip(
                                                    selected = draft.goldUnit == gu,
                                                    onClick = { draft = draft.copy(goldUnit = gu) },
                                                    label = { Text(if (language == AppLanguage.BN) gu.labelBn else gu.labelEn) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Final Summary Row: Note
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ScanFieldTableRow(label = strings.note, alternate = true) {
                        ScanTableCellInput(
                            value = draft.note,
                            placeholder = strings.note,
                            singleLine = false,
                            onValueChange = { draft = draft.copy(note = it) },
                            modifier = Modifier.fillMaxWidth().testTag("scan_note_input")
                        )
                    }
                }
            }

            // Excel-Style Scanned Line Items Table (matching BudgetEditorScreen)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.scannedItemsLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        draft = draft.copy(
                            budgetItems = draft.budgetItems + ScannedBudgetRow(
                                name = "",
                                quantity = "",
                                approxPriceBdt = 0.0,
                                category = draft.category.ifBlank { "Grocery" }
                            )
                        )
                    },
                    modifier = Modifier.testTag("scan_add_budget_row")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.addRow)
                }
            }

            if (effectiveItems.isNotEmpty() || draft.targetKind == ScannedTargetKind.BUDGET) {
                val rowsToDisplay = effectiveItems
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth().testTag("scan_items_excel_table")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Excel Table Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                                .padding(horizontal = 6.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "#",
                                Modifier.width(20.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = if (language == AppLanguage.BN) "আইটেম" else "Item",
                                modifier = Modifier.weight(1.75f).padding(end = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (language == AppLanguage.BN) "পরিমাণ" else "Qty",
                                modifier = Modifier.weight(0.85f).padding(end = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (language == AppLanguage.BN) "দাম (${currency.symbol})" else "Price (${currency.symbol})",
                                modifier = Modifier.weight(1.05f).padding(end = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(34.dp))
                        }

                        if (rowsToDisplay.isEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text(
                                text = if (language == AppLanguage.BN) {
                                    "আইটেম সারি যোগ করতে '+ নতুন সারি' চাপুন"
                                } else {
                                    "Tap '+ Add Row' to add line items"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(14.dp)
                            )
                        } else {
                            rowsToDisplay.forEachIndexed { idx, row ->
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                ScannedExcelItemRow(
                                    index = idx,
                                    row = row,
                                    currency = currency,
                                    strings = strings,
                                    onChange = { updated ->
                                        val nextList = draft.budgetItems.toMutableList().apply { set(idx, updated) }
                                        val nextTotal = nextList.sumOf { it.approxPriceBdt }
                                        draft = draft.copy(
                                            budgetItems = nextList,
                                            amountBdt = if (nextTotal > 0.0) nextTotal else draft.amountBdt,
                                            itemSummary = nextList.mapNotNull { it.name.trim().takeIf(String::isNotBlank) }
                                                .take(5).joinToString(", ")
                                        )
                                        if (nextTotal > 0.0) amountInput = formatEditableAmount(nextTotal, currency)
                                    },
                                    onRemove = {
                                        val nextList = draft.budgetItems.toMutableList().apply { removeAt(idx) }
                                        val nextTotal = nextList.sumOf { it.approxPriceBdt }
                                        draft = draft.copy(
                                            budgetItems = nextList,
                                            amountBdt = if (draft.targetKind == ScannedTargetKind.BUDGET || nextTotal > 0.0) nextTotal else draft.amountBdt,
                                            itemSummary = nextList.mapNotNull { it.name.trim().takeIf(String::isNotBlank) }
                                                .take(5).joinToString(", ")
                                        )
                                        if (draft.targetKind == ScannedTargetKind.BUDGET || nextTotal > 0.0) {
                                            amountInput = formatEditableAmount(nextTotal, currency)
                                        }
                                    }
                                )
                            }

                            // Table Total Footer
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (language == AppLanguage.BN) {
                                        "মোট (${rowsToDisplay.size} আইটেম)"
                                    } else {
                                        "Total (${rowsToDisplay.size} items)"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = CurrencyFormatter.format(
                                        if (itemsTotalBdt > 0.0) itemsTotalBdt else draft.amountBdt,
                                        currency
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = { onConfirmSave(draft.copy(bookId = activeBookId)) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("confirm_scan_save_button")
            ) {
                Icon(Icons.Default.Check, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.save, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ScanSummaryTableHeader(language: AppLanguage) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (language == AppLanguage.BN) "তথ্য" else "Field",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.weight(0.36f)
        )
        Text(
            text = if (language == AppLanguage.BN) "বিবরণ (এডিটযোগ্য)" else "Value (Editable)",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.weight(0.64f)
        )
    }
}

@Composable
private fun ScanFieldTableRow(
    label: String,
    alternate: Boolean,
    content: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (alternate) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                else MaterialTheme.colorScheme.surface
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.36f)
        )
        Box(modifier = Modifier.weight(0.64f)) {
            content()
        }
    }
}

@Composable
private fun ScanTableCellInput(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true
) {
    Box(
        modifier = modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            textStyle = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
            decorationBox = { inner ->
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                inner()
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ScannedExcelItemRow(
    index: Int,
    row: ScannedBudgetRow,
    currency: CurrencyCode,
    strings: com.example.util.LocalizedStrings,
    onChange: (ScannedBudgetRow) -> Unit,
    onRemove: () -> Unit
) {
    var priceText by remember(row.id) { mutableStateOf(formatEditableAmount(row.approxPriceBdt, currency)) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (index % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                else MaterialTheme.colorScheme.surface
            )
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${index + 1}",
            modifier = Modifier.width(20.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        ScanTableCellInput(
            value = row.name,
            placeholder = strings.itemName,
            onValueChange = { onChange(row.copy(name = it)) },
            modifier = Modifier.weight(1.75f).padding(end = 4.dp).testTag("scan_excel_item_name_$index")
        )
        ScanTableCellInput(
            value = row.quantity,
            placeholder = "Qty",
            onValueChange = { onChange(row.copy(quantity = it)) },
            modifier = Modifier.weight(0.85f).padding(end = 4.dp)
        )
        ScanTableCellInput(
            value = priceText,
            placeholder = "0",
            keyboardType = KeyboardType.Decimal,
            onValueChange = { raw ->
                priceText = raw
                val p = PhotoScanAnalyzer.normalizeBanglaDigits(raw).trim().toDoubleOrNull() ?: 0.0
                onChange(row.copy(approxPriceBdt = CurrencyFormatter.toBdt(p.coerceAtLeast(0.0), currency)))
            },
            modifier = Modifier.weight(1.05f).padding(end = 4.dp).testTag("scan_excel_item_price_$index")
        )
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onRemove)
                .testTag("scan_excel_item_delete_$index"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.DeleteOutline,
                contentDescription = strings.delete,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun formatEditableAmount(amountBdt: Double, currency: CurrencyCode): String {
    if (amountBdt <= 0.0) return ""
    val converted = CurrencyFormatter.fromBdt(amountBdt, currency)
    return if (converted % 1.0 == 0.0) {
        String.format(Locale.US, "%.0f", converted)
    } else {
        String.format(Locale.US, "%.2f", converted)
    }
}

private fun createTempScanUri(context: Context): Uri {
    val scanDir = File(context.cacheDir, "scans").apply { mkdirs() }
    val photoFile = File.createTempFile("scan_${System.currentTimeMillis()}_", ".jpg", scanDir)
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
}

private fun isReadableNonEmptyUri(context: Context, uri: Uri): Boolean {
    return runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val buf = ByteArray(16)
            stream.read(buf) > 0
        } ?: false
    }.getOrDefault(false)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
