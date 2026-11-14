package com.example.nullwave.ui.screen.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavController
import com.example.nullwave.R
import com.example.nullwave.nav.AccessibilityGuideRoute
import com.example.nullwave.nav.LanguageRoute
import com.example.nullwave.permissions.PermissionManager
import com.example.nullwave.ui.screen.wellbeing.FeatureHeader
import com.example.nullwave.ui.screen.wellbeing.FeatureScreen
import com.example.nullwave.ui.screen.wellbeing.WellbeingTab
import com.example.nullwave.ui.theme.OnboardingColors as C

private const val SUPPORT_EMAIL = "btlong2610@gmail.com"
private const val PRIVACY_URL = "https://tlongz5.github.io/nullwave/privacy-policy/"

@Composable
fun SettingsScreen(navController: NavController) {
    val context = LocalContext.current
    val permissionManager = remember(context) { PermissionManager(context) }
    var permissionsReady by remember { mutableStateOf(permissionManager.read().coreReady) }
    var showPrivacyDialog by rememberSaveable { mutableStateOf(false) }

    FeatureScreen(navController, selected = WellbeingTab.SETTINGS) {
        FeatureHeader(
            title = stringResource(R.string.settings_title),
            subtitle = stringResource(R.string.settings_subtitle),
            onBack = { navController.popBackStack() }
        )

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Section: Feedback & Support
            SettingsSectionHeader(stringResource(R.string.settings_section_feedback))
            SettingsCard {
                SettingsItem(
                    icon = Icons.AutoMirrored.Outlined.HelpOutline,
                    iconTint = C.Coral,
                    title = stringResource(R.string.settings_email_support_title),
                    subtitle = stringResource(R.string.settings_email_support_desc),
                    onClick = {
                        sendEmail(
                            context = context,
                            subject = "[NullWave Support] Thắc mắc & Hỗ trợ người dùng",
                            body = "Xin chào NullWave,\n\nTôi có thắc mắc/câu hỏi sau:\n\n---\nThiết bị: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})"
                        )
                    }
                )
                HorizontalDivider(color = C.Outline.copy(alpha = 0.35f))
                SettingsItem(
                    icon = Icons.Outlined.Lightbulb,
                    iconTint = Color(0xFFFFD700),
                    title = stringResource(R.string.settings_email_feedback_title),
                    subtitle = stringResource(R.string.settings_email_feedback_desc),
                    onClick = {
                        sendEmail(
                            context = context,
                            subject = "[NullWave Feedback] Gợi ý cải tiến ứng dụng",
                            body = "Xin chào đội ngũ phát triển NullWave,\n\nTôi có gợi ý cải tiến / tính năng mới sau:\n\n"
                        )
                    }
                )
            }

            // Section: App & Experience
            SettingsSectionHeader(stringResource(R.string.settings_section_app))
            SettingsCard {
                SettingsItem(
                    icon = Icons.Outlined.Star,
                    iconTint = Color(0xFFFFB800),
                    title = stringResource(R.string.settings_rate_title),
                    subtitle = stringResource(R.string.settings_rate_desc),
                    onClick = { openPlayStore(context) }
                )
                HorizontalDivider(color = C.Outline.copy(alpha = 0.35f))
                SettingsItem(
                    icon = Icons.Outlined.PrivacyTip,
                    iconTint = C.Green,
                    title = stringResource(R.string.settings_privacy_title),
                    subtitle = stringResource(R.string.settings_privacy_desc),
                    onClick = { showPrivacyDialog = true }
                )
            }

            // Section: System & Options
            SettingsSectionHeader(stringResource(R.string.settings_section_system))
            SettingsCard {
                SettingsItem(
                    icon = Icons.Outlined.Translate,
                    iconTint = C.Blue,
                    title = stringResource(R.string.settings_language_title),
                    subtitle = null,
                    onClick = { navController.navigate(LanguageRoute) { launchSingleTop = true } }
                )
                HorizontalDivider(color = C.Outline.copy(alpha = 0.35f))
                SettingsItem(
                    icon = Icons.Outlined.AccessibilityNew,
                    iconTint = if (permissionsReady) C.Green else C.Coral,
                    title = stringResource(R.string.settings_permissions_title),
                    subtitle = stringResource(
                        if (permissionsReady) R.string.settings_permissions_ready
                        else R.string.settings_permissions_needed
                    ),
                    onClick = { navController.navigate(AccessibilityGuideRoute) { launchSingleTop = true } }
                )
            }

            // Version info footer
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.settings_version_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = C.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.settings_version_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = C.Muted
                )
                Text(
                    text = "Contact: $SUPPORT_EMAIL",
                    style = MaterialTheme.typography.labelSmall,
                    color = C.Muted.copy(alpha = 0.7f)
                )
            }
        }
    }

    if (showPrivacyDialog) {
        PrivacyPolicyDialog(
            onDismiss = { showPrivacyDialog = false },
            onOpenBrowser = {
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }.onFailure {
                    Toast.makeText(context, "URL: $PRIVACY_URL", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = C.Muted,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = C.Surface.copy(alpha = 0.94f),
        contentColor = C.White,
        border = BorderStroke(1.dp, C.Outline.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 4.dp, horizontal = 16.dp),
            content = content
        )
    }
}

@Composable
private fun SettingsItem(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String?,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = C.White)
                if (subtitle != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = C.Muted)
                }
            }
            Icon(
                Icons.AutoMirrored.Outlined.ArrowForward,
                null,
                tint = C.Muted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun PrivacyPolicyDialog(
    onDismiss: () -> Unit,
    onOpenBrowser: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp),
            shape = RoundedCornerShape(28.dp),
            color = C.Navy,
            border = BorderStroke(1.dp, C.Outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_privacy_dialog_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = C.White
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, null, tint = C.White)
                    }
                }

                Spacer(Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    PrivacySection(
                        title = "1. Phạm vi & Mục đích",
                        content = "NullWave giúp bạn quản lý số lượng video ngắn (Reels, TikTok, Shorts) được xem và hỗ trợ dừng xem khi đạt giới hạn bạn đã chọn. Ứng dụng xử lý dữ liệu hoàn toàn trên thiết bị."
                    )
                    PrivacySection(
                        title = "2. Dịch vụ Trợ năng (Accessibility)",
                        content = "Khi bạn bật dịch vụ Trợ năng của NullWave, ứng dụng phát hiện khi các màn hình video ngắn xuất hiện để đếm lượt xem và hiển thị thông báo/chặn khi hết ngân sách.\n\nNullWave KHÔNG chụp màn hình, KHÔNG ghi lại thao tác bàn phím, và bỏ qua toàn bộ ô nhập mật khẩu."
                    )
                    PrivacySection(
                        title = "3. Lưu trữ trên thiết bị",
                        content = "Dữ liệu cấu hình (giới hạn video, chuỗi ngày streak, ngôn ngữ) chỉ được lưu trữ cục bộ trong bộ nhớ an toàn của thiết bị (SharedPreferences). Dữ liệu KHÔNG được tải lên máy chủ ngoài."
                    )
                    PrivacySection(
                        title = "4. Không chia sẻ dữ liệu & Quảng cáo",
                        content = "NullWave không chia sẻ hay bán thông tin của bạn cho bất kỳ bên thứ ba nào. Không có công cụ theo dõi hành vi người dùng."
                    )
                    PrivacySection(
                        title = "5. Quyền kiểm soát & Xóa dữ liệu",
                        content = "Bạn có thể tắt quyền Trợ năng bất cứ lúc nào trong Cài đặt hệ thống. Để xóa toàn bộ dữ liệu, hãy chọn Xóa bộ nhớ ứng dụng hoặc gỡ cài đặt ứng dụng."
                    )
                    PrivacySection(
                        title = "6. Thông tin liên hệ",
                        content = "Nhà phát triển: tlongz5\nEmail hỗ trợ: $SUPPORT_EMAIL"
                    )
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenBrowser,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, C.Outline)
                    ) {
                        Text("Mở web", color = C.Blue)
                    }
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = C.Green)
                    ) {
                        Text(stringResource(R.string.settings_privacy_close), color = C.Navy, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacySection(title: String, content: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = C.Green,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = content,
            style = MaterialTheme.typography.bodyMedium,
            color = C.White.copy(alpha = 0.9f)
        )
    }
}

private fun sendEmail(context: Context, subject: String, body: String) {
    val intent = Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse("mailto:")
        putExtra(Intent.EXTRA_EMAIL, arrayOf(SUPPORT_EMAIL))
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Gửi email qua..."))
    }.onFailure {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("email", SUPPORT_EMAIL))
        Toast.makeText(
            context,
            context.getString(R.string.settings_email_copied, SUPPORT_EMAIL),
            Toast.LENGTH_LONG
        ).show()
    }
}

private fun openPlayStore(context: Context) {
    val pkg = context.packageName
    val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_HISTORY)
    }
    runCatching {
        context.startActivity(marketIntent)
    }.recoverCatching {
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(webIntent)
    }.onFailure {
        Toast.makeText(context, "Google Play Store: $pkg", Toast.LENGTH_SHORT).show()
    }
}
