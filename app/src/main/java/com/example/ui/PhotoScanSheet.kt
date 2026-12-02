package com.example.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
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
    onAnalyzeImage: (Uri, ScannedTargetKind?, String) -> Unit,
    onConfirmSave: (ScannedEntryDraft) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }
    val context = LocalContext.current
    val strings = AppStrings.get(language)

    var pendingCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var lastImageUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var noticeMessage by remember { mutableStateOf<String?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            pendingCameraUri?.let { uri ->
                lastImageUri = uri
                noticeMessage = null
                onAnalyzeImage(uri, defaultHint, defaultBookId)
            }
        }
    }

    val launchCameraCapture = {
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
            launchCameraCapture()
        } else {
            noticeMessage = strings.cameraPermissionDenied
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            lastImageUri = uri
            noticeMessage = null
            onAnalyzeImage(uri, defaultHint, defaultBookId)
        }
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
                                onClick = { lastImageUri?.let { onAnalyzeImage(it, defaultHint, defaultBookId) } },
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Camera & Gallery Capture Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) launchCameraCapture() else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        enabled = scanState !is UiState.Loading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(52.dp).testTag("scan_camera_button")
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.takePhotoAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            galleryPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = scanState !is UiState.Loading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(52.dp).testTag("scan_gallery_button")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.pickFromGalleryAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (!noticeMessage.isNullOrBlank()) {
                    Text(
                        text = noticeMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (previewBitmap != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Image(
                            bitmap = previewBitmap.asImageBitmap(),
                            contentDescription = strings.scanPhotoAction,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 210.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .padding(6.dp)
                        )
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
                                    imageVector = Icons.Default.DocumentScanner,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Text(
                                text = strings.scanPhotoAction,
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
                                        onClick = { lastImageUri?.let { onAnalyzeImage(it, defaultHint, defaultBookId) } },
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

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().testTag("scan_preview_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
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

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Amount Field
            OutlinedTextField(
                value = amountInput,
                onValueChange = { raw ->
                    amountInput = raw
                    val parsed = PhotoScanAnalyzer.normalizeBanglaDigits(raw).trim().toDoubleOrNull() ?: 0.0
                    draft = draft.copy(amountBdt = CurrencyFormatter.toBdt(parsed.coerceAtLeast(0.0), currency))
                },
                label = { Text("${strings.amount} (${currency.symbol} ${currency.code})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("scan_amount_input")
            )

            // Title / Person / Customer Name
            val titleLabel = when (draft.targetKind) {
                ScannedTargetKind.SHOP, ScannedTargetKind.LOAN -> strings.personName
                ScannedTargetKind.BOOK_ENTRY -> if (language == AppLanguage.BN) "ব্যক্তি বা কাজের নাম" else "Customer / Entry Title"
                else -> strings.title
            }
            OutlinedTextField(
                value = draft.titleOrPerson,
                onValueChange = { draft = draft.copy(titleOrPerson = it) },
                label = { Text(titleLabel) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("scan_title_input")
            )

            // Payment Channel Selector
            if (draft.targetKind != ScannedTargetKind.SAVINGS) {
                Text(strings.channel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentChannel.entries.forEach { ch ->
                        FilterChip(
                            selected = draft.channel == ch,
                            onClick = { draft = draft.copy(channel = ch) },
                            label = { Text(if (language == AppLanguage.BN) ch.labelBn else ch.labelEn) }
                        )
                    }
                }
            }

            // Target-Specific Editable Fields
            when (draft.targetKind) {
                ScannedTargetKind.EXPENSE, ScannedTargetKind.INCOME -> {
                    val txType = if (draft.targetKind == ScannedTargetKind.INCOME) TxType.INCOME else TxType.EXPENSE
                    val matchingCats = categories.filter { it.txTypeEnum() == txType }
                    OutlinedTextField(
                        value = draft.category,
                        onValueChange = { draft = draft.copy(category = it) },
                        label = { Text(strings.category) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("scan_category_input")
                    )
                    if (matchingCats.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            matchingCats.take(8).forEach { cat ->
                                FilterChip(
                                    selected = draft.category.equals(cat.name, ignoreCase = true),
                                    onClick = { draft = draft.copy(category = cat.name) },
                                    label = { Text(cat.name, maxLines = 1) }
                                )
                            }
                        }
                    }
                }

                ScannedTargetKind.BUDGET -> {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BudgetType.entries.forEach { bt ->
                            FilterChip(
                                selected = draft.budgetType == bt,
                                onClick = { draft = draft.copy(budgetType = bt) },
                                label = { Text(if (language == AppLanguage.BN) bt.labelBn else bt.labelEn) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.scannedItemsLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        OutlinedButton(
                            onClick = {
                                draft = draft.copy(budgetItems = draft.budgetItems + ScannedBudgetRow())
                            },
                            modifier = Modifier.testTag("scan_add_budget_row")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.addRow)
                        }
                    }
                    draft.budgetItems.forEachIndexed { idx, row ->
                        ScannedBudgetItemRowEditor(
                            row = row,
                            currency = currency,
                            strings = strings,
                            onChange = { updated ->
                                val nextList = draft.budgetItems.toMutableList().apply { set(idx, updated) }
                                val nextTotal = nextList.sumOf { it.approxPriceBdt }
                                draft = draft.copy(
                                    budgetItems = nextList,
                                    amountBdt = if (nextTotal > 0.0) nextTotal else draft.amountBdt
                                )
                                if (nextTotal > 0.0) amountInput = formatEditableAmount(nextTotal, currency)
                            },
                            onRemove = {
                                val nextList = draft.budgetItems.toMutableList().apply { removeAt(idx) }
                                val nextTotal = nextList.sumOf { it.approxPriceBdt }
                                draft = draft.copy(budgetItems = nextList, amountBdt = nextTotal)
                                amountInput = formatEditableAmount(nextTotal, currency)
                            }
                        )
                    }
                }

                ScannedTargetKind.SHOP -> {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ShopEntryType.entries.forEach { st ->
                            FilterChip(
                                selected = draft.shopEntryType == st,
                                onClick = { draft = draft.copy(shopEntryType = st) },
                                label = { Text(if (language == AppLanguage.BN) st.labelBn else st.labelEn) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = draft.itemSummary,
                        onValueChange = { draft = draft.copy(itemSummary = it) },
                        label = { Text(strings.itemName) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draft.phone,
                        onValueChange = { draft = draft.copy(phone = it) },
                        label = { Text(strings.phoneNumber) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (draft.shopEntryType == ShopEntryType.DUE) {
                        OutlinedTextField(
                            value = dueDaysInput,
                            onValueChange = {
                                dueDaysInput = it
                                val days = PhotoScanAnalyzer.normalizeBanglaDigits(it).trim().toIntOrNull() ?: 3
                                draft = draft.copy(dueDaysFromNow = days.coerceIn(1, 3650))
                            },
                            label = { Text(strings.dueDaysLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                ScannedTargetKind.BOOK_ENTRY -> {
                    if (books.isNotEmpty()) {
                        Text(strings.targetBookLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        BookEntryType.entries.forEach { bt ->
                            FilterChip(
                                selected = draft.bookEntryType == bt,
                                onClick = { draft = draft.copy(bookEntryType = bt) },
                                label = { Text(if (language == AppLanguage.BN) bt.labelBn else bt.labelEn) }
                            )
                        }
                    }
                }

                ScannedTargetKind.LOAN -> {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LoanDirection.entries.forEach { dir ->
                            FilterChip(
                                selected = draft.loanDirection == dir,
                                onClick = { draft = draft.copy(loanDirection = dir) },
                                label = { Text(if (language == AppLanguage.BN) dir.labelBn else dir.labelEn) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = draft.phone,
                        onValueChange = { draft = draft.copy(phone = it) },
                        label = { Text(strings.phoneNumber) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = dueDaysInput,
                        onValueChange = {
                            dueDaysInput = it
                            val days = PhotoScanAnalyzer.normalizeBanglaDigits(it).trim().toIntOrNull() ?: 7
                            draft = draft.copy(dueDaysFromNow = days.coerceIn(1, 3650))
                        },
                        label = { Text(strings.dueDaysLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                ScannedTargetKind.SAVINGS -> {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SavingsCategory.entries.forEach { sc ->
                            FilterChip(
                                selected = draft.savingsCategory == sc,
                                onClick = { draft = draft.copy(savingsCategory = sc) },
                                label = { Text(if (language == AppLanguage.BN) sc.labelBn else sc.labelEn) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = draft.institution,
                        onValueChange = { draft = draft.copy(institution = it) },
                        label = { Text(if (language == AppLanguage.BN) "ব্যাংক / প্রতিষ্ঠান" else "Bank / Institution") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (draft.savingsCategory == SavingsCategory.GOLD || draft.goldQuantity > 0.0) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = goldQtyInput,
                                onValueChange = { raw ->
                                    goldQtyInput = raw
                                    val qty = PhotoScanAnalyzer.normalizeBanglaDigits(raw).trim().toDoubleOrNull() ?: 0.0
                                    draft = draft.copy(goldQuantity = qty.coerceAtLeast(0.0))
                                },
                                label = { Text(strings.goldQtyLabel) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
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

            OutlinedTextField(
                value = draft.note,
                onValueChange = { draft = draft.copy(note = it) },
                label = { Text(strings.note) },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("scan_note_input")
            )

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
private fun ScannedBudgetItemRowEditor(
    row: ScannedBudgetRow,
    currency: CurrencyCode,
    strings: com.example.util.LocalizedStrings,
    onChange: (ScannedBudgetRow) -> Unit,
    onRemove: () -> Unit
) {
    var priceText by remember(row.id) { mutableStateOf(formatEditableAmount(row.approxPriceBdt, currency)) }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = row.name,
                    onValueChange = { onChange(row.copy(name = it)) },
                    label = { Text(strings.itemName) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onRemove, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = row.quantity,
                    onValueChange = { onChange(row.copy(quantity = it)) },
                    label = { Text(strings.quantityOptional) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { raw ->
                        priceText = raw
                        val p = PhotoScanAnalyzer.normalizeBanglaDigits(raw).trim().toDoubleOrNull() ?: 0.0
                        onChange(row.copy(approxPriceBdt = CurrencyFormatter.toBdt(p.coerceAtLeast(0.0), currency)))
                    },
                    label = { Text("${strings.approxPrice} (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                )
            }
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
