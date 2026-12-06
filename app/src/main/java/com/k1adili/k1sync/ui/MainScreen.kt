package com.k1adili.k1sync.ui

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.k1adili.k1sync.ServerState
import com.k1adili.k1sync.ServerStatus
import com.k1adili.k1sync.SyncService
import com.k1adili.k1sync.data.TransferStorage
import com.k1adili.k1sync.ui.theme.Spacing
import com.k1adili.k1sync.util.Diagnostics
import com.k1adili.k1sync.util.QrCode
import com.k1adili.k1sync.util.formatSize
import com.k1adili.k1sync.util.toPersianDigits
import kotlinx.coroutines.launch
import java.net.URLConnection

@Composable
fun MainScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val clipboard = LocalClipboardManager.current

    val status by ServerState.status.collectAsStateWithLifecycle()
    val files by viewModel.files.collectAsStateWithLifecycle()
    val pin by viewModel.pin.collectAsStateWithLifecycle()

    var diag by remember { mutableStateOf(Diagnostics.read()) }
    var showDiag by remember { mutableStateOf(false) }
    LaunchedEffect(status, files) { diag = Diagnostics.read() }

    var pendingExport by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbar.showSnackbar(it) }
    }

    fun startServer() {
        ContextCompat.startForegroundService(context, Intent(context, SyncService::class.java))
    }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { startServer() } // با یا بدون مجوز اعلان، سرویس شروع می‌شود

    val pickFiles = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents(),
    ) { uris -> viewModel.importFiles(uris) }

    val saveAs = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*"),
    ) { uri ->
        val name = pendingExport
        pendingExport = null
        if (uri != null && name != null) viewModel.exportTo(name, uri)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { inner ->
        LazyColumn(
            modifier = Modifier.padding(inner),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            item {
                Text("K1 Sync", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "انتقال فایل بین گوشی و کامپیوتر در شبکهٔ محلی",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (diag.isNotBlank()) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    ) {
                        Column(modifier = Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                            Text("یک خطا ثبت شده است.", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                                FilledTonalButton(onClick = { showDiag = true }) { Text("نمایش گزارش", maxLines = 1) }
                                TextButton(onClick = { Diagnostics.clear(); diag = "" }) { Text("پاک‌کردن", maxLines = 1) }
                            }
                        }
                    }
                }
            }

            item {
                ServerCard(
                    status = status,
                    onToggle = {
                        if (status is ServerStatus.Running) {
                            context.stopService(Intent(context, SyncService::class.java))
                        } else if (Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                            != PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            startServer()
                        }
                    },
                    onCopy = { url ->
                        clipboard.setText(AnnotatedString(url))
                        scope.launch { snackbar.showSnackbar("آدرس کپی شد.") }
                    },
                    onShare = { url -> shareText(context, url) },
                )
            }

            item {
                PinCard(pin = pin, running = status is ServerStatus.Running, onChange = viewModel::setPin)
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("پوشهٔ انتقال", style = MaterialTheme.typography.titleLarge)
                    FilledTonalButton(onClick = {
                        runCatching { pickFiles.launch("*/*") }
                            .onFailure { Diagnostics.log("picker", it) }
                    }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(Spacing.s))
                        Text("افزودن فایل", maxLines = 1)
                    }
                }
            }

            if (files.isEmpty()) {
                item {
                    Text(
                        "هنوز فایلی نیست. فایل‌های ارسالی از کامپیوتر اینجا می‌آیند و برای ارسال به کامپیوتر، با «افزودن فایل» اینجا بگذارید.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(files, key = { it.name }) { item ->
                    FileRow(
                        item = item,
                        onSaveAs = {
                            pendingExport = item.name
                            saveAs.launch(item.name)
                        },
                        onShare = { shareFile(context, item.name) },
                        onDelete = { pendingDelete = item.name },
                    )
                }
            }

            item { Footer() }
        }
    }

    if (showDiag) {
        AlertDialog(
            onDismissRequest = { showDiag = false },
            title = { Text("گزارش خطا") },
            text = {
                SelectionContainer {
                    Text(
                        diag.takeLast(4000),
                        modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            textDirection = TextDirection.Ltr,
                            textAlign = TextAlign.Left,
                        ),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(diag))
                    scope.launch { snackbar.showSnackbar("کپی شد.") }
                }) { Text("کپی") }
            },
            dismissButton = { TextButton(onClick = { showDiag = false }) { Text("بستن") } },
        )
    }

    pendingDelete?.let { name ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("حذف فایل") },
            text = { Text("«$name» از پوشهٔ انتقال حذف شود؟") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(name)
                    pendingDelete = null
                }) { Text("حذف", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("انصراف") } },
        )
    }
}

@Composable
private fun ServerCard(
    status: ServerStatus,
    onToggle: () -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
) {
    val running = status as? ServerStatus.Running
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (running != null) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Text(
                if (running != null) "اشتراک‌گذاری روشن است" else "اشتراک‌گذاری خاموش است",
                style = MaterialTheme.typography.titleLarge,
            )
            if (status is ServerStatus.Failed) {
                Text(status.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            if (running != null) {
                Text(
                    "این آدرس را در مرورگر کامپیوتر باز کنید. گوشی و کامپیوتر باید روی یک شبکه باشند.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                SelectionContainer {
                    Text(
                        running.url,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(Spacing.m),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            textDirection = TextDirection.Ltr,
                            textAlign = TextAlign.Left,
                        ),
                    )
                }
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val qr = remember(running.url) { QrCode.create(running.url) }
                    Image(
                        bitmap = qr,
                        contentDescription = "QR آدرس",
                        modifier = Modifier
                            .size(200.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(Color.White)
                            .padding(Spacing.s),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    FilledTonalButton(
                        onClick = { onCopy(running.url) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(Spacing.s))
                        Text("کپی", maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = { onShare(running.url) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(Spacing.s))
                        Text("ارسال", maxLines = 1)
                    }
                }
                if (running.pinEnabled) {
                    Text("کد دسترسی (PIN) فعال است.", style = MaterialTheme.typography.bodySmall)
                } else {
                    Text(
                        "هر دستگاهی در این شبکه که آدرس کامل را داشته باشد می‌تواند وارد شود. برای شبکهٔ اشتراکی PIN بگذارید.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Button(
                onClick = onToggle,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                colors = if (running != null) ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ) else ButtonDefaults.buttonColors(),
            ) {
                Icon(
                    if (running != null) Icons.Default.Stop else Icons.Default.PlayArrow,
                    contentDescription = null,
                )
                Spacer(Modifier.width(Spacing.s))
                Text(if (running != null) "توقف" else "شروع اشتراک‌گذاری", maxLines = 1)
            }
        }
    }
}

@Composable
private fun PinCard(pin: String, running: Boolean, onChange: (String) -> Unit) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
    ) {
        Column(modifier = Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            OutlinedTextField(
                value = pin,
                onValueChange = onChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("کد دسترسی اختیاری (PIN)") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                supportingText = {
                    Text(
                        if (running) "تغییر از دفعهٔ بعدِ شروع اعمال می‌شود." else "خالی بگذارید تا خاموش باشد.",
                    )
                },
            )
        }
    }
}

@Composable
private fun FileRow(
    item: TransferStorage.Item,
    onSaveAs: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
    ) {
        Column(modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m)) {
            Text(
                item.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                formatSize(item.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                IconButton(onClick = onSaveAs) { Icon(Icons.Default.Save, contentDescription = "ذخیره در…") }
                IconButton(onClick = onShare) { Icon(Icons.Default.Share, contentDescription = "اشتراک‌گذاری") }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun Footer() {
    val context = LocalContext.current
    val version = remember { versionName(context) }
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalDivider(modifier = Modifier.padding(bottom = Spacing.m))
        Text("کیوان عدیلی", style = MaterialTheme.typography.labelLarge)
        Text(
            "نسخهٔ ${version.toPersianDigits().replace('.', '٫')}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, "ارسال آدرس").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private fun shareFile(context: Context, name: String) {
    val file = TransferStorage.resolve(TransferStorage.downloadDir(context), name) ?: return
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = URLConnection.guessContentTypeFromName(name) ?: "*/*"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(name, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "اشتراک‌گذاری فایل").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

@Suppress("DEPRECATION")
private fun versionName(context: Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
        .getOrNull().orEmpty()
