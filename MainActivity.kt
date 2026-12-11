
package com.atik.ai

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private val executor = Executors.newSingleThreadExecutor()
    private val history = JSONArray()
    private lateinit var messages: LinearLayout
    private lateinit var input: EditText
    private lateinit var keyInput: EditText
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 16, 16, 16)
            setBackgroundColor(Color.rgb(18, 20, 32))
        }

        val title = TextView(this).apply {
            text = "✨ ATIK AI"
            textSize = 27f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        root.addView(title)

        keyInput = EditText(this).apply {
            hint = "Gemini API Key"
            setSingleLine(true)
            inputType = 129
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
        }
        root.addView(keyInput)

        status = TextView(this).apply {
            text = "তোমার AI Assistant প্রস্তুত!"
            setTextColor(Color.GREEN)
        }
        root.addView(status)

        val scroll = ScrollView(this)
        messages = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(messages)

        root.addView(
            scroll,
            LinearLayout.LayoutParams( -1, 0, 1f)
        )

        input = EditText(this).apply {
            hint = "এখানে প্রশ্ন লেখো..."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
        }
        root.addView(input)

        val send = Button(this).apply {
            text = "SEND ➤"
            setOnClickListener { sendMessage() }
        }
        root.addView(send)

        val clear = Button(this).apply {
            text = "New Chat"
            setOnClickListener {
                history.clear()
                messages.removeAllViews()
                status.text = "নতুন চ্যাট শুরু হয়েছে"
            }
        }
        root.addView(clear)

        setContentView(root)
    }

    private fun addMessage(who: String, text: String) {
        val view = TextView(this).apply {
            this.text = "$who\n$text"
            textSize = 16f
            setTextColor(Color.WHITE)
            setPadding(14, 12, 14, 12)
        }
        messages.addView(view)
    }

    private fun sendMessage() {
        val question = input.text.toString().trim()
        val key = keyInput.text.toString().trim()

        if (question.isEmpty()) return

        if (key.isEmpty()) {
            status.text = "আগে API Key দাও"
            return
        }

        input.setText("")
        addMessage("তুমি", question)
        status.text = "AI উত্তর তৈরি করছে..."

        history.put(
            JSONObject()
                .put("role", "user")
                .put("parts", JSONArray().put(
                    JSONObject().put("text", question)
                ))
        )

        executor.execute {
            try {
                val safeKey = URLEncoder.encode(key, "UTF-8")
                val url = URL(
                    "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$safeKey"
                )

                val connection = url.openConnection()
                    as HttpURLConnection

                connection.requestMethod = "POST"
                connection.connectTimeout = 20000
                connection.readTimeout = 60000
                connection.doOutput = true
                connection.setRequestProperty(
                    "Content-Type", "application/json"
                )

                val body = JSONObject()
                    .put("contents", history)

                connection.outputStream.use {
                    it.write(body.toString().toByteArray())
                }

                val code = connection.responseCode
                val stream = if (code in 200..299)
                    connection.inputStream
                else connection.errorStream

                val response = stream.bufferedReader().use {
                    it.readText()
                }

                if (code !in 200..299) {
                    throw Exception("API Error $code: $response")
                }

                val json = JSONObject(response)
                val answer = json
                    .getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")

                history.put(
                    JSONObject()
                        .put("role", "model")
                        .put("parts", JSONArray().put(
                            JSONObject().put("text", answer)
                        ))
                )

                runOnUiThread {
                    addMessage("ATIK AI", answer)
                    status.text = "উত্তর তৈরি হয়েছে!"
                }

                connection.disconnect()

            } catch (e: Exception) {
                runOnUiThread {
                    status.text = "সমস্যা: ${e.message}"
                    addMessage("Error", "আবার চেষ্টা করো।")
                }
            }
        }
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }
}
