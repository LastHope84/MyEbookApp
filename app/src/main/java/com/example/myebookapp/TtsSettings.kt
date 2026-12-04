package com.example.myebookapp

import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** An installed speech engine, as Android reports it. A null package is the phone's default. */
internal data class TtsEngineOption(val packageName: String?, val label: String)

/**
 * The engines installed on this phone. Android 11 and later hide other apps, so
 * the manifest asks for TTS services by intent; without that this list is empty
 * no matter how many engines are installed.
 */
internal fun installedTtsEngines(context: Context): List<TtsEngineOption> {
    val found = runCatching {
        context.packageManager
            .queryIntentServices(Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), 0)
            .mapNotNull { it.serviceInfo }
            .filter { it.packageName != context.packageName }
            .map { service ->
                val label = runCatching {
                    service.loadLabel(context.packageManager).toString()
                }.getOrDefault(service.packageName)
                TtsEngineOption(service.packageName, label.ifBlank { service.packageName })
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }.getOrDefault(emptyList())
    return listOf(TtsEngineOption(null, "System default")) + found
}

/**
 * Languages to offer when an engine has no voice list to choose from. Some
 * engines — SherpaTTS among them — hand the phone a set of languages only, and
 * pick the actual voice from inside their own app.
 */
private val candidateLanguages: List<Locale> = listOf(
    "en", "it", "de", "fr", "es", "pt", "nl", "sv", "no", "da", "fi", "is",
    "pl", "cs", "sk", "hu", "ro", "bg", "el", "ru", "uk", "tr", "ar", "he",
    "fa", "hi", "bn", "ta", "te", "ml", "ja", "ko", "zh", "vi", "th", "id",
    "ms", "ca", "hr", "sr", "sl", "lt", "lv", "et", "sw", "af", "sq", "mk"
).map { Locale(it) }

object TtsPrefs {
    private const val PREFS = "tts_prefs"
    private const val KEY_VOICE = "voice_name"
    private const val KEY_LOCALE = "locale_tag"
    private const val KEY_ENGINE = "engine_package"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun voiceName(context: Context): String? = prefs(context).getString(KEY_VOICE, null)

    fun localeTag(context: Context): String? = prefs(context).getString(KEY_LOCALE, null)

    /** The package of the chosen speech engine, or null for the phone's default. */
    fun engine(context: Context): String? = prefs(context).getString(KEY_ENGINE, null)

    fun engineLabel(context: Context): String {
        val packageName = engine(context) ?: return "System default"
        return runCatching {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(packageName)
    }

    /**
     * Voice names and language tags belong to one engine; carrying them over to
     * another would ask it for something it has never heard of.
     */
    fun saveEngine(context: Context, packageName: String?) {
        if (packageName == engine(context)) return
        val editor = prefs(context).edit().putString(KEY_ENGINE, packageName)
        if (packageName != engine(context)) editor.remove(KEY_VOICE).remove(KEY_LOCALE)
        editor.apply()
    }

    fun save(context: Context, voiceName: String?, localeTag: String?) {
        prefs(context).edit()
            .putString(KEY_VOICE, voiceName)
            .putString(KEY_LOCALE, localeTag)
            .apply()
    }

    fun saveLanguage(context: Context, code: String) = save(context, null, code)

    fun summary(context: Context): String {
        val engine = engineLabel(context)
        val tag = localeTag(context) ?: return engine
        val locale = Locale.forLanguageTag(tag)
        val name = voiceName(context) ?: return "$engine • ${locale.displayName}"
        return "$engine • ${locale.displayName} • $name"
    }

    /**
     * Applies the saved language and voice to [engine]. Returns false only when
     * there is no engine at all: a language the engine will not take is not
     * fatal, because the engine can still speak in its own language and refusing
     * to read would be worse than reading the wrong voice.
     */
    fun apply(engine: TextToSpeech?, context: Context): Boolean {
        engine ?: return false
        val tag = localeTag(context) ?: return true
        val locale = Locale.forLanguageTag(tag)
        val result = runCatching { engine.setLanguage(locale) }
            .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            LibraryScanner.logTts(context, "engine refused $tag ($result); keeping its own language")
        }
        val name = voiceName(context)
        if (name != null) {
            runCatching { engine.voices?.firstOrNull { it.name == name }?.let { engine.voice = it } }
        }
        return true
    }
}

@Composable
fun TtsSettingsSection() {
    val context = LocalContext.current
    var showEnginePicker by remember { mutableStateOf(false) }
    var showVoicePicker by remember { mutableStateOf(false) }
    var summary by remember { mutableStateOf(TtsPrefs.summary(context)) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Speech engine", style = MaterialTheme.typography.bodyLarge)
            Text(
                TtsPrefs.engineLabel(context),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = { showEnginePicker = true }) { Text("Choose") }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Voice and language", style = MaterialTheme.typography.bodyLarge)
            Text(
                summary,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = { showVoicePicker = true }) { Text("Choose") }
    }

    if (showEnginePicker) {
        TtsEnginePickerDialog(onDismiss = {
            showEnginePicker = false
            summary = TtsPrefs.summary(context)
        })
    }
    if (showVoicePicker) {
        TtsVoicePickerDialog(onDismiss = {
            showVoicePicker = false
            summary = TtsPrefs.summary(context)
        })
    }
}

@Composable
private fun TtsEnginePickerDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val engines = remember { installedTtsEngines(context) }
    val current = TtsPrefs.engine(context)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Speech engine") },
        text = {
            Column {
                Text(
                    "Which app reads aloud. Engines installed on this phone appear here, " +
                        "including the one the phone uses by default.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(engines, key = { it.packageName ?: "" }) { engine ->
                        TextButton(
                            onClick = {
                                TtsPrefs.saveEngine(context, engine.packageName)
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(engine.label, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    if (engine.packageName == null) "The one Android uses for everything else"
                                    else engine.packageName + if (engine.packageName == current) " • in use" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                if (engines.size == 1) {
                    Text(
                        "No other engine is installed. An engine can be installed like any other app.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun TtsVoicePickerDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val enginePackage = TtsPrefs.engine(context)
    var voices by remember { mutableStateOf<List<Voice>>(emptyList()) }
    var languages by remember { mutableStateOf<List<Locale>>(emptyList()) }
    var ready by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    val engineRef = remember { mutableStateOf<TextToSpeech?>(null) }
    val scope = rememberCoroutineScope()

    DisposableEffect(enginePackage) {
        // Engine package is the third argument, so the listener comes second;
        // a trailing lambda would land in the wrong slot.
        val engine = TextToSpeech(context, { status ->
            val instance = engineRef.value
            if (status == TextToSpeech.SUCCESS && instance != null) {
                ready = true
                voices = instance.voices
                    ?.sortedWith(compareBy({ it.locale.displayName }, { it.name }))
                    .orEmpty()
                if (voices.isEmpty()) {
                    // No voice list: ask which languages it will accept, one by one.
                    scope.launch {
                        languages = withContext(Dispatchers.IO) {
                            candidateLanguages.filter { locale ->
                                runCatching { instance.isLanguageAvailable(locale) }
                                    .getOrDefault(-1) >= TextToSpeech.LANG_AVAILABLE
                            }
                        }
                    }
                }
            } else if (status != TextToSpeech.SUCCESS) {
                error = "The chosen speech engine could not be started."
            }
        }, enginePackage)
        engineRef.value = engine
        onDispose {
            runCatching { engine.stop() }
            runCatching { engine.shutdown() }
            engineRef.value = null
        }
    }

    val filteredVoices = voices.filter { voice ->
        query.isBlank() ||
            voice.locale.displayName.contains(query, ignoreCase = true) ||
            voice.locale.toLanguageTag().contains(query, ignoreCase = true) ||
            voice.name.contains(query, ignoreCase = true)
    }
    val filteredLanguages = languages.filter { locale ->
        query.isBlank() ||
            locale.displayName.contains(query, ignoreCase = true) ||
            locale.toLanguageTag().contains(query, ignoreCase = true)
    }
    val languageOnly = ready && voices.isEmpty()
    val currentLocale = TtsPrefs.localeTag(context)
    val currentVoice = TtsPrefs.voiceName(context)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (languageOnly) "Read aloud language" else "Read aloud voice") },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(if (languageOnly) "Search languages" else "Search languages or voices") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = {
                    TtsPrefs.save(context, null, null)
                    onDismiss()
                }) { Text(if (enginePackage == null) "Use system default" else "Use the engine's own choice") }

                if (languageOnly) {
                    Text(
                        "This engine offers languages rather than voices. The voice itself — the model — " +
                            "is chosen inside the engine's own app.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                        items(filteredLanguages, key = { it.toLanguageTag() }) { locale ->
                            TextButton(
                                onClick = {
                                    TtsPrefs.saveLanguage(context, locale.toLanguageTag())
                                    onDismiss()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(locale.displayName, style = MaterialTheme.typography.bodyLarge)
                                    if (locale.toLanguageTag() == currentLocale) {
                                        Spacer(Modifier.weight(1f))
                                        Text("✓", color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                    if (ready && filteredLanguages.isEmpty()) {
                        Text(
                            "This engine did not list any language for the app to choose. " +
                                "Choose the language and model in the engine's own app; " +
                                "read aloud will use that choice.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    return@Column
                }

                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(filteredVoices, key = { it.name }) { voice ->
                        TextButton(
                            onClick = {
                                TtsPrefs.save(context, voice.name, voice.locale.toLanguageTag())
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(voice.locale.displayName, style = MaterialTheme.typography.bodyLarge)
                                    if (voice.name == currentVoice) {
                                        Spacer(Modifier.weight(1f))
                                        Text("✓", color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Text(
                                    voice.name + if (voice.isNetworkConnectionRequired) " • needs internet" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
