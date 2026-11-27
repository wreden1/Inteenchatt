package se.inteenchatt

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.*

class MainActivity : Activity() {
    private val ink = Color.rgb(32, 36, 42)
    private val muted = Color.rgb(110, 117, 126)
    private val surface = Color.rgb(246, 247, 249)
    private val accent = Color.rgb(65, 103, 180)
    private var selectedAge = "25"
    private lateinit var messages: LinearLayout
    private lateinit var scroll: ScrollView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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

        scroll = ScrollView(this)
        messages = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        scroll.addView(messages)
        root.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        val input = EditText(this).apply {
            hint = "Skriv ett meddelande..."
            textSize = 16f
            maxLines = 4
        }
        composer.addView(input, LinearLayout.LayoutParams(0, dp(52), 1f))
        composer.addView(Button(this).apply {
            text = "Skicka"
            setOnClickListener {
                val message = input.text.toString().trim()
                if (message.isNotEmpty()) {
                    addBubble(message, true)
                    input.setText("")
                    addBubble("Meddelandet togs emot. Detta är ett lokalt testläge utan AI-modell.", false)
                    scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
                    (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                        .hideSoftInputFromWindow(input.windowToken, 0)
                }
            }
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(52)))
        root.addView(composer, matchWrap())
        // Keep the message field and send button above Android's navigation bar.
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
        addBubble("Hej! Vad vill du prata om?", false)
    }

    private fun addBubble(text: String, fromUser: Boolean) {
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
    }

    private fun space(parent: LinearLayout, height: Int) {
        parent.addView(View(this), LinearLayout.LayoutParams(1, dp(height)))
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
