package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AsphaltBorder
import com.example.ui.theme.CarbonBlack
import com.example.ui.theme.CashGold
import com.example.ui.theme.ParkEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TurboCyan

private data class ShortcutItem(val keys: String, val label: String)

private val DRIVING_SHORTCUTS = listOf(
    ShortcutItem("W / ↑", "Gaz • İleri Yürü"),
    ShortcutItem("S / ↓", "Fren • Geri Yürü"),
    ShortcutItem("A / D", "Direksiyon • Yürü"),
    ShortcutItem("SPACE", "El Freni / Drift"),
    ShortcutItem("SHIFT", "NOS • Koş"),
    ShortcutItem("R", "Egzoz Alev"),
    ShortcutItem("F", "Arabadan İn / Bin"),
    ShortcutItem("H", "Korna"),
    ShortcutItem("Q / E", "Sol / Sağ Sinyal"),
    ShortcutItem("X", "Dörtlü"),
    ShortcutItem("J / K / L", "Selektör / Çakar / Far"),
    ShortcutItem("C / Teker", "Kamera Değiştir"),
    ShortcutItem("1 - 4 / G", "Vites P / R / N / D"),
    ShortcutItem("PageUp / Down", "Manuel Vites +/-"),
    ShortcutItem("M / B / P", "Harita / Araç / Duraklat")
)

@Composable
fun KeyboardMouseHelpOverlay(
    hidActive: Boolean,
    mouseSteerEnabled: Boolean,
    onToggleMouseSteer: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xF00D141E),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.5.dp, TurboCyan.copy(alpha = 0.7f)),
            modifier = Modifier.widthIn(max = 540.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Keyboard,
                            contentDescription = null,
                            tint = TurboCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "KLAVYE & FARE KONTROLLERİ",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = TextPrimary
                            )
                            Text(
                                text = if (hidActive) "Bağlantı algılandı • Aktif" else "USB veya Bluetooth bağlayıp doğrudan oynayın",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hidActive) ParkEmerald else TextSecondary
                            )
                        }
                    }

                    Surface(
                        color = Color(0xFF1A2330),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, AsphaltBorder),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onClose() }
                            .testTag("btn_close_keyboard_help")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Close, contentDescription = "Kapat", tint = TextPrimary)
                        }
                    }
                }

                // Mouse steering toggle + mouse usage summary
                Surface(
                    color = Color(0xFF141E2B),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (mouseSteerEnabled) TurboCyan.copy(alpha = 0.7f) else AsphaltBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mouse,
                                contentDescription = null,
                                tint = CashGold,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Fare ile Direksiyon",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Sol Sürükle: Kamera • Sağ Tık: Fren • Tekerlek: Kamera",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    color = TextSecondary
                                )
                            }
                        }
                        Switch(
                            checked = mouseSteerEnabled,
                            onCheckedChange = onToggleMouseSteer,
                            modifier = Modifier.testTag("switch_mouse_steer"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CarbonBlack,
                                checkedTrackColor = TurboCyan
                            )
                        )
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(DRIVING_SHORTCUTS) { item ->
                        Surface(
                            color = Color(0xFF111924),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, AsphaltBorder.copy(alpha = 0.65f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = TurboCyan.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(5.dp),
                                    border = BorderStroke(1.dp, TurboCyan.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = item.keys,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.sp
                                        ),
                                        color = TurboCyan,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = TextPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
