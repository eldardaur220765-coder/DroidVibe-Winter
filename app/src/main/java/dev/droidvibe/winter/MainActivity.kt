package dev.droidvibe.winter

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
        setContent { MaterialTheme { DroidVibeApp() } }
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

private enum class AppSection { WINTER, MAIN }
private enum class WinterPage(val title: String) {
    HOME("Обзор"), SNOW("Снег"), FROST("Иней"), EXTRA("Ещё")
}

@Composable
private fun DroidVibeApp() {
    val context = LocalContext.current
    var winterSettings by remember { mutableStateOf(WinterPrefs.load(context)) }
    var mainSettings by remember { mutableStateOf(MainPrefs.load(context)) }
    var section by remember { mutableStateOf(AppSection.WINTER) }
    var winterPage by remember { mutableStateOf(WinterPage.HOME) }

    val overlayAllowed = Settings.canDrawOverlays(context)
    val winterRunning = winterSettings.snowEnabled || winterSettings.frostEnabled
    val isDefaultHome = isDroidVibeDefaultHome(context)

    fun saveWinter(next: WinterSettings) {
        winterSettings = next
        WinterPrefs.save(context, next)
        WidgetRenderer.updateAll(context)
        if (!next.snowEnabled && !next.frostEnabled) {
            context.stopService(Intent(context, WinterOverlayService::class.java))
        } else if (Settings.canDrawOverlays(context)) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, WinterOverlayService::class.java).setAction(WinterOverlayService.ACTION_SYNC)
            )
        }
    }

    fun saveMain(next: MainSettings) {
        mainSettings = next
        MainPrefs.save(context, next)
    }

    fun startWinter() {
        if (Settings.canDrawOverlays(context)) {
            if (!winterSettings.snowEnabled && !winterSettings.frostEnabled) {
                saveWinter(winterSettings.copy(snowEnabled = true))
            } else {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, WinterOverlayService::class.java).setAction(WinterOverlayService.ACTION_SYNC)
                )
            }
        } else {
            val activity = context as? Activity
            activity?.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + context.packageName)
                )
            )
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Night).padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("DroidVibe", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
                Text("CUSTOMIZER", color = Ice, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
            }
            StatusPill(active = winterRunning, label = if (winterRunning) "WINTER ON" else "WINTER OFF")
        }

        Spacer(Modifier.height(18.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PageChip("Зима", section == AppSection.WINTER, Modifier.weight(1f)) { section = AppSection.WINTER }
            PageChip("Основное", section == AppSection.MAIN, Modifier.weight(1f)) { section = AppSection.MAIN }
        }
        Spacer(Modifier.height(16.dp))

        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (section) {
                AppSection.WINTER -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WinterPage.values().forEach { item ->
                            PageChip(item.title, winterPage == item) { winterPage = item }
                        }
                    }
                    when (winterPage) {
                        WinterPage.HOME -> HomePage(
                            settings = winterSettings,
                            overlayAllowed = overlayAllowed,
                            onStart = ::startWinter,
                            onSnow = { saveWinter(winterSettings.copy(snowEnabled = it)) },
                            onFrost = { saveWinter(winterSettings.copy(frostEnabled = it)) }
                        )
                        WinterPage.SNOW -> SnowPage(winterSettings) { saveWinter(it) }
                        WinterPage.FROST -> FrostPage(winterSettings) { saveWinter(it) }
                        WinterPage.EXTRA -> ExtraPage(winterSettings) { saveWinter(it) }
                    }
                }
                AppSection.MAIN -> MainCustomizationPage(
                    settings = mainSettings,
                    isDefaultHome = isDefaultHome,
                    onSettingsChange = ::saveMain,
                    onOpenLauncher = {
                        context.startActivity(Intent(context, LauncherActivity::class.java))
                    },
                    onChooseDefault = {
                        val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            Settings.ACTION_HOME_SETTINGS
                        } else {
                            Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS
                        }
                        try {
                            context.startActivity(Intent(action))
                        } catch (_: Exception) {
                            context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
                        }
                    }
                )
            }
            Spacer(Modifier.height(22.dp))
        }
    }
}

private fun isDroidVibeDefaultHome(context: android.content.Context): Boolean {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val resolved = context.packageManager.resolveActivity(
        intent,
        android.content.pm.PackageManager.MATCH_DEFAULT_ONLY
    )
    return resolved?.activityInfo?.packageName == context.packageName
}

@Composable
private fun HomePage(
    settings: WinterSettings,
    overlayAllowed: Boolean,
    onStart: () -> Unit,
    onSnow: (Boolean) -> Unit,
    onFrost: (Boolean) -> Unit
) {
    WinterCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("❄", color = Ice, fontSize = 42.sp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Зимняя атмосфера", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (settings.snowEnabled || settings.frostEnabled) "Зимние эффекты настроены"
                    else "Все зимние эффекты выключены",
                    color = Muted, fontSize = 14.sp
                )
            }
            StatusPill(
                settings.snowEnabled || settings.frostEnabled,
                if (settings.snowEnabled || settings.frostEnabled) "ON" else "OFF"
            )
        }
        Spacer(Modifier.height(12.dp))
        Text("❄  " + settings.snowDensity.toInt() + "%", color = IceText, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Text("Плотность снегопада", color = Muted, fontSize = 13.sp)
    }

    WinterCard {
        Text("Быстрое управление", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        EffectToggle("Снегопад", "Круглые снежинки поверх экрана", settings.snowEnabled, onSnow)
        EffectToggle("Иней", "Ледяные веточки и морозная дымка по краям", settings.frostEnabled, onFrost)
    }

    WinterCard {
        Text("Состояние", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(
            if (overlayAllowed) "Разрешение наложения выдано"
            else "Нужно разрешить показ поверх других приложений",
            color = if (overlayAllowed) IceText else Muted, fontSize = 14.sp
        )
        Button(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Ice, contentColor = Color(0xFF10253C))
        ) {
            Text(
                if (overlayAllowed) "Включить зимние эффекты"
                else "Разрешить отображение поверх экрана",
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            "Снег и иней отображаются поверх рабочего стола и совместимых приложений. Защищённые системные окна могут скрывать overlay.",
            color = Muted, fontSize = 12.sp
        )
    }
}

@Composable
private fun SnowPage(s: WinterSettings, save: (WinterSettings) -> Unit) {
    WinterCard {
        Text("Снегопад", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        EffectToggle("Включить снег", "Показывать круглые снежинки поверх экрана", s.snowEnabled) {
            save(s.copy(snowEnabled = it))
        }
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
        EffectToggle("Включить иней", "Показывать морозные кристаллы по краям экрана", s.frostEnabled) {
            save(s.copy(frostEnabled = it))
        }
        SettingSlider("Плотность кристаллов", s.frostOpacity, "Едва заметный — выраженный") {
            save(s.copy(frostOpacity = it))
        }
        SettingSlider("Размер узоров", s.frostThickness, "Мелкие — крупные") {
            save(s.copy(frostThickness = it))
        }
        Text(
            "В углах появляются тонкие ветвящиеся ледяные узоры, а по краям экрана — лёгкая морозная дымка.",
            color = Muted, fontSize = 12.sp
        )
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
                PageChip(fps.toString() + " FPS", s.fps == fps) { save(s.copy(fps = fps)) }
            }
        }
    }
    WinterCard {
        Text("О приложении", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text("DroidVibe Customizer 1.0.2", color = IceText, fontSize = 15.sp)
        Text("Кастомизация Android и зимние эффекты", color = Muted, fontSize = 13.sp)
    }
}

@Composable
private fun MainCustomizationPage(
    settings: MainSettings,
    isDefaultHome: Boolean,
    onSettingsChange: (MainSettings) -> Unit,
    onOpenLauncher: () -> Unit,
    onChooseDefault: () -> Unit
) {
    WinterCard {
        Text("Основное", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(
            "Настройте собственный рабочий стол Android: расположение приложений, внешний вид значков и фон.",
            color = Muted, fontSize = 13.sp
        )
        StatusPill(isDefaultHome, if (isDefaultHome) "ГЛАВНЫЙ ЭКРАН" else "ПРЕДПРОСМОТР")
        Button(
            onClick = onOpenLauncher,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Ice, contentColor = Color(0xFF10253C))
        ) {
            Text("Открыть рабочий стол", fontWeight = FontWeight.Bold)
        }
        Button(
            onClick = onChooseDefault,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF29435F), contentColor = IceText)
        ) {
            Text("Выбрать DroidVibe главным экраном", fontWeight = FontWeight.SemiBold)
        }
        Text(
            if (isDefaultHome) "DroidVibe уже выбран как приложение главного экрана."
            else "Чтобы изменения применялись к домашнему экрану, выберите DroidVibe в системном списке приложений главного экрана.",
            color = Muted, fontSize = 12.sp
        )
    }

    WinterCard {
        Text("Сетка приложений", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Количество столбцов", color = IceText, fontSize = 14.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (3..6).forEach { count ->
                PageChip(count.toString(), settings.gridColumns == count, Modifier.weight(1f)) {
                    onSettingsChange(settings.copy(gridColumns = count))
                }
            }
        }
        MainValueSlider(
            title = "Размер значков",
            value = settings.iconSize,
            valueLabel = settings.iconSize.toInt().toString() + " dp",
            range = 40f..88f
        ) {
            onSettingsChange(settings.copy(iconSize = it))
        }
        SettingSlider("Прозрачность значков", settings.iconOpacity, "Прозрачные — непрозрачные") {
            onSettingsChange(settings.copy(iconOpacity = it.coerceIn(30f, 100f)))
        }
        EffectToggle("Подписи приложений", "Показывать названия под значками", settings.showLabels) {
            onSettingsChange(settings.copy(showLabels = it))
        }
    }

    WinterCard {
        Text("Оформление рабочего стола", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Цвет фона", color = IceText, fontSize = 14.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Ночной", "Графит", "Синий").forEachIndexed { index, label ->
                PageChip(label, settings.backgroundStyle == index, Modifier.weight(1f)) {
                    onSettingsChange(settings.copy(backgroundStyle = index))
                }
            }
        }
        Text(
            "Эти параметры относятся к рабочему столу DroidVibe. Системный экран блокировки и интерфейс MIUI остаются под управлением Android.",
            color = Muted, fontSize = 12.sp
        )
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
private fun EffectToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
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
            Text(value.toInt().toString() + "%", color = Ice, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(0f, 100f),
            onValueChange = onValueChange,
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(thumbColor = Ice, activeTrackColor = Ice, inactiveTrackColor = Color(0xFF38516B))
        )
        Text(hint, color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun MainValueSlider(
    title: String,
    value: Float,
    valueLabel: String,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = IceText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(valueLabel, color = Ice, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = Ice, activeTrackColor = Ice, inactiveTrackColor = Color(0xFF38516B))
        )
    }
}

@Composable
private fun PageChip(
    title: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier,
        onClick = onClick,
        shape = RoundedCornerShape(30.dp),
        colors = CardDefaults.cardColors(containerColor = if (selected) Ice else CardBlue)
    ) {
        Box(modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
            Text(
                title,
                color = if (selected) Color(0xFF10253C) else IceText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun StatusPill(active: Boolean, label: String) {
    Box(
        modifier = Modifier.background(if (active) GreenDark else Color(0xFF394657), CircleShape)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (active) Green else Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}
