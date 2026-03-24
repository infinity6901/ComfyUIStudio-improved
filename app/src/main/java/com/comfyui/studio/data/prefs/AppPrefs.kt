package com.comfyui.studio.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("comfy_prefs")

object PrefKeys {
    val SERVER_URL      = stringPreferencesKey("server_url")
    val WF_PATH         = stringPreferencesKey("wf_path")
    val PIPELINE        = stringPreferencesKey("pipeline")
    val WF_MODE         = stringPreferencesKey("wf_mode")
    val THEME           = stringPreferencesKey("theme")
    val SOUND_ENABLED   = booleanPreferencesKey("sound_enabled")
    val SEL_CK          = stringPreferencesKey("sel_ck")
    val SEL_VAE         = stringPreferencesKey("sel_vae")
    val SEL_TE          = stringPreferencesKey("sel_te")
    val SEL_GGUF        = stringPreferencesKey("sel_gguf")
    val SAMPLER         = stringPreferencesKey("sampler")
    val SCHEDULER       = stringPreferencesKey("scheduler")
    val STEPS           = intPreferencesKey("steps")
    val CFG             = floatPreferencesKey("cfg")
    val DENOISE         = floatPreferencesKey("denoise")
    val WIDTH           = intPreferencesKey("width")
    val HEIGHT          = intPreferencesKey("height")
    val BATCH           = intPreferencesKey("batch")
    val SEED            = longPreferencesKey("seed")
    val POS_PROMPT      = stringPreferencesKey("pos_prompt")
    val NEG_PROMPT      = stringPreferencesKey("neg_prompt")
    val PRESETS_JSON    = stringPreferencesKey("presets_json")
    val PROMPT_HIST     = stringPreferencesKey("prompt_hist")
    val FILES_CK        = stringPreferencesKey("files_ck")
    val FILES_VAE       = stringPreferencesKey("files_vae")
    val FILES_CLIP      = stringPreferencesKey("files_clip")
    val FILES_UNET      = stringPreferencesKey("files_unet")
    val FILES_LORA      = stringPreferencesKey("files_lora")
    val FILES_UPSCALE   = stringPreferencesKey("files_upscale")
    val FILES_CN        = stringPreferencesKey("files_cn")
    val FILES_AD        = stringPreferencesKey("files_ad")
    val LORA_ROWS_JSON  = stringPreferencesKey("lora_rows")
    val JSON_LIST       = stringPreferencesKey("json_list")
    val SEL_JSON        = stringPreferencesKey("sel_json")
    val STYLE_TAGS      = stringPreferencesKey("style_tags")
    val FLUX_SHIFT      = floatPreferencesKey("flux_shift")
    val INPAINT_BRUSH   = floatPreferencesKey("inpaint_brush")
    val REMOTE_WF_PATH  = stringPreferencesKey("remote_wf_path")
    val GEN_QUEUE_JSON  = stringPreferencesKey("gen_queue_json")
    val API_KEY         = stringPreferencesKey("api_key")
    val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    val SERVER_PROFILES = stringPreferencesKey("server_profiles")
    val ACTIVE_PROFILE  = longPreferencesKey("active_profile")
}

class AppPrefs(private val context: Context) {
    private val ds = context.dataStore

    fun <T> observe(key: Preferences.Key<T>, default: T): Flow<T> =
        ds.data.map { it[key] ?: default }

    suspend fun <T> get(key: Preferences.Key<T>, default: T): T {
        var value = default
        ds.data.map { it[key] ?: default }.collect { value = it; return@collect }
        return value
    }

    suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        ds.edit { it[key] = value }
    }

    suspend fun setAll(block: MutablePreferences.() -> Unit) {
        ds.edit(block)
    }
}
