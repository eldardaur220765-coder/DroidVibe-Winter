package dev.droidvibe.winter

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

private val Night = Color(0xFF000000)
private val CardBlue = Color(0xFF162943)
private val Ice = Color(0xFFA9DFFF)
private val IceText = Color(0xFFD4E9FA)
private val Muted = Color(0xFFB7CDE4)
private val Green = Color(0xFF08B85A)
private val GreenDark = Color(0xFF124A42)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                DroidVibeApp()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (Settings.canDrawOverlays(this) && WinterPrefs.hasAnyEffect(this)) {
            ContextCompat.startForegroundService(
                this,
                Intent(this, WinterOverlayService::class.java).setAction(WinterOverlayService.ACTION_SYNC)
            )
        }
    }
}

private enum class WinterPage(val title: String) {
    HOME("Главная"),
    SNOW("Снег"),
    FROST("Иней"),
    ACCUMULATION("Сугробы"),
    EXTRA("Ещё")
}

@Composable
private fun DroidVibeApp() {
    val context = LocalContext.current
    var settings by remember { mutableStateOf(WinterPrefs.load(context)) }
    var page by remember { mutableStateOf(WinterPage.HOME) }
    val overlayAllowed = Settings.canDrawOverlays(context)
    val running = settings.snowEnabled || settings.frostEnabled || settings.accumulationEnabled

    fun save(next: WinterSettings) {
        settings = next
        WinterPrefs.save(context, next)
        WidgetRenderer.updateAll(context)
        if (!next.snowEnabled && !next.frostEnabled && !next.accumulationEnabled) {
            context.stopService(Intent(context, WinterOverlayService::class.java))
        } else if (Settings.canDrawOverlays(context)) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, WinterOverlayService::class.java).setAction(WinterOverlayService.ACTION_SYNC)
            )
        }
    }

    fun startWinter() {
        if (Settings.canDrawOverlays(context)) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, WinterOverlayService::class.java).setAction(WinterOverlayService.ACTION_SYNC)
            )
        } else {
            val activity = context as? Activity
            activity?.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                )
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Night)
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("DroidVibe", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
                Text("WINTER", color = Ice, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
            }
            StatusPill(active = running, label = if (running) "ON" else "OFF")
        }
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WinterPage.values().forEach { item ->
                PageChip(item.title, selected = page == item) { page = item }
            }
        }
        Spacer(Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (page) {
                WinterPage.HOME -> HomePage(
                    settings = settings,
                    overlayAllowed = overlayAllowed,
                    onStart = ::startWinter,
                    onSnow = { save(settings.copy(snowEnabled = it)) },
                    onFrost = { save(settings.copy(frostEnabled = it)) },
                    onAccumulation = { save(settings.copy(accumulationEnabled = it)) }
                )
                WinterPage.SNOW -> SnowPage(settings) { save(it) }
                WinterPage.FROST -> FrostPage(settings) { save(it) }
                WinterPage.ACCUMULATION -> AccumulationPage(settings) { save(it) }
                WinterPage.EXTRA -> ExtraPage(settings) { save(it) }
            }
            Spacer(Modifier.height(22.dp))
        }
    }
}

@Composable
private fun HomePage(
    settings: WinterSettings,
    overlayAllowed: Boolean,
    onStart: () -> Unit,
    onSnow: (Boolean) -> Unit,
    onFrost: (Boolean) -> Unit,
    onAccumulation: (Boolean) -> Unit
) {
    WinterCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("❄", color = Ice, fontSize = 42.sp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Зимняя атмосфера", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (settings.snowEnabled) "Снегопад активен" else "Снегопад выключен",
                    color = Muted, fontSize = 15.sp
                )
            }
            StatusPill(settings.snowEnabled, if (settings.snowEnabled) "ON" else "OFF")
        }
        Spacer(Modifier.height(20.dp))
        Text("❄  ${settings.snowDensity.toInt()}%", color = IceText, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Text("Плотность снегопада", color = Muted, fontSize = 13.sp)
    }

    WinterCard {
        Text("Быстрое управление", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        EffectToggle("Снегопад", "Снежинки поверх экрана", settings.snowEnabled, onSnow)
        EffectToggle("Иней", "Ледяные веточки и лёгкая дымка по краям", settings.frostEnabled, onFrost)
        EffectToggle("Сугробы", "Накопление снега снизу", settings.accumulationEnabled, onAccumulation)
    }

    WinterCard {
        Text("Состояние", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(
            if (overlayAllowed) "Разрешение наложения выдано" else "Нужно разрешить показ поверх других приложений",
            color = if (overlayAllowed) IceText else Muted, fontSize = 14.sp
        )
        Button(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Ice, contentColor = Color(0xFF10253C))
        ) {
            Text(
                if (overlayAllowed) "Включить зимнюю атмосферу" else "Разрешить отображение поверх экрана",
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            "Снег отображается поверх рабочего стола и совместимых приложений. Защищённые системные окна могут скрывать overlay.",
            color = Muted, fontSize = 12.sp
        )
    }
}

@Composable
private fun SnowPage(s: WinterSettings, save: (WinterSettings) -> Unit) {
    WinterCard {
        Text("Снегопад", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        EffectToggle("Включить снег", "Показывать снежинки поверх экрана", s.snowEnabled) { save(s.copy(snowEnabled = it)) }
        SettingSlider("Размер снежинок", s.snowSize, "Мелкие — крупные") { save(s.copy(snowSize = it)) }
        SettingSlider("Количество снежинок", s.snowDensity, "Плотность снегопада") { save(s.copy(snowDensity = it)) }
        SettingSlider("Скорость падения", s.snowSpeed, "Медленно — быстро") { save(s.copy(snowSpeed = it)) }
        SettingSlider("Сила ветра", s.wind, "Штиль — сильный ветер") { save(s.copy(wind = it)) }
        SettingSlider("Прозрачность", s.snowOpacity, "Незаметный — яркий снег") { save(s.copy(snowOpacity = it)) }
    }
}

@Composable
private fun FrostPage(s: WinterSettings, save: (WinterSettings) -> Unit) {
    WinterCard {
        Text("Иней на стекле", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        EffectToggle("Включить иней", "Показывать морозные кристаллы по краям экрана", s.frostEnabled) { save(s.copy(frostEnabled = it)) }
        SettingSlider("Плотность кристаллов", s.frostOpacity, "Едва заметный — выраженный") { save(s.copy(frostOpacity = it)) }
        SettingSlider("Размер узоров", s.frostThickness, "Мелкие — крупные") { save(s.copy(frostThickness = it)) }
        Text("В углах появляются тонкие ветвящиеся ледяные узоры, а по краям экрана — лёгкая морозная дымка. Эффект напоминает иней на оконном стекле.", color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun AccumulationPage(s: WinterSettings, save: (WinterSettings) -> Unit) {
    WinterCard {
        Text("Накопление снега", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        EffectToggle("Включить сугробы", "Снег постепенно скапливается внизу", s.accumulationEnabled) {
            save(s.copy(accumulationEnabled = it))
        }
        SettingSlider("Скорость накопления", s.accumulationSpeed, "Медленно — быстро") {
            save(s.copy(accumulationSpeed = it))
        }
        SettingSlider("Максимальная высота", s.maxSnowDepth, "Низкий — высокий сугроб") {
            save(s.copy(maxSnowDepth = it))
        }
        EffectToggle("Автоматическая уборка", "Периодически уменьшать сугроб", s.autoClear) {
            save(s.copy(autoClear = it))
        }
    }
}

@Composable
private fun ExtraPage(s: WinterSettings, save: (WinterSettings) -> Unit) {
    WinterCard {
        Text("Дополнительные настройки", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        EffectToggle("Автозапуск", "Восстанавливать эффекты после перезагрузки", s.autoStart) {
            save(s.copy(autoStart = it))
        }
        EffectToggle("Экономия батареи", "Ограничивать частоту кадров до 30 FPS", s.batterySaver) {
            save(s.copy(batterySaver = it))
        }
        Text("Частота кадров", color = IceText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(30, 45, 60).forEach { fps ->
                PageChip("$fps FPS", selected = s.fps == fps) { save(s.copy(fps = fps)) }
            }
        }
    }
    WinterCard {
        Text("О приложении", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text("DroidVibe Winter 1.0.1", color = IceText, fontSize = 15.sp)
        Text("Зимние эффекты для Android", color = Muted, fontSize = 13.sp)
    }
}

@Composable
private fun WinterCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(27.dp),
        colors = CardDefaults.cardColors(containerColor = CardBlue)
    ) {
        Column(
            modifier = Modifier.padding(19.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp),
            content = content
        )
    }
}

@Composable
private fun EffectToggle(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = IceText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Muted, fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = CardBlue,
                checkedTrackColor = Ice,
                uncheckedThumbColor = Muted,
                uncheckedTrackColor = Color(0xFF314861)
            )
        )
    }
}

@Composable
private fun SettingSlider(title: String, value: Float, hint: String, onValueChange: (Float) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = IceText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("${value.toInt()}%", color = Ice, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = Ice,
                activeTrackColor = Ice,
                inactiveTrackColor = Color(0xFF38516B)
            )
        )
        Text(hint, color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun PageChip(title: String, selected: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier,
        onClick = onClick,
        shape = RoundedCornerShape(30.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) Ice else CardBlue
        )
    ) {
        Text(
            title,
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
            color = if (selected) Color(0xFF10253C) else IceText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun StatusPill(active: Boolean, label: String) {
    Box(
        modifier = Modifier
            .background(if (active) GreenDark else Color(0xFF394657), CircleShape)
            .padding(horizontal = 17.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (active) Green else Muted, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}
