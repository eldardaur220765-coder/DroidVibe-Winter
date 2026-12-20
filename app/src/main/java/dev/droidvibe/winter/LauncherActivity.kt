package dev.droidvibe.winter

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class LauncherActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { DroidVibeLauncher() } }
    }
}

private data class LaunchableApp(
    val label: String,
    val packageName: String,
    val icon: Bitmap
)

@Composable
private fun DroidVibeLauncher() {
    val context = LocalContext.current
    val settings = remember { MainPrefs.load(context) }
    val apps = remember { loadLaunchableApps(context) }
    var search by remember { mutableStateOf("") }

    val background = when (settings.backgroundStyle) {
        1 -> Color(0xFF15191F)
        2 -> Color(0xFF0B1C32)
        else -> Color(0xFF050B14)
    }
    val cardColor = when (settings.backgroundStyle) {
        1 -> Color(0xFF242B34)
        2 -> Color(0xFF142C49)
        else -> Color(0xFF162943)
    }
    val filteredApps = remember(apps, search) {
        if (search.isBlank()) apps else apps.filter { it.label.contains(search.trim(), ignoreCase = true) }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(background).padding(horizontal = 16.dp, vertical = 18.dp)
    ) {
        Text("DroidVibe", color = Color.White, fontSize = 30.sp)
        Text("Рабочий стол", color = Color(0xFFA9DFFF), fontSize = 14.sp)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Поиск приложений") },
            shape = RoundedCornerShape(18.dp)
        )
        Spacer(Modifier.height(12.dp))

        if (filteredApps.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (apps.isEmpty()) "Не удалось получить список приложений" else "Приложения не найдены",
                    color = Color(0xFFB7CDE4),
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(settings.gridColumns.coerceIn(3, 6)),
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                items(filteredApps, key = { it.packageName }) { app ->
                    Card(
                        onClick = {
                            val launchIntent = context.packageManager.getLaunchIntentForPackage(app.packageName)
                            if (launchIntent != null) {
                                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(launchIntent)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(2.dp),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = cardColor.copy(alpha = 0.72f))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Image(
                                bitmap = app.icon.asImageBitmap(),
                                contentDescription = app.label,
                                modifier = Modifier.size(settings.iconSize.dp),
                                alpha = settings.iconOpacity / 100f
                            )
                            if (settings.showLabels) {
                                Text(
                                    app.label,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
private fun loadLaunchableApps(context: Context): List<LaunchableApp> {
    val packageManager = context.packageManager
    val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        packageManager.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
    } else {
        packageManager.queryIntentActivities(launcherIntent, 0)
    }

    return activities
        .filter { it.activityInfo != null }
        .distinctBy { it.activityInfo.packageName }
        .mapNotNull { info ->
            try {
                val activityInfo = info.activityInfo ?: return@mapNotNull null
                val drawable = info.loadIcon(packageManager)
                val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
                val canvas = AndroidCanvas(bitmap)
                drawable.setBounds(0, 0, 96, 96)
                drawable.draw(canvas)
                LaunchableApp(
                    label = info.loadLabel(packageManager)?.toString() ?: activityInfo.packageName,
                    packageName = activityInfo.packageName,
                    icon = bitmap
                )
            } catch (_: Exception) {
                null
            }
        }
        .sortedBy { it.label.lowercase() }
}
