package com.vladislav.carcontrol.ui.login

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vladislav.carcontrol.core.CaptchaRequest
import com.vladislav.carcontrol.core.CarStore
import com.vladislav.carcontrol.data.Credentials
import com.vladislav.carcontrol.ui.components.AppBackground
import com.vladislav.carcontrol.ui.components.AppTextField
import com.vladislav.carcontrol.ui.components.PrimaryButton
import com.vladislav.carcontrol.ui.components.SecondaryButton
import com.vladislav.carcontrol.ui.components.cardBackground
import com.vladislav.carcontrol.ui.components.pressable
import com.vladislav.carcontrol.ui.home.CarArt
import com.vladislav.carcontrol.ui.settings.CredentialsForm
import com.vladislav.carcontrol.ui.theme.Theme

/** Первый запуск: данные StarLine (App ID/Secret разработчика + логин/пароль владельца). */
@Composable
fun LoginScreen(store: CarStore) {
    var creds by remember { mutableStateOf(store.credentials) }
    // App ID/Secret зашиты при сборке (local.properties) — спрашиваем только логин и пароль
    val builtIn = remember { Credentials.buildDefaults.let { it.appId.isNotBlank() && it.appSecret.isNotBlank() } }
    var showApp by remember { mutableStateOf(!builtIn || creds.appId.isBlank() || creds.appSecret.isBlank()) }
    AppBackground {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().imePadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(12.dp))
            Canvas(Modifier.fillMaxWidth(0.82f).height(150.dp)) {
                drawIntoCanvas { CarArt.draw(it.nativeCanvas, size.width, size.height, false) }
            }
            Spacer(Modifier.height(14.dp))
            Text("Octavia", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Theme.textPrimary)
            Spacer(Modifier.height(6.dp))
            Text("Вход в StarLine", fontSize = 17.sp, color = Theme.textSecondary)
            Spacer(Modifier.height(22.dp))
            Column(Modifier.fillMaxWidth().cardBackground()) {
                CredentialsForm(creds, { creds = it }, store.signingIn, store.signInError, "Войти", showAppFields = showApp) { store.signIn(creds) }
            }
            // ключ приложения зашит в сборку — водителю эта кухня не нужна
            if (!showApp && !builtIn) Text("Ключ приложения StarLine · изменить", fontSize = 14.sp, color = Theme.textSecondary,
                modifier = Modifier.padding(top = 12.dp).pressable { showApp = true }.padding(12.dp))
            Text(
                if (showApp) "App ID и Secret — на developer.starline.ru → «Мои приложения». Логин и пароль — от приложения StarLine. " +
                    "Пароль хранится зашифрованным только на этом телефоне."
                else "Логин и пароль — те же, что в приложении StarLine. Пароль хранится зашифрованным только на этом телефоне.",
                fontSize = 14.sp, color = Theme.textTertiary, lineHeight = 19.sp, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp),
            )
            Text("Посмотреть демо", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Theme.accentText,
                modifier = Modifier.pressable { store.startDemo() }.padding(12.dp))
        }
    }
}

/** StarLine после частых входов просит код с картинки (как CaptchaSheet в iOS). */
@Composable
fun CaptchaOverlay(c: CaptchaRequest, onSubmit: (String) -> Unit, onDismiss: () -> Unit) {
    var code by remember(c.sid) { mutableStateOf("") }
    androidx.activity.compose.BackHandler(onBack = onDismiss)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).imePadding()
        .clickable(remember { MutableInteractionSource() }, null) {}, contentAlignment = Alignment.Center) {
        Column(Modifier.padding(20.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Theme.card)
            .border(0.8.dp, Theme.fieldBorder, RoundedCornerShape(28.dp)).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Код с картинки", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Theme.textPrimary)
            Text("StarLine просит подтвердить вход — так бывает после нескольких входов подряд.", fontSize = 15.sp,
                color = Theme.textSecondary, textAlign = TextAlign.Center, lineHeight = 20.sp)
            Box(Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(12.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                val img = c.image
                if (img != null) Image(img.asImageBitmap(), "Картинка с кодом", Modifier.fillMaxSize().padding(6.dp), contentScale = ContentScale.Fit)
                else CircularProgressIndicator(color = Color.Gray)
            }
            AppTextField(code, { code = it }, "", placeholder = "Код", monospace = true, center = true)
            PrimaryButton("Войти", enabled = code.isNotBlank()) { onSubmit(code) }
            SecondaryButton("Отмена", onClick = onDismiss)
        }
    }
}
