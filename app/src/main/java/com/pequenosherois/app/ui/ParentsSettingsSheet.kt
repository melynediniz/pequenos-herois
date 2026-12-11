package com.pequenosherois.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pequenosherois.app.model.ChewSensitivity
import com.pequenosherois.app.model.HeroType
import com.pequenosherois.app.model.ParentSettings
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParentsSettingsSheet(
    settings: ParentSettings,
    onUpdateSettings: (ParentSettings) -> Unit,
    onTestHeroNow: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF102033),
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Área dos Pais",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            // 1. Escolha do Heroi
            Text(
                text = "Escolha o Herói",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF90CAF9)
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroType.entries.forEach { hero ->
                    val isSelected = settings.selectedHero == hero
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) hero.primaryColor.copy(alpha = 0.35f) else Color(0xFF1A2F47))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) hero.accentColor else Color(0xFF2D4866),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onUpdateSettings(settings.copy(selectedHero = hero)) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(hero.primaryColor)
                                .border(2.dp, hero.accentColor, CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = hero.displayName,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = Color.White
                            )
                            Text(
                                text = hero.description,
                                fontSize = 12.sp,
                                color = Color(0xFFCFD8DC)
                            )
                        }
                    }
                }
            }

            // 2. Poderes liberados pelos pais
            Text(
                text = "Poderes Liberados",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF90CAF9)
            )

            PowerToggleRow(
                title = "Teia saindo das mãos",
                subtitle = "Ativa ao estender as mãos para a câmera",
                checked = settings.powerWebEnabled,
                onCheckedChange = { onUpdateSettings(settings.copy(powerWebEnabled = it)) }
            )
            PowerToggleRow(
                title = "Voo com céu azul",
                subtitle = "Ativa ao esticar os braços abertos ou para cima",
                checked = settings.powerFlightEnabled,
                onCheckedChange = { onUpdateSettings(settings.copy(powerFlightEnabled = it)) }
            )
            PowerToggleRow(
                title = "Ficar verde no muque",
                subtitle = "Ativa quando a criança faz muque com os braços",
                checked = settings.powerMuscleGreenEnabled,
                onCheckedChange = { onUpdateSettings(settings.copy(powerMuscleGreenEnabled = it)) }
            )

            // 3. Tempo sem mastigar
            Text(
                text = "Voltar ao normal sem mastigar: ${settings.timeoutMinutes} min",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF90CAF9)
            )
            Slider(
                value = settings.timeoutMinutes.toFloat(),
                onValueChange = { onUpdateSettings(settings.copy(timeoutMinutes = it.roundToInt())) },
                valueRange = 1f..5f,
                steps = 3
            )

            // 4. Sensibilidade da mastigacao
            Text(
                text = "Sensibilidade da mastigação",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF90CAF9)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChewSensitivity.entries.forEach { sens ->
                    val selected = settings.sensitivity == sens
                    OutlinedButton(
                        onClick = { onUpdateSettings(settings.copy(sensitivity = sens)) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (selected) Color(0xFF1E88E5) else Color.Transparent,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = when (sens) {
                                ChewSensitivity.EASY -> "Fácil"
                                ChewSensitivity.NORMAL -> "Normal"
                                ChewSensitivity.PRECISE -> "Precisa"
                            },
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Botao para testar o visual sem precisar mastigar
            Button(
                onClick = {
                    onTestHeroNow()
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF43A047))
            ) {
                Text("Testar Modo Herói agora", fontWeight = FontWeight.Bold, color = Color.White)
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0))
            ) {
                Text("Salvar e Voltar", fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

@Composable
private fun PowerToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF1A2F47))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text(text = subtitle, color = Color(0xFFB0BEC5), fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
