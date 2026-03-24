package com.comfyui.studio.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.comfyui.studio.ui.theme.*

@Composable
fun HelpScreen() {
    var expandedSection by remember { mutableStateOf<String?>("getting_started") }

    Column(
        Modifier
            .fillMaxSize()
            .background(LocalAppColors.current.Bg)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 80.dp)
    ) {
        // Hero header
        Box(
            Modifier
                .fillMaxWidth()
                .background(LocalAppColors.current.S1)
                .padding(20.dp)
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("📖", fontSize = 28.sp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("User Manual", fontWeight = FontWeight.ExtraBold, color = LocalAppColors.current.Br, fontSize = 20.sp)
                        Text("ComfyUI Studio v3.7", style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Di))
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        val sections = listOf(
            HelpSection(
                id = "getting_started",
                icon = Icons.Default.RocketLaunch,
                title = "Getting Started",
                color = LocalAppColors.current.Ag,
                content = listOf(
                    HelpItem("1. Start ComfyUI on your PC",
                        "Run: python main.py --listen 0.0.0.0 --port 8188\n\nThe --listen 0.0.0.0 flag is required so your phone can reach the server over Wi-Fi."),
                    HelpItem("2. Connect on the same Wi-Fi",
                        "Your phone and PC must be on the same local network. Find your PC's IP in Windows: Settings → Network → Wi-Fi → Properties → IPv4 address."),
                    HelpItem("3. Enter the server URL",
                        "Go to Settings → Server. Enter http://YOUR_PC_IP:8188 and tap Ping Server to verify the connection."),
                    HelpItem("4. Fetch your models",
                        "Tap ↻ Fetch All Model Lists in Settings. This loads all your checkpoints, LoRAs, VAEs, etc. into the dropdown menus."),
                    HelpItem("5. Generate your first image",
                        "Go to Generate → select a pipeline → pick a checkpoint → write a prompt → tap Generate!"),
                )
            ),
            HelpSection(
                id = "pipelines",
                icon = Icons.Default.AutoFixHigh,
                title = "Pipelines",
                color = LocalAppColors.current.Ac,
                content = listOf(
                    HelpItem("txt2img", "Generate an image from a text prompt. The most basic and common pipeline."),
                    HelpItem("img2img", "Transform an existing image guided by your prompt. Upload a source image and set denoise strength (lower = closer to original)."),
                    HelpItem("Inpaint", "Paint over parts of an image to replace them. Upload an image, draw a mask with the brush tool, then describe what should replace the masked area."),
                    HelpItem("Upscale", "Increase the resolution of an image. Upload an image and choose an upscale model and factor."),
                    HelpItem("SDXL", "Stable Diffusion XL — higher quality 1024×1024 images. Requires SDXL checkpoint. Supports a refiner pass."),
                    HelpItem("Flux", "Flux.1 model pipeline. Requires a Flux checkpoint (flux1-dev, flux1-schnell). Uses guidance scale and model shift parameters."),
                    HelpItem("SD3", "Stable Diffusion 3. Requires an SD3 checkpoint. Supports multiple SD3 variants."),
                    HelpItem("Video (SVD)", "Stable Video Diffusion. Animates a still image into a short video clip. Requires an SVD checkpoint. Outputs a GIF/video."),
                    HelpItem("AnimateDiff", "Animate a model using AnimateDiff motion modules. Requires an AnimateDiff model. Good for short looping animations."),
                    HelpItem("Depth ControlNet", "Uses a depth map to guide composition. Upload a reference image and select a ControlNet model."),
                    HelpItem("BG Remove", "Removes the background from an image using the REMBG node in ComfyUI."),
                    HelpItem("Qwen Edit / Qwen t2i", "Multimodal pipelines using Qwen 2.5 VL model. Requires specific Qwen CLIP and LoRA files."),
                    HelpItem("Lumina2 / Z-Turbo", "Next-gen model pipelines. Require specific GGUF/UNET model files."),
                )
            ),
            HelpSection(
                id = "workflow_modes",
                icon = Icons.Default.Schema,
                title = "Workflow Modes",
                color = LocalAppColors.current.Av,
                content = listOf(
                    HelpItem("AUTO mode", "ComfyUI Studio builds the workflow JSON automatically from your selected pipeline, models, and settings. Use this for the built-in pipelines."),
                    HelpItem("JSON mode", "Load a custom API-format workflow JSON file from your ComfyUI output folder. Use this to run any custom workflow you've built in ComfyUI's node editor.\n\nSet the Workflow Path in Settings → Server, then tap Browse Remote Workflows to pick a JSON file."),
                    HelpItem("LIVE mode", "Fetches the workflow currently open in the ComfyUI web UI and runs it with your prompt/seed injected. Great for quick iteration without switching apps."),
                    HelpItem("JSON Node IDs", "In JSON/LIVE mode you can override which node IDs receive the positive prompt, negative prompt, K-Sampler settings, and latent size. This is useful if your workflow has non-standard node numbering."),
                )
            ),
            HelpSection(
                id = "models",
                icon = Icons.Default.Storage,
                title = "Models & Files",
                color = LocalAppColors.current.Ao,
                content = listOf(
                    HelpItem("Checkpoints", "The main model file (.safetensors, .ckpt). Places in ComfyUI/models/checkpoints/. Select with the Checkpoint dropdown."),
                    HelpItem("VAE", "Variational AutoEncoder — affects color and detail of decoded images. Place in ComfyUI/models/vae/. Use 'default' to use the VAE baked into the checkpoint."),
                    HelpItem("CLIP / Text Encoder", "Text encoder used by Flux, SD3, and some other models. Place in ComfyUI/models/clip/. Use 'default' for standard SD 1.5 / SDXL models."),
                    HelpItem("UNET / GGUF", "Separate model weights for Flux and Lumina2 pipelines. Place in ComfyUI/models/unet/."),
                    HelpItem("LoRA", "Low-Rank Adaptation — fine-tunes the model towards a style or subject. Place in ComfyUI/models/loras/. You can stack multiple LoRAs with individual strength sliders."),
                    HelpItem("ControlNet", "Guides generation based on structural input like depth, pose, or edges. Place in ComfyUI/models/controlnet/."),
                    HelpItem("Upscale Models", "Super-resolution models (e.g. RealESRGAN). Place in ComfyUI/models/upscale_models/."),
                )
            ),
            HelpSection(
                id = "generation_settings",
                icon = Icons.Default.Tune,
                title = "Generation Settings",
                color = LocalAppColors.current.Ac,
                content = listOf(
                    HelpItem("Steps", "Number of denoising steps. More steps = more detail but slower. Typical range: 15–30 for most samplers. LCM/Turbo models use 4–8 steps."),
                    HelpItem("CFG Scale", "Classifier-Free Guidance. How strongly the image follows your prompt. Higher = closer to prompt but can over-saturate. Typical: 5–9. Flux uses ~3.5."),
                    HelpItem("Denoise", "Only used in img2img. 1.0 = ignore the input image completely. 0.4 = preserve most of the input image."),
                    HelpItem("Sampler", "Algorithm used for denoising steps. Euler A is a good default. DPM++ 2M Karras is popular for quality. LCM is for fast models."),
                    HelpItem("Scheduler", "How the noise is distributed over steps. Karras tends to be sharper. Normal is the default."),
                    HelpItem("Seed", "Controls randomness. Same seed + same settings = same image. Set to -1 for a random seed each time."),
                    HelpItem("Width & Height", "Output image resolution. Standard SD 1.5 uses 512×512 or 512×768. SDXL uses 1024×1024. Flux supports any resolution."),
                    HelpItem("Batch Size", "Generate multiple images in one run. Increases VRAM usage."),
                )
            ),
            HelpSection(
                id = "prompting",
                icon = Icons.Default.Edit,
                title = "Prompting Tips",
                color = LocalAppColors.current.Av,
                content = listOf(
                    HelpItem("Positive Prompt", "Describe what you want to see. Use commas to separate concepts. Earlier words have more weight in most models.\n\nExample: portrait of a young woman, sunset lighting, photorealistic, sharp focus"),
                    HelpItem("Negative Prompt", "Describe what you DON'T want. Common negatives: ugly, blurry, watermark, low quality, worst quality, deformed hands"),
                    HelpItem("Style Tags", "Tap the style tag chips below the prompt to quickly add quality modifiers. Multiple tags can be combined."),
                    HelpItem("Prompt Enhancer", "Tap ✨ to automatically append quality booster keywords suited to your current pipeline. Works well as a starting point."),
                    HelpItem("Prompt History", "Your last 30 prompts are saved. Access them in the Presets tab → Prompt History. Tap any entry to reload it."),
                    HelpItem("Attention syntax", "ComfyUI supports (word:1.3) to increase attention and (word:0.7) to decrease it. Use [word] for slight decrease and (word) for slight increase."),
                )
            ),
            HelpSection(
                id = "gallery",
                icon = Icons.Default.PhotoLibrary,
                title = "Gallery & Feed",
                color = LocalAppColors.current.Ag,
                content = listOf(
                    HelpItem("Gallery", "All generated images are saved to the local database. Browse, search by prompt keyword, filter by model or date."),
                    HelpItem("Image Details", "Tap any image to view full details: prompt, model, steps, CFG, seed, sampler, and generation time."),
                    HelpItem("Batch Select & Delete", "Tap the checkbox icon to enter batch mode. Select multiple images and delete them all at once."),
                    HelpItem("Compare Mode", "Tap the compare icon to select 2 images side-by-side for visual comparison."),
                    HelpItem("Feed", "The Feed tab shows your live generation stream in real time — newest images at the top. Limited to last 50 generations per session."),
                )
            ),
            HelpSection(
                id = "presets",
                icon = Icons.Default.Bookmark,
                title = "Presets & History",
                color = LocalAppColors.current.Ao,
                content = listOf(
                    HelpItem("Saving a Preset", "In the Presets tab, tap + to save your current settings (pipeline, model, sampler, prompts, LoRAs, dimensions) as a named preset."),
                    HelpItem("Loading a Preset", "Tap the download icon on any preset to instantly restore all its settings to the Generate screen."),
                    HelpItem("Generation Queue", "Tap + Queue in the Generate tab to add the current config to a local queue. Then tap Run Queue to process them sequentially."),
                )
            ),
            HelpSection(
                id = "server_profiles",
                icon = Icons.Default.Dns,
                title = "Multiple Servers",
                color = LocalAppColors.current.Ac,
                content = listOf(
                    HelpItem("Server Profiles", "You can save multiple ComfyUI server configurations (home PC, cloud server, etc.) in Settings → Server Profiles."),
                    HelpItem("Switching Servers", "Tap any saved profile in the list to instantly switch to that server. The app will automatically reconnect."),
                    HelpItem("Profile Details", "Each profile stores the server URL and its API key (if any) independently."),
                )
            ),
            HelpSection(
                id = "troubleshooting",
                icon = Icons.Default.BugReport,
                title = "Troubleshooting",
                color = LocalAppColors.current.Ar,
                content = listOf(
                    HelpItem("Cannot connect to server",
                        "• Make sure ComfyUI is running with --listen 0.0.0.0\n• Phone and PC must be on the same Wi-Fi network\n• Check that your firewall allows port 8188\n• Try pinging the IP from your phone's browser: http://YOUR_IP:8188\n• If using a VPN, disconnect it and try again"),
                    HelpItem("Generation fails immediately",
                        "• Check that you have a checkpoint selected\n• Fetch model lists in Settings and confirm files appear\n• Check the ComfyUI console for error details\n• Verify the workflow mode matches your setup"),
                    HelpItem("'No output images found' error",
                        "• Your workflow may not have a SaveImage node\n• In JSON mode, make sure the JSON is in API format (not the visual editor format)\n• Check the ComfyUI console for the actual error"),
                    HelpItem("WebSocket disconnects frequently",
                        "• The app falls back to HTTP polling automatically\n• Check that your router doesn't have aggressive connection timeouts\n• Try switching to a wired connection on the PC side"),
                    HelpItem("Models not showing in dropdowns",
                        "• Tap ↻ Fetch All Model Lists in Settings\n• Make sure the files are in the correct ComfyUI subfolder\n• ComfyUI must be running when you fetch"),
                    HelpItem("Images generate but look wrong",
                        "• Wrong pipeline selected for the model type\n• Try a different sampler/scheduler combination\n• Check your negative prompt — it may be too aggressive\n• Verify the VAE is compatible with the checkpoint"),
                )
            ),
        )

        sections.forEach { section ->
            val isExpanded = expandedSection == section.id
            HelpSectionCard(
                section = section,
                isExpanded = isExpanded,
                onToggle = { expandedSection = if (isExpanded) null else section.id }
            )
        }

        // Version footer
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
            Text(
                "ComfyUI Studio v3.7 — Native Android frontend for ComfyUI",
                style = MaterialTheme.typography.labelSmall.copy(color = LocalAppColors.current.Mu),
                modifier = Modifier.align(Alignment.Center)
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun HelpSectionCard(section: HelpSection, isExpanded: Boolean, onToggle: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(LocalAppColors.current.S2)
            .border(1.dp, if (isExpanded) section.color.copy(alpha = 0.4f) else LocalAppColors.current.Ln, RoundedCornerShape(12.dp))
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(section.color.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(section.icon, null, tint = section.color, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(
                section.title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = LocalAppColors.current.Br,
                    fontWeight = if (isExpanded) FontWeight.Bold else FontWeight.SemiBold
                ),
                modifier = Modifier.weight(1f)
            )
            Icon(
                if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                null,
                tint = LocalAppColors.current.Di,
                modifier = Modifier.size(20.dp)
            )
        }

        if (isExpanded) {
            HorizontalDivider(color = LocalAppColors.current.Ln, modifier = Modifier.padding(horizontal = 14.dp))
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                section.content.forEach { item ->
                    HelpItemCard(item)
                }
            }
        }
    }
}

@Composable
private fun HelpItemCard(item: HelpItem) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(LocalAppColors.current.S3)
            .padding(12.dp)
    ) {
        Text(
            item.title,
            style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Ac, fontWeight = FontWeight.SemiBold)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            item.body,
            style = MaterialTheme.typography.bodySmall.copy(color = LocalAppColors.current.Tx, lineHeight = 18.sp),
        )
    }
}

private data class HelpSection(
    val id: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val color: Color,
    val content: List<HelpItem>,
)

private data class HelpItem(val title: String, val body: String)
