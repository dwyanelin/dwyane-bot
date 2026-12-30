package com.dwyanelin.voiceshortcuts.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.dwyanelin.voiceshortcuts.domain.model.AppSettings
import com.dwyanelin.voiceshortcuts.domain.model.ContactAlias
import com.dwyanelin.voiceshortcuts.domain.model.InstalledAppInfo
import com.dwyanelin.voiceshortcuts.domain.model.WebhookShortcut
import com.dwyanelin.voiceshortcuts.domain.nlu.AppAliasCatalog
import com.dwyanelin.voiceshortcuts.service.ApiKeyUiState
import com.dwyanelin.voiceshortcuts.ui.theme.ConfirmDestructiveDialog
import com.dwyanelin.voiceshortcuts.ui.theme.LocalVoiceShortcutsBrandColors
import com.dwyanelin.voiceshortcuts.ui.theme.VerifiedCredentialBanner
import java.util.UUID

@Composable
fun NotionIntegrationCard(
    notionTokenState: ApiKeyUiState,
    settings: AppSettings,
    onApplyToken: (String) -> Unit,
    onRemoveToken: () -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    onSaveTargets: (todoUrl: String, ideaUrl: String, feedbackMessage: String) -> Unit
) {
    val focusManager = LocalFocusManager.current
    var tokenDraft by remember { mutableStateOf("") }
    var tokenVisible by remember { mutableStateOf(false) }
    var todoUrlDraft by rememberSaveable(settings.notionTodoTarget) {
        mutableStateOf(settings.notionTodoTarget)
    }
    var ideaUrlDraft by rememberSaveable(settings.notionIdeaTarget) {
        mutableStateOf(settings.notionIdeaTarget)
    }
    val formState = remember(todoUrlDraft, ideaUrlDraft, settings.notionTodoTarget, settings.notionIdeaTarget) {
        SettingsFormValidation.evaluateNotionTargets(
            todoDraft = todoUrlDraft,
            ideaDraft = ideaUrlDraft,
            savedTodo = settings.notionTodoTarget,
            savedIdea = settings.notionIdeaTarget
        )
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Notion 官方 API 背景直寫（To-Do & 靈感）", fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "於 notion.so/profile/integrations 建立免費 Integration Token，" +
                    "並在目標頁面右上角「Connections」加入授權，開口說「打開 Notion 記錄去藥局的 To-Do」" +
                    "或「存靈感進 Notion…」即可 0.5 秒背景置頂寫入頁面最上方！（若目標為資料庫，建議於 Notion 設為依建立時間由新到舊排序）",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))

            AnimatedContent(
                targetState = notionTokenState.isApplied,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "notion_token_state"
            ) { applied ->
                if (applied) {
                    VerifiedCredentialBanner(
                        title = "Notion Token 已套用",
                        maskedValue = notionTokenState.maskedKey,
                        subtitle = "已由 Android Keystore 硬體加密鎖定",
                        removeContentDescription = "移除 Notion Token",
                        onRemove = {
                            tokenDraft = ""
                            onRemoveToken()
                        }
                    )
                } else {
                    NotionTokenInputForm(
                        draft = tokenDraft,
                        visible = tokenVisible,
                        isValidating = notionTokenState.isValidating,
                        errorMessage = notionTokenState.errorMessage,
                        onDraftChange = { tokenDraft = it },
                        onToggleVisibility = { tokenVisible = !tokenVisible },
                        onApply = { onApplyToken(tokenDraft) },
                        onOpenGetTokenPage = {
                            onOpenExternalUrl(ExternalBrowserLauncher.NOTION_INTEGRATIONS_URL)
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            NotionUrlField(
                value = todoUrlDraft,
                onValueChange = { todoUrlDraft = it },
                label = "To-Do 頁面或資料庫網址（自動辨識頁面／資料庫）",
                fieldState = formState.todo,
                imeAction = ImeAction.Next,
                onImeAction = { focusManager.moveFocus(FocusDirection.Down) }
            )
            Spacer(modifier = Modifier.height(8.dp))
            NotionUrlField(
                value = ideaUrlDraft,
                onValueChange = { ideaUrlDraft = it },
                label = "靈感筆記頁面或資料庫網址（選填，留空則共用 To-Do）",
                fieldState = formState.idea,
                imeAction = ImeAction.Done,
                onImeAction = {
                    focusManager.clearFocus()
                    if (formState.canSave) {
                        onSaveTargets(formState.todo.trimmed, formState.idea.trimmed, formState.savedFeedbackMessage)
                    }
                }
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = {
                    focusManager.clearFocus()
                    onSaveTargets(formState.todo.trimmed, formState.idea.trimmed, formState.savedFeedbackMessage)
                },
                enabled = formState.canSave,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (formState.isSynced) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(formState.buttonLabel)
            }
        }
    }
}

@Composable
private fun NotionUrlField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    fieldState: NotionUrlFieldState,
    imeAction: ImeAction,
    onImeAction: () -> Unit
) {
    val brandColors = LocalVoiceShortcutsBrandColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        singleLine = true,
        isError = fieldState.isInvalid,
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
        keyboardActions = KeyboardActions(
            onNext = { onImeAction() },
            onDone = { onImeAction() }
        ),
        label = { Text(label) },
        trailingIcon = when {
            fieldState.isInvalid -> {
                {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = "網址格式無效",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
            fieldState.isSaved -> {
                {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "已儲存目標網址",
                        tint = brandColors.statusGreen
                    )
                }
            }
            else -> null
        },
        supportingText = {
            Text(
                text = fieldState.supportingText,
                color = when {
                    fieldState.isInvalid -> MaterialTheme.colorScheme.error
                    fieldState.isSaved -> brandColors.statusGreen
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    )
}

@Composable
private fun NotionTokenInputForm(
    draft: String,
    visible: Boolean,
    isValidating: Boolean,
    errorMessage: String?,
    onDraftChange: (String) -> Unit,
    onToggleVisibility: () -> Unit,
    onApply: () -> Unit,
    onOpenGetTokenPage: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    Column {
        OutlinedButton(
            onClick = onOpenGetTokenPage,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("前往 Notion 建立 Integration Token")
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = draft,
            onValueChange = onDraftChange,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            singleLine = true,
            enabled = !isValidating,
            isError = errorMessage != null,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                    if (draft.isNotBlank() && !isValidating) {
                        onApply()
                    }
                }
            ),
            visualTransformation = if (visible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            label = { Text("貼上 Notion Internal Integration Token（ntn_...）") },
            supportingText = if (errorMessage != null) {
                { Text(text = errorMessage, color = MaterialTheme.colorScheme.error) }
            } else {
                null
            },
            trailingIcon = {
                IconButton(onClick = onToggleVisibility) {
                    Icon(
                        imageVector = if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (visible) "隱藏 Token" else "顯示 Token"
                    )
                }
            }
        )
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = onApply,
            enabled = draft.isNotBlank() && !isValidating,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            if (isValidating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("正在向 Notion 驗證 Token…")
            } else {
                Text("驗證並套用 Notion Token")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaDefaultsCard(
    settings: AppSettings,
    installedApps: List<InstalledAppInfo>,
    onSelectVideoPackage: (String, String) -> Unit,
    onSelectMusicPackage: (String, String) -> Unit
) {
    val videoApps = remember(installedApps) {
        AppAliasCatalog.detectInstalledVideoApps(installedApps)
    }
    val musicApps = remember(installedApps) {
        AppAliasCatalog.detectInstalledMusicApps(installedApps)
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("預設影音與音樂 App（支援 RVX / RVX Music）", fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "已自動掃描你手機上的影音／音樂 App；語音說「播放…」時優先開啟所選 App，也可隨時喊「用 RVX 播…」指定覆寫。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                "預設影片 App：",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (videoApps.isEmpty()) {
                Text(
                    text = "尚未偵測到已安裝的支援影片 App（支援 YouTube / RVX / ReVanced）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    videoApps.forEach { app ->
                        val selected = settings.defaultVideoPackage == app.packageName ||
                            (settings.defaultVideoPackage.isBlank() && app.packageName == "com.google.android.youtube")
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectVideoPackage(app.packageName, app.appName) },
                            label = { Text(app.appName) }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                "預設音樂 App：",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (musicApps.isEmpty()) {
                Text(
                    text = "尚未偵測到已安裝的支援音樂 App（支援 YouTube Music / RVX Music / ReVanced Music / Spotify）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    musicApps.forEach { app ->
                        val selected = settings.defaultMusicPackage == app.packageName ||
                            (
                                settings.defaultMusicPackage.isBlank() &&
                                    app.packageName == "com.google.android.apps.youtube.music"
                                )
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectMusicPackage(app.packageName, app.appName) },
                            label = { Text(app.appName) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WebhookShortcutsCard(
    webhooks: List<WebhookShortcut>,
    onSaveWebhooks: (List<WebhookShortcut>) -> Unit,
    onTestWebhook: (WebhookShortcut) -> Unit
) {
    val focusManager = LocalFocusManager.current
    var phraseDraft by rememberSaveable { mutableStateOf("") }
    var urlDraft by rememberSaveable { mutableStateOf("") }
    var pendingDeleteHook by remember { mutableStateOf<WebhookShortcut?>(null) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("智慧家電／自動化 Webhook 擴充介面", fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "預留給 Home Assistant、IFTTT、Make 或 n8n：綁定語音觸發詞與 Webhook 網址，說出口令即自動觸發。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))

            webhooks.forEach { hook ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "口令：${hook.triggerPhrase}", fontWeight = FontWeight.SemiBold)
                        Text(
                            text = hook.url,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    IconButton(onClick = { onTestWebhook(hook) }) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "測試觸發",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { pendingDeleteHook = hook }) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "刪除 Webhook",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            val submitWebhook = {
                if (phraseDraft.isNotBlank() && urlDraft.isNotBlank()) {
                    val added = WebhookShortcut(
                        id = UUID.randomUUID().toString(),
                        triggerPhrase = phraseDraft.trim(),
                        url = urlDraft.trim()
                    )
                    onSaveWebhooks(webhooks + added)
                    phraseDraft = ""
                    urlDraft = ""
                    focusManager.clearFocus()
                }
            }
            OutlinedTextField(
                value = phraseDraft,
                onValueChange = { phraseDraft = it },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                label = { Text("語音觸發口令（例如：開客廳冷氣）") }
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = urlDraft,
                onValueChange = { urlDraft = it },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (phraseDraft.isNotBlank() && urlDraft.isNotBlank()) {
                            submitWebhook()
                        } else {
                            focusManager.clearFocus()
                        }
                    }
                ),
                label = { Text("Webhook 網址（https://...）") }
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = submitWebhook,
                enabled = phraseDraft.isNotBlank() && urlDraft.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("新增 Webhook 捷徑")
            }
        }
    }

    val hookToDelete = pendingDeleteHook
    if (hookToDelete != null) {
        ConfirmDestructiveDialog(
            title = "刪除 Webhook 捷徑",
            message = "確定要刪除「${hookToDelete.triggerPhrase}」Webhook 捷徑嗎？此操作無法復原。",
            confirmLabel = "確認刪除",
            onConfirm = {
                onSaveWebhooks(webhooks.filterNot { it.id == hookToDelete.id })
                pendingDeleteHook = null
            },
            onDismiss = { pendingDeleteHook = null }
        )
    }
}

@Composable
fun ContactAliasesCard(aliases: List<ContactAlias>, onSaveAliases: (List<ContactAlias>) -> Unit) {
    val focusManager = LocalFocusManager.current
    var spokenDraft by rememberSaveable { mutableStateOf("") }
    var igDraft by rememberSaveable { mutableStateOf("") }
    var lineDraft by rememberSaveable { mutableStateOf("") }
    var pendingDeleteAlias by remember { mutableStateOf<ContactAlias?>(null) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("IG / LINE 常用聯絡人別名表", fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "把語音稱呼（例如 Stacy）對應到精準的 IG 帳號或 LINE 顯示名稱，喊「打開 IG 跟 Stacy 說我快到了」100% 不會搜錯人！",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))

            aliases.forEach { alias ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = alias.spokenName, fontWeight = FontWeight.SemiBold)
                        val detail = buildString {
                            if (alias.instagramHandle.isNotBlank()) {
                                append("IG: ${alias.instagramHandle}")
                            }
                            if (alias.instagramHandle.isNotBlank() && alias.lineDisplayName.isNotBlank()) {
                                append(" · ")
                            }
                            if (alias.lineDisplayName.isNotBlank()) {
                                append("LINE: ${alias.lineDisplayName}")
                            }
                        }.ifBlank { "使用原名稱搜尋" }
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { pendingDeleteAlias = alias }) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "刪除聯絡人別名",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            val submitContactAlias = {
                if (spokenDraft.isNotBlank() && (igDraft.isNotBlank() || lineDraft.isNotBlank())) {
                    val added = ContactAlias(
                        id = UUID.randomUUID().toString(),
                        spokenName = spokenDraft.trim(),
                        instagramHandle = igDraft.trim().removePrefix("@"),
                        lineDisplayName = lineDraft.trim()
                    )
                    onSaveAliases(aliases + added)
                    spokenDraft = ""
                    igDraft = ""
                    lineDraft = ""
                    focusManager.clearFocus()
                }
            }
            OutlinedTextField(
                value = spokenDraft,
                onValueChange = { spokenDraft = it },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                label = { Text("語音稱呼（例如：Stacy）") }
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = igDraft,
                onValueChange = { igDraft = it },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                label = { Text("IG 帳號或顯示名稱（例如：stacy_chen99）") }
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = lineDraft,
                onValueChange = { lineDraft = it },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (spokenDraft.isNotBlank() && (igDraft.isNotBlank() || lineDraft.isNotBlank())) {
                            submitContactAlias()
                        } else {
                            focusManager.clearFocus()
                        }
                    }
                ),
                label = { Text("LINE 顯示名稱（選填，例如：Stacy Lin）") }
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = submitContactAlias,
                enabled = spokenDraft.isNotBlank() && (igDraft.isNotBlank() || lineDraft.isNotBlank()),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("新增聯絡人對應")
            }
        }
    }

    val aliasToDelete = pendingDeleteAlias
    if (aliasToDelete != null) {
        ConfirmDestructiveDialog(
            title = "刪除聯絡人別名",
            message = "確定要刪除「${aliasToDelete.spokenName}」的聯絡人對應設定嗎？此操作無法復原。",
            confirmLabel = "確認刪除",
            onConfirm = {
                onSaveAliases(aliases.filterNot { it.id == aliasToDelete.id })
                pendingDeleteAlias = null
            },
            onDismiss = { pendingDeleteAlias = null }
        )
    }
}
