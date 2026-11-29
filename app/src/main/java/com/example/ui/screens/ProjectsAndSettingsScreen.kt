package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.example.core.AppLanguage
import com.example.core.MidadMediaUtils
import com.example.core.PreviewQuality
import com.example.core.ThemeMode
import com.example.data.cloud.CloudSyncRepository
import com.example.data.cloud.GoogleSignInButton
import com.example.data.cloud.authStateFlow
import com.example.data.cloud.signOutUser
import com.example.designsystem.EmeraldPrimaryButton
import com.example.designsystem.GlassCard
import com.example.designsystem.GoldAccentBadge
import com.example.designsystem.MidadLogoMark
import com.example.domain.MidadProject
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorCrimson
import com.example.viewmodel.CloudSyncViewModel
import com.example.viewmodel.CloudUiState
import com.example.viewmodel.StudioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@OptIn(UnstableApi::class)
@Composable
fun ProjectsAndSettingsScreen(
    initialTab: Int,
    studioVm: StudioViewModel,
    cloudSyncRepo: CloudSyncRepository,
    onOpenEditor: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 4)) }
    val activeProjects by studioVm.activeProjects.collectAsStateWithLifecycle()
    val archivedProjects by studioVm.archivedProjects.collectAsStateWithLifecycle()
    val exportHistory by studioVm.exportHistory.collectAsStateWithLifecycle()
    val prefsState by studioVm.prefsState.collectAsStateWithLifecycle()
    val currentUser by Firebase.auth.authStateFlow().collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showArchived by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 8.dp) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("المشاريع") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("سجل التصدير") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("المزامنة السحابية") })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("الباقات") })
            Tab(selected = selectedTab == 4, onClick = { selectedTab = 4 }, text = { Text("الإعدادات وحول") })
        }

        when (selectedTab) {
            0 -> {
                val list = if (showArchived) archivedProjects else activeProjects
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = !showArchived, onClick = { showArchived = false }, label = { Text("النشطة (${activeProjects.size})") })
                            FilterChip(selected = showArchived, onClick = { showArchived = true }, label = { Text("الأرشيف (${archivedProjects.size})") })
                        }
                    }
                    if (list.isEmpty()) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text("لا توجد مشاريع في هذا القسم حالياً.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        items(list, key = { it.id }) { proj ->
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    studioVm.openProject(proj)
                                    onOpenEditor()
                                }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(proj.title, style = MaterialTheme.typography.titleMedium)
                                        Text("${proj.type.labelAr} • ${proj.aspectRatio.label} • ${MidadMediaUtils.formatDuration(proj.totalDurationMs)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { studioVm.duplicateProject(proj) }) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "تكرار", tint = ChampagneGold)
                                    }
                                    IconButton(onClick = { studioVm.archiveProject(proj.id, !proj.archived) }) {
                                        Icon(if (proj.archived) Icons.Default.Unarchive else Icons.Default.Archive, contentDescription = "أرشفة", tint = EmeraldPrimary)
                                    }
                                    IconButton(onClick = { studioVm.deleteProject(proj.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "حذف", tint = ErrorCrimson)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (exportHistory.isEmpty()) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text("لم يتم تصدير أي فيديو بعد.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        items(exportHistory, key = { it.id }) { item ->
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.projectTitle, style = MaterialTheme.typography.titleMedium)
                                        Text("${item.resolution} • ${item.fps}fps • ${item.codec} • ${MidadMediaUtils.formatFileSize(item.fileSizeBytes)}", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                                    }
                                    IconButton(onClick = { studioVm.shareExportedFile(item.outputPath) }) {
                                        Icon(Icons.Default.Share, contentDescription = "مشاركة", tint = EmeraldPrimary)
                                    }
                                    IconButton(onClick = { studioVm.deleteExportRecord(item.id, item.outputPath) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "حذف", tint = ErrorCrimson)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                val user = currentUser
                if (user == null) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = ChampagneGold) {
                                Text("المزامنة السحابية ومشاركة القوالب", style = MaterialTheme.typography.titleLarge, color = ChampagneGold)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "استمتع بكافة أدوات المونتاج محلياً دون الحاجة لحساب، أو سجل الدخول عبر Google لمزامنة مشاريعك وسجل التصدير ونشر القوالب.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Spacer(Modifier.height(12.dp))
                                GoogleSignInButton(
                                    onAuthSuccess = { authError = null },
                                    onAuthError = { authError = it },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (authError != null) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(authError!!, color = ErrorCrimson, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                } else {
                    // Strict auth-gated ViewModel lifecycle keyed by user.uid!
                    key(user.uid) {
                        val cloudVm = remember(user.uid) { CloudSyncViewModel(user.uid, cloudSyncRepo) }
                        CloudSyncAuthenticatedPanel(
                            userDisplayName = user.displayName ?: "Midad Creator",
                            userEmail = user.email.orEmpty(),
                            cloudVm = cloudVm,
                            studioVm = studioVm,
                            onOpenEditor = onOpenEditor
                        )
                    }
                }
            }

            3 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = EmeraldPrimary) {
                            GoldAccentBadge("خطة حالية: ${prefsState.activePlanCode}")
                            Spacer(Modifier.height(6.dp))
                            Text("بنية الاشتراكات الجاهزة لـ Google Play Billing", style = MaterialTheme.typography.titleMedium)
                            Text("جميع المحركات المحلية وFirebase AI Logic تعمل حالياً بالكامل للتجربة.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    item { SubscriptionTierCard("MIDAD FREE", "مجاني", "مونتاج متعدد المسارات، تصدير 1080p، 28 خطاً، استوديو القرآن الكريم.", EmeraldPrimary) }
                    item { SubscriptionTierCard("MIDAD PRO", "جاهز للربط التجاري", "تصدير 4K / 8K، استيراد وتصدير .CUBE 3D LUTs غير محدود، قوالب المجتمع.", ChampagneGold) }
                    item { SubscriptionTierCard("MIDAD AI", "جاهز للربط التجاري", "حصص موسعة لتوليد السيناريو والصور بالذكاء الاصطناعي والمزامنة السحابية.", EmeraldPrimary) }
                }
            }

            4 -> {
                val cacheBytes = remember { MidadMediaUtils.computeDirectorySizeBytes(MidadMediaUtils.getAudioCacheDir(context)) }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("المظهر (Theme)", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(ThemeMode.entries) { mode ->
                                    FilterChip(
                                        selected = prefsState.themeMode == mode,
                                        onClick = { scope.launch { studioVm.preferences.setThemeMode(mode) } },
                                        label = { Text(mode.labelAr) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text("اللغة واتجاه الواجهة (RTL / LTR)", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(AppLanguage.entries) { lang ->
                                    FilterChip(
                                        selected = prefsState.language == lang,
                                        onClick = { scope.launch { studioVm.preferences.setLanguage(lang) } },
                                        label = { Text(lang.label) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text("جودة المعاينة", style = MaterialTheme.typography.titleMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(PreviewQuality.entries) { q ->
                                    FilterChip(
                                        selected = prefsState.previewQuality == q,
                                        onClick = { scope.launch { studioVm.preferences.setPreviewQuality(q) } },
                                        label = { Text(q.labelAr) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text("الحفظ التلقائي للمشاريع", style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = prefsState.autoSaveEnabled, onCheckedChange = { scope.launch { studioVm.preferences.setAutoSave(it) } })
                            }
                            Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text("موافقة معالجة الذكاء الاصطناعي السحابي", style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = prefsState.aiCloudConsentAccepted, onCheckedChange = { scope.launch { studioVm.preferences.setAiCloudConsent(it) } })
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = { studioVm.clearTemporaryCache() }, modifier = Modifier.fillMaxWidth()) {
                                Text("تنظيف الذاكرة المؤقتة (${MidadMediaUtils.formatFileSize(cacheBytes)})")
                            }
                        }
                    }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = ChampagneGold.copy(alpha = 0.6f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                MidadLogoMark(size = 52.dp)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text("MIDAD STUDIO – مِداد ستوديو", style = MaterialTheme.typography.titleLarge, color = ChampagneGold)
                                    Text("اصنع رؤيتك... واترك الإبداع يتحدث", style = MaterialTheme.typography.bodyMedium, color = EmeraldPrimary)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("المبرمج والمطور: جمعه العجاج – Gumah Alajaj", style = MaterialTheme.typography.titleMedium)
                            Text("الإصدار 1.0 • مبني بـ Kotlin، Jetpack Compose، Media3 Transformer، وFirebase.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun CloudSyncAuthenticatedPanel(
    userDisplayName: String,
    userEmail: String,
    cloudVm: CloudSyncViewModel,
    studioVm: StudioViewModel,
    onOpenEditor: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credManager = remember(context) { CredentialManager.create(context) }
    val cloudProjectsState by cloudVm.cloudProjectsState.collectAsStateWithLifecycle()
    val sharedTemplatesState by cloudVm.sharedTemplatesState.collectAsStateWithLifecycle()
    val actionMsg by cloudVm.actionMessage.collectAsStateWithLifecycle()
    val currentProject by studioVm.currentProject.collectAsStateWithLifecycle()
    var collabUid by remember { mutableStateOf("") }
    var confirmDeleteDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = EmeraldPrimary) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(userDisplayName, style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                        Text(userEmail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(onClick = { signOutUser(credManager, scope) }) {
                        Icon(Icons.Default.Logout, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("خروج")
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = collabUid, onValueChange = { collabUid = it }, label = { Text("معرّف متعاون (اختياري للمشاركة)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                EmeraldPrimaryButton(
                    text = "نسخ احتياطي للمشروع الحالي سحابياً",
                    icon = Icons.Default.CloudUpload,
                    onClick = { cloudVm.backupProject(currentProject, collabUid) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "cloud_backup_current_button"
                )
            }
        }

        if (actionMsg != null) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = ChampagneGold) {
                    Text(actionMsg!!, color = ChampagneGold)
                }
            }
        }

        item { Text("مشاريعي السحابية", style = MaterialTheme.typography.titleMedium) }
        when (val st = cloudProjectsState) {
            is CloudUiState.Loading -> item { CircularProgressIndicator(modifier = Modifier.size(22.dp)) }
            is CloudUiState.Error -> item { Text(st.message, color = ErrorCrimson) }
            is CloudUiState.Success -> {
                if (st.data.isEmpty()) {
                    item { Text("لا توجد مشاريع محفوظة سحابياً بعد.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                } else {
                    items(st.data, key = { it.id }) { rec ->
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rec.title, style = MaterialTheme.typography.titleMedium)
                                    Text("${rec.projectType} • ${rec.aspectRatio}", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                                }
                                OutlinedButton(onClick = {
                                    val decoded = runCatching {
                                        Json { ignoreUnknownKeys = true }.decodeFromString<MidadProject>(rec.timelineJson)
                                    }.getOrNull()
                                    if (decoded != null) {
                                        studioVm.openProject(decoded)
                                        onOpenEditor()
                                    }
                                }) {
                                    Text("فتح")
                                }
                                IconButton(onClick = { cloudVm.deleteCloudProject(rec.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "حذف سحابي", tint = ErrorCrimson)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("قوالب المجتمع السحابية", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(onClick = {
                    val jsonStr = Json { encodeDefaults = true }.encodeToString(currentProject)
                    cloudVm.publishTemplateToCommunity(currentProject.title, currentProject.type.name, "قالب مشترك من مِداد", currentProject.aspectRatio.label, jsonStr)
                }) {
                    Text("نشر مشروعي")
                }
            }
        }
        when (val st = sharedTemplatesState) {
            is CloudUiState.Loading -> item { CircularProgressIndicator(modifier = Modifier.size(20.dp)) }
            is CloudUiState.Error -> item { Text(st.message, color = ErrorCrimson) }
            is CloudUiState.Success -> {
                items(st.data, key = { it.id }) { tpl ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val decoded = runCatching {
                                Json { ignoreUnknownKeys = true }.decodeFromString<MidadProject>(tpl.templatePayloadJson)
                            }.getOrNull()
                            if (decoded != null) {
                                cloudVm.recordTemplateDownload(tpl.id)
                                studioVm.openProject(decoded)
                                onOpenEditor()
                            }
                        }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(tpl.title, style = MaterialTheme.typography.titleMedium)
                            Icon(Icons.Default.CloudDone, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                        }
                        Text("بواسطة ${tpl.authorName} • تنزيلات: ${tpl.downloadsCount}", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = { confirmDeleteDialog = true }, modifier = Modifier.fillMaxWidth()) {
                Text("حذف الحساب والبيانات السحابية", color = ErrorCrimson)
            }
        }
    }

    if (confirmDeleteDialog) {
        AlertDialog(
            onDismissRequest = { confirmDeleteDialog = false },
            title = { Text("تأكيد حذف الحساب السحابي") },
            text = { Text("سيتم حذف ملفك ومشاريعك المحفوظة في السحابة نهائياً (تبقى المشاريع المحلية على جهازك).") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteDialog = false
                    cloudVm.deleteCloudAccount {}
                }) { Text("حذف نهائي", color = ErrorCrimson) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun SubscriptionTierCard(title: String, badge: String, desc: String, accent: androidx.compose.ui.graphics.Color) {
    GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = accent.copy(alpha = 0.5f)) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = accent)
            GoldAccentBadge(badge)
        }
        Spacer(Modifier.height(6.dp))
        Text(desc, style = MaterialTheme.typography.bodyMedium)
    }
}
