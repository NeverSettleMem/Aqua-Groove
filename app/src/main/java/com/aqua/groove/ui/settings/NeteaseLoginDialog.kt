package com.aqua.groove.ui.settings

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aqua.groove.data.remote.OnlineMusicRepository
import com.aqua.groove.data.remote.QrCodeGenerator
import com.aqua.groove.domain.model.QrLoginState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun NeteaseLoginDialog(
    onlineRepository: OnlineMusicRepository,
    onLoginSuccess: () -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = QR, 1 = Cookie
    var qrState by remember { mutableStateOf<QrLoginState>(QrLoginState.Idle) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var qrRefreshTrigger by remember { mutableIntStateOf(0) }

    var cookieInput by remember { mutableStateOf("") }
    var cookieLoading by remember { mutableStateOf(false) }
    var cookieError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedTab, qrRefreshTrigger) {
        if (selectedTab != 0) return@LaunchedEffect
        qrState = QrLoginState.Loading
        qrBitmap = null

        val keyResult = onlineRepository.createQrKey()
        val uniKey = keyResult.getOrNull()
        if (uniKey == null) {
            qrState = QrLoginState.Error(keyResult.exceptionOrNull()?.message ?: "获取二维码失败")
            return@LaunchedEffect
        }

        val qrUrl = "https://music.163.com/login?codekey=$uniKey"
        qrBitmap = QrCodeGenerator.generate(qrUrl, 480)
        qrState = QrLoginState.Ready(qrUrl)

        while (isActive) {
            delay(2500L)
            val check = onlineRepository.checkQrStatus(uniKey).getOrNull() ?: continue
            when (check.code) {
                801 -> qrState = QrLoginState.Ready(qrUrl, "请使用网易云音乐 App 扫码登录")
                802 -> qrState = QrLoginState.Scanned(qrUrl, "已扫码，请在手机上点击确认")
                803 -> {
                    if (check.cookie.isNotBlank()) {
                        onlineRepository.completeLoginWithCookie(check.cookie)
                            .onSuccess { user ->
                                qrState = QrLoginState.Success(user)
                                onLoginSuccess()
                                onDismiss()
                            }
                            .onFailure { err ->
                                qrState = QrLoginState.Error(err.message ?: "获取账号信息失败")
                            }
                    } else {
                        qrState = QrLoginState.Error("未返回有效 Cookie，请尝试 Cookie 登录")
                    }
                    break
                }

                800 -> {
                    qrState = QrLoginState.Error("二维码已过期，请点击刷新")
                    break
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("登录网易云账号", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("扫码登录", "Cookie 登录").forEachIndexed { idx, label ->
                            val selected = selectedTab == idx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                                    )
                                    .clickable { selectedTab = idx },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                if (selectedTab == 0) {
                    when (val state = qrState) {
                        QrLoginState.Idle, QrLoginState.Loading -> {
                            Box(Modifier.size(176.dp), Alignment.Center) {
                                CircularProgressIndicator()
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("正在生成登录二维码...", style = MaterialTheme.typography.bodyMedium)
                        }

                        is QrLoginState.Ready, is QrLoginState.Scanned -> {
                            val statusText = when (state) {
                                is QrLoginState.Ready -> state.statusText
                                is QrLoginState.Scanned -> state.statusText
                                else -> ""
                            }
                            qrBitmap?.let { bmp ->
                                Box(
                                    modifier = Modifier
                                        .size(182.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White)
                                        .padding(8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "网易云登录二维码",
                                        modifier = Modifier.size(166.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "支持黑胶 VIP 账号，登录后同步全部歌单",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }

                        is QrLoginState.Error -> {
                            Text(
                                text = state.message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(onClick = { qrRefreshTrigger++ }) {
                                Text("刷新二维码")
                            }
                        }

                        is QrLoginState.Success -> {
                            Text("欢迎回来，${state.user.nickname}！")
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "粘贴网易云 MUSIC_U 值或完整 Cookie：",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = cookieInput,
                            onValueChange = {
                                cookieInput = it
                                cookieError = null
                            },
                            placeholder = { Text("MUSIC_U=...", style = MaterialTheme.typography.bodyMedium) },
                            textStyle = MaterialTheme.typography.bodyMedium,
                            minLines = 3,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                        cookieError?.let { err ->
                            Text(
                                text = err,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    cookieLoading = true
                                    cookieError = null
                                    onlineRepository.completeLoginWithCookie(cookieInput)
                                        .onSuccess {
                                            onLoginSuccess()
                                            onDismiss()
                                        }
                                        .onFailure {
                                            cookieError = it.message ?: "登录校验失败"
                                        }
                                    cookieLoading = false
                                }
                            },
                            enabled = !cookieLoading && cookieInput.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (cookieLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text("验证并登录")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
