package com.comfyui.studio.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.comfyui.studio.ui.components.outlinedTextFieldColors
import com.comfyui.studio.ui.theme.*
import com.comfyui.studio.viewmodel.MainViewModel

@Composable
fun OnboardingScreen(vm: MainViewModel) {
    val s by vm.state.collectAsState()

    ComfyTheme(dark = true) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF070B18), Color(0xFF0D1428), Color(0xFF070B18)))
                )
        ) {
            AnimatedContent(
                targetState = s.onboardingStep,
                transitionSpec = {
                    slideInHorizontally { it } + fadeIn() togetherWith
                    slideOutHorizontally { -it } + fadeOut()
                },
                label = "onboarding_step"
            ) { step ->
                when (step) {
                    0 -> StepWelcome(onNext = { vm.setOnboardingStep(1) })
                    1 -> StepServer(
                        serverUrl = s.serverUrl,
                        onUrlChange = vm::setServerUrl,
                        connected = s.connected,
                        connecting = s.connecting,
                        onPing = { vm.ping() },
                        onNext = { vm.setOnboardingStep(2) },
                        onBack = { vm.setOnboardingStep(0) }
                    )
                    2 -> StepApiKey(
                        apiKey = s.apiKey,
                        onKeyChange = vm::setApiKey,
                        onNext = { vm.setOnboardingStep(3) },
                        onBack = { vm.setOnboardingStep(1) },
                        onSkip = { vm.setOnboardingStep(3) }
                    )
                    else -> StepReady(
                        serverUrl = s.serverUrl,
                        hasApiKey = s.apiKey.isNotBlank(),
                        onDone = {
                            vm.completeOnboarding()
                            if (!s.connected) vm.ping(silent = true)
                        }
                    )
                }
            }

            // Step indicators
            Row(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                repeat(4) { i ->
                    Box(
                        Modifier
                            .size(if (s.onboardingStep == i) 20.dp else 8.dp, 8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (s.onboardingStep == i) LocalAppColors.current.Ac else LocalAppColors.current.Mu)
                            .animateContentSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun StepWelcome(onNext: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("⚡", fontSize = 72.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        Row {
            Text("comfy", fontWeight = FontWeight.ExtraBold, color = LocalAppColors.current.Br, fontSize = 36.sp)
            Text("studio", fontWeight = FontWeight.ExtraBold, color = LocalAppColors.current.Ac, fontSize = 36.sp)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "Native Android frontend for ComfyUI.\nGenerate images on your local AI server.",
            style = MaterialTheme.typography.bodyMedium.copy(color = LocalAppColors.current.Di, textAlign = TextAlign.Center),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(48.dp))
        FeatureRow(Icons.Default.AutoFixHigh, "15 Pipelines", "txt2img, img2img, Flux, SDXL, video and more")
        Spacer(Modifier.height(12.dp))
        FeatureRow(Icons.Default.PhotoLibrary, "Gallery", "Browse, search and compare your generations")
        Spacer(Modifier.height(12.dp))
        FeatureRow(Icons.Default.Bookmark, "Presets", "Save and reload your favorite settings")
        Spacer(Modifier.height(48.dp))
        OnboardingButton("Get Started →", onClick = onNext)
    }
}

@Composable
private fun StepServer(
    serverUrl: String,
    onUrlChange: (String) -> Unit,
    connected: Boolean,
    connecting: Boolean,
    onPing: () -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("🌐", fontSize = 52.sp)
        Spacer(Modifier.height(16.dp))
        Text("Connect to ComfyUI", fontWeight = FontWeight.ExtraBold, color = LocalAppColors.current.Br, fontSize = 24.sp)
        Spacer(Modifier.height(8.dp))
        Text(
            "Enter the URL of your ComfyUI server.\nStart ComfyUI with --listen 0.0.0.0",
            style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Di, textAlign = TextAlign.Center),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))
        OutlinedTextField(
            value = serverUrl,
            onValueChange = onUrlChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("ComfyUI URL", color = LocalAppColors.current.Di) },
            placeholder = { Text("http://192.168.1.100:8188", color = LocalAppColors.current.Mu) },
            singleLine = true,
            colors = outlinedTextFieldColors(),
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = LocalAppColors.current.Tx),
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onPing,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = when {
                    connecting -> LocalAppColors.current.Mu
                    connected  -> LocalAppColors.current.Ag
                    else       -> LocalAppColors.current.Ac
                }
            )
        ) {
            if (connecting) {
                CircularProgressIndicator(Modifier.size(16.dp), color = LocalAppColors.current.Br, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Testing connection…", color = LocalAppColors.current.Br)
            } else if (connected) {
                Text("✓ Connected!", color = Color(0xFF07090F), fontWeight = FontWeight.Bold)
            } else {
                Text("Test Connection", color = LocalAppColors.current.Br)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Tip: Make sure your phone and PC are on the same Wi-Fi network.",
            style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Mu, textAlign = TextAlign.Center),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(40.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, LocalAppColors.current.Ln),
            ) { Text("← Back", color = LocalAppColors.current.Di) }
            Button(
                onClick = onNext,
                modifier = Modifier.weight(2f),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = LocalAppColors.current.Ac),
            ) { Text(if (connected) "Continue →" else "Skip for now →") }
        }
    }
}

@Composable
private fun StepApiKey(
    apiKey: String,
    onKeyChange: (String) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit,
) {
    var showKey by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("🔑", fontSize = 52.sp)
        Spacer(Modifier.height(16.dp))
        Text("API Key (Optional)", fontWeight = FontWeight.ExtraBold, color = LocalAppColors.current.Br, fontSize = 24.sp)
        Spacer(Modifier.height(8.dp))
        Text(
            "If your ComfyUI server is secured with\n--api-key, enter it here. Otherwise skip.",
            style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Di, textAlign = TextAlign.Center),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))
        OutlinedTextField(
            value = apiKey,
            onValueChange = onKeyChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("API Key", color = LocalAppColors.current.Di) },
            placeholder = { Text("Leave blank if not using auth", color = LocalAppColors.current.Mu) },
            singleLine = true,
            colors = outlinedTextFieldColors(),
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = LocalAppColors.current.Tx),
            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showKey = !showKey }) {
                    Icon(
                        if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        null, tint = LocalAppColors.current.Di
                    )
                }
            }
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Start ComfyUI with: python main.py --api-key YOUR_KEY",
            style = MaterialTheme.typography.labelSmall.copy(
                color = LocalAppColors.current.Mu,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                textAlign = TextAlign.Center,
            ),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(40.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, LocalAppColors.current.Ln),
            ) { Text("← Back", color = LocalAppColors.current.Di) }
            Button(
                onClick = onNext,
                modifier = Modifier.weight(2f),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = LocalAppColors.current.Ac),
            ) { Text(if (apiKey.isNotBlank()) "Continue →" else "Skip →") }
        }
    }
}

@Composable
private fun StepReady(
    serverUrl: String,
    hasApiKey: Boolean,
    onDone: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("🚀", fontSize = 72.sp)
        Spacer(Modifier.height(24.dp))
        Text("All Set!", fontWeight = FontWeight.ExtraBold, color = LocalAppColors.current.Br, fontSize = 32.sp)
        Spacer(Modifier.height(12.dp))
        Text(
            "You're ready to start generating.",
            style = MaterialTheme.typography.bodyMedium.copy(color = LocalAppColors.current.Di, textAlign = TextAlign.Center),
        )
        Spacer(Modifier.height(32.dp))

        // Summary card
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(LocalAppColors.current.S2)
                .border(1.dp, LocalAppColors.current.Ln, RoundedCornerShape(12.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SummaryRow("Server", serverUrl.ifBlank { "Not configured" }, if (serverUrl.isNotBlank()) LocalAppColors.current.Ag else LocalAppColors.current.Ao)
            SummaryRow("Auth", if (hasApiKey) "API key set" else "No API key (open access)", if (hasApiKey) LocalAppColors.current.Ag else LocalAppColors.current.Mu)
        }

        Spacer(Modifier.height(16.dp))
        Text(
            "Tip: In the Settings tab you can add more server profiles and switch between them.",
            style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Mu, textAlign = TextAlign.Center),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(48.dp))
        OnboardingButton("Start Generating ⚡", onClick = onDone, color = LocalAppColors.current.Ag)
    }
}

@Composable
private fun SummaryRow(label: String, value: String, valueColor: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Di), modifier = Modifier.width(60.dp))
        Spacer(Modifier.width(8.dp))
        Text(value, style = MaterialTheme.typography.bodySmall.copy(color = valueColor), modifier = Modifier.weight(1f))
    }
}

@Composable
private fun FeatureRow(icon: ImageVector, title: String, desc: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(LocalAppColors.current.S2)
            .border(1.dp, LocalAppColors.current.Ln, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, tint = LocalAppColors.current.Ac, modifier = Modifier.size(24.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(color = LocalAppColors.current.Br, fontWeight = FontWeight.SemiBold))
            Text(desc, style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Di))
        }
    }
}

@Composable
private fun OnboardingButton(label: String, onClick: () -> Unit, color: Color = LocalAppColors.current.Ac) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color),
    ) {
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (color == LocalAppColors.current.Ag) Color(0xFF07090F) else LocalAppColors.current.Br)
    }
}
