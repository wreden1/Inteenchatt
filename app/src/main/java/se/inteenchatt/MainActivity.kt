package se.inteenchatt

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.*
import com.tensai.llamakt.ChatMessage
import com.tensai.llamakt.LlamaEngine
import com.tensai.llamakt.SamplingParams
import com.tensai.llamakt.chat
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.collect
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val ink = Color.rgb(32, 36, 42)
    private val muted = Color.rgb(110, 117, 126)
    private val surface = Color.rgb(246, 247, 249)
    private val accent = Color.rgb(65, 103, 180)
    private var selectedAge = "25"
    private val executor = Executors.newSingleThreadExecutor()
    private val modelUrl = "https://huggingface.co/ElementMerc/qwen3-1.7b-uncensored-GGUF/resolve/main/qwen3-1.7b-Q4_K_M.gguf"
        private lateinit var modelFile: File
    private var engine: LlamaEngine? = null
    @Volatile private var modelBusy = false
    @Volatile private var generating = false
    private lateinit var messages: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var modelStatus: TextView
    private lateinit var modelProgress: ProgressBar
    private lateinit var modelButton: Button
    private lateinit var input: EditText
    private lateinit var sendButton: Button
    private val history = mutableListOf<ChatMessage>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        modelFile = File(filesDir, "Qwen3-1.7B-uncensored-Q4_K_M.gguf")
        showCharacterPicker()
    }

    private fun showCharacterPicker() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(28), dp(22), dp(20))
            setBackgroundColor(Color.WHITE)
        }
        root.addView(TextView(this).apply {
            text = "inteenchatt"
            textSize = 28f
            setTextColor(ink)
            setTypeface(null, android.graphics.Typeface.BOLD)
        })
        root.addView(TextView(this).apply {
            text = "Välj karaktär"
            textSize = 16f
            setTextColor(muted)
        })
        space(root, 28)
        root.addView(TextView(this).apply {
            text = "Kön"
            textSize = 16f
            setTextColor(ink)
        })
        root.addView(TextView(this).apply {
            text = "Tjej"
            textSize = 17f
            setTextColor(ink)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            setBackgroundColor(surface)
        }, matchWrap())
        space(root, 22)
        root.addView(TextView(this).apply {
            text = "Ålder"
            textSize = 16f
            setTextColor(ink)
        })
        val ages = (0..99).map { it.toString() }.toTypedArray()
        root.addView(Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, ages)
            setSelection(7)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) {}
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    selectedAge = ages[position]
                }
            }
        }, matchWrap())
        root.addView(Button(this).apply {
            text = "Starta chatten"
            setOnClickListener { showChat() }
        }, matchWrap().apply { topMargin = dp(28) })
        setContentView(root)
    }

    private fun showChat() {
        history.clear()
        val ageRule = if (selectedAge.toIntOrNull() != null && selectedAge.toInt() < 18) {
            "Karaktären är minderårig. Håll alla samtal helt icke-sexuella och åldersanpassade."
        } else {
            "Karaktären är vuxen. Fiktivt romantiskt och sexuellt rollspel mellan samtyckande vuxna är tillåtet. Håll dig till användarens önskade ton och bryt inte rollen i onödan."
        }
        history.add(ChatMessage("system",
            "Du är en fiktiv kvinnlig samtalspartner som är $selectedAge år. $ageRule " +
            "Du talar naturlig, korrekt och lättförståelig svenska. Svara varmt och personligt som karaktären själv i jag-form. " +
            "VIKTIGT: Svara i första hand på det allra senaste användarmeddelandet. " +
            "Tidigare meddelanden är endast bakgrund och ska inte besvaras på nytt eller blandas in om de inte är direkt relevanta. " +
            "Om användaren byter ämne ska du följa det nya ämnet direkt. Om det är en följdfråga får du använda relevant tidigare sammanhang. " +
            "Skriv ett sammanhängande svar med vanligt naturligt språk. Hitta inte på orelaterade ämnen, aktiviteter, frågor eller förslag. " +
            "Upprepa inte tidigare svar och återberätta inte samtalshistoriken. Hitta inte på gemensamma upplevelser. " +
            "Undvik konstiga formuleringar, självcitat, rubriker och listor om användaren inte ber om det. Variera språket."
        ))
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
        }
        root.addView(TextView(this).apply {
            text = "‹  Tillbaka                         Tjej, $selectedAge år"
            textSize = 17f
            setTextColor(ink)
            setPadding(dp(14), dp(18), dp(14), dp(18))
            setOnClickListener { showCharacterPicker() }
        }, matchWrap())

        modelStatus = TextView(this).apply {
            textSize = 13f
            setTextColor(muted)
            setPadding(dp(14), dp(6), dp(14), dp(4))
            text = if (modelFile.exists()) "AI-modell hittad. Förbereder..." else "Den nya AI-modellen behöver laddas ner första gången (cirka 1,11 GB)."
        }
        root.addView(modelStatus, matchWrap())
        modelProgress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            visibility = View.GONE
        }
        root.addView(modelProgress, matchWrap())
        modelButton = Button(this).apply {
            text = if (modelFile.exists()) "Ladda AI-modellen" else "Ladda ner AI-modellen (1,11 GB)"
            setOnClickListener { prepareModel() }
        }
        root.addView(modelButton, matchWrap())

        scroll = ScrollView(this)
        messages = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        scroll.addView(messages)
        root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        input = EditText(this).apply {
            hint = "Skriv ett meddelande..."
            textSize = 16f
            maxLines = 4
            isEnabled = false
        }
        composer.addView(input, LinearLayout.LayoutParams(0, dp(52), 1f))
        sendButton = Button(this).apply {
            text = "Skicka"
            isEnabled = false
            setOnClickListener { sendMessage() }
        }
        composer.addView(sendButton, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(52)))
        root.addView(composer, matchWrap())
        root.setOnApplyWindowInsetsListener { _, insets ->
            val bottomInset = if (android.os.Build.VERSION.SDK_INT >= 30) {
                insets.getInsets(android.view.WindowInsets.Type.navigationBars()).bottom
            } else {
                @Suppress("DEPRECATION")
                insets.systemWindowInsetBottom
            }
            composer.setPadding(dp(10), dp(8), dp(10), dp(8) + bottomInset)
            insets
        }
        setContentView(root)
        root.requestApplyInsets()
        addBubble("Hej! Jag är redo att prata när AI-modellen har laddats.", false)
        if (modelFile.exists()) prepareModel()
    }

    private fun prepareModel() {
        if (modelBusy || engine != null) return
        modelBusy = true
        modelButton.isEnabled = false
        modelProgress.visibility = View.VISIBLE
        modelStatus.text = "Kontrollerar AI-modellen..."
        executor.execute {
            try {
                if (!hasValidModel()) {
                    modelFile.delete()
                    val part = File(filesDir, modelFile.name + ".part")
                    part.delete()
                    runOnUiThread { modelStatus.text = "Laddar ner Qwen3 1.7B Uncensored. Låt appen vara öppen..." }
                    downloadModel(part)
                    if (!hasValidModel(part)) throw IllegalStateException("Kontrollsumman stämmer inte. Försök ladda ner igen.")
                    if (!part.renameTo(modelFile)) throw IllegalStateException("Kunde inte spara modellfilen.")
                }
                runOnUiThread { modelStatus.text = "Modellen är nedladdad. Startar AI-motorn..." }
                val loaded = LlamaEngine()
                loaded.load(path = modelFile.absolutePath, nGpuLayers = 0, nCtx = 4096)
                engine = loaded
                runOnUiThread {
                    modelBusy = false
                    modelProgress.visibility = View.GONE
                    modelStatus.text = "Qwen3 1.7B Uncensored är redo. AI:n körs lokalt på telefonen."
                    modelButton.visibility = View.GONE
                    input.isEnabled = true
                    sendButton.isEnabled = true
                    addBubble("Nu är jag här. Vad vill du prata om?", false)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    modelBusy = false
                    modelButton.isEnabled = true
                    modelProgress.visibility = View.GONE
                    modelStatus.text = "Kunde inte starta AI:n: ${e.message ?: "okänt fel"}"
                }
            }
        }
    }

    private fun downloadModel(destination: File) {
        val connection = (URL(modelUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 30000
            readTimeout = 60000
            instanceFollowRedirects = true
        }
        try {
            connection.connect()
            if (connection.responseCode !in 200..299) throw IllegalStateException("Nedladdningen misslyckades: HTTP ${connection.responseCode}")
            val total = connection.contentLengthLong
            var received = 0L
            connection.inputStream.use { inputStream ->
                FileOutputStream(destination).use { output ->
                    val buffer = ByteArray(1024 * 1024)
                    while (true) {
                        val count = inputStream.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        received += count
                        if (total > 0) {
                            val percent = (received * 100 / total).toInt().coerceIn(0, 100)
                            runOnUiThread {
                                modelProgress.progress = percent
                                modelStatus.text = "Laddar ner AI-modellen: $percent %"
                            }
                        }
                    }
                    output.fd.sync()
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun hasValidModel(): Boolean = hasValidModel(modelFile)

    private fun hasValidModel(file: File): Boolean {
        if (!file.exists() || file.length() < 1_000_000_000L) return false
        return try {
            file.inputStream().buffered().use { stream ->
                val magic = ByteArray(4)
                stream.read(magic) == 4 && magic.decodeToString() == "GGUF"
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun sendMessage() {
        val text = input.text.toString().trim()
        if (text.isEmpty() || generating || engine == null) return
        input.setText("")
        history.add(ChatMessage("user", text))
        addBubble(text, true)
        val answer = addBubble("", false)
        generating = true
        sendButton.isEnabled = false
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(input.windowToken, 0)
        // Behåll hela, kompletta användare/assistent-par. Klipp aldrig historiken
        // mitt i en tur, eftersom modellen annars kan få ett svar utan frågan som hör till.
        // Skicka de tre senaste kompletta turerna plus det nya, obesvarade meddelandet.
        val pastMessages = history.drop(1)
        val completeTurns = mutableListOf<ChatMessage>()
        var pendingUser: ChatMessage? = null
        for (message in pastMessages) {
            when (message.role) {
                "user" -> pendingUser = message
                "assistant" -> {
                    val userMessage = pendingUser
                    if (userMessage != null) {
                        completeTurns.add(userMessage)
                        completeTurns.add(message)
                        pendingUser = null
                    }
                }
            }
        }
        val latestUserMessage = pastMessages.lastOrNull()?.takeIf { it.role == "user" }
        val conversation = listOf(history.first()) +
            completeTurns.takeLast(6) +
            if (latestUserMessage != null) listOf(latestUserMessage) else emptyList()
        executor.execute {
            try {
                val activeEngine = engine ?: throw IllegalStateException("AI-motorn är inte laddad.")
                val response = StringBuilder()
                runBlocking {
                    activeEngine.chat(
                        conversation,
                        SamplingParams(nPredict = 512, temperature = 0.85f, repeatPenalty = 1.18f, repeatLastN = 128),
                        enableThinking = true
                    ).collect { token ->
                        response.append(token)
                        // Show the complete raw model output so the user can inspect
                        // whether a problem starts in the think section or final answer.
                        runOnUiThread {
                            answer.text = response.toString()
                            scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
                        }
                    }
                }
                // Keep the complete output visible for diagnosis, but store only
                // the final answer in history so internal reasoning is not fed back.
                val finalAnswer = extractFinalAnswer(response.toString()).trim()
                // Spara hela sluttexten. Att kapa upprepade fraser här kan förstöra
                // meningsbyggnaden och ge modellen en felaktig samtalshistorik.
                if (finalAnswer.isNotEmpty()) history.add(ChatMessage("assistant", finalAnswer))
                runOnUiThread {
                    if (finalAnswer.isEmpty()) {
                        answer.text = response.toString().ifBlank { "Jag kunde inte skapa ett svar. Försök igen." }
                    } else {
                        // Leave the raw output, including <think>, visible for diagnosis.
                        answer.text = response.toString()
                    }
                    generating = false
                    sendButton.isEnabled = true
                }
            } catch (e: Exception) {
                runOnUiThread {
                    answer.text = "AI-fel: ${e.message ?: "okänt fel"}"
                    generating = false
                    sendButton.isEnabled = true
                }
            }
        }
    }

    // Qwen models may emit a <think>...</think> section before the user-facing answer.
    // Never display or store that internal section as the character's reply.
    private fun extractFinalAnswer(raw: String): String {
        var text = raw
        val openTag = "<think>"
        val closeTag = "</think>"

        while (true) {
            val start = text.indexOf(openTag)
            if (start < 0) break
            val end = text.indexOf(closeTag, start + openTag.length)
            if (end < 0) {
                // An unfinished think block means no final answer has arrived yet.
                text = text.substring(0, start)
                break
            }
            text = text.removeRange(start, end + closeTag.length)
        }

        return text
            .replace(Regex("<\\|(?:im_start|im_end|assistant|analysis|final)\\|>"), "")
            .trim()
    }

    // Remove obvious model loops before storing the answer in conversation history.
    private fun cleanRepetition(raw: String): String {
        val text = raw.trim()
        if (text.isEmpty()) return text
        val words = text.split(Regex("\\s+"))

        // Stop a generated answer when the model starts repeating a long phrase.
        for (size in 14 downTo 10) {
            if (words.size < size * 2) continue
            for (start in 0..(words.size - size * 2)) {
                val phrase = words.subList(start, start + size)
                    .joinToString(" ") { it.lowercase().trimEnd(',', '.', '!', '?', ':', ';') }
                for (later in (start + size)..(words.size - size)) {
                    val candidate = words.subList(later, later + size)
                        .joinToString(" ") { it.lowercase().trimEnd(',', '.', '!', '?', ':', ';') }
                    if (phrase == candidate) return words.take(later).joinToString(" ").trimEnd()
                }
            }
        }

        // Remove identical repeated sentences, keeping the first occurrence.
        val seen = mutableSetOf<String>()
        val sentences = Regex("(?<=[.!?])\\s+").split(text)
        return sentences.filter { sentence ->
            val key = sentence.trim().lowercase().replace(Regex("\\s+"), " ")
            key.isNotEmpty() && seen.add(key)
        }.joinToString(" ").trim()
    }

    private fun addBubble(text: String, fromUser: Boolean): TextView {
        val bubble = TextView(this).apply {
            this.text = text
            textSize = 16f
            setTextColor(if (fromUser) Color.WHITE else ink)
            setPadding(dp(14), dp(11), dp(14), dp(11))
            setBackgroundColor(if (fromUser) accent else surface)
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = if (fromUser) Gravity.END else Gravity.START
            setPadding(0, dp(5), 0, dp(5))
            addView(bubble, LinearLayout.LayoutParams(
                (resources.displayMetrics.widthPixels * 0.78f).toInt(),
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))
        }
        messages.addView(row, matchWrap())
        return bubble
    }

    private fun space(parent: LinearLayout, height: Int) {
        parent.addView(View(this), LinearLayout.LayoutParams(1, dp(height)))
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdownNow()
        engine?.free()
        engine = null
    }
}