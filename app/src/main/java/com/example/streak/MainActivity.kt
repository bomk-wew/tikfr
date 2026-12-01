package com.example.streak

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.*

class MainActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val p = getSharedPreferences("p", MODE_PRIVATE)
        val hour = EditText(this).apply {
            hint = "Час запуска (0–23)"; inputType = InputType.TYPE_CLASS_NUMBER
            setText(p.getInt("hour", 12).toString())
        }
        val msg = EditText(this).apply { hint = "Сообщение"; setText(p.getString("msg", "🔥")) }
        fun save() = p.edit()
            .putInt("hour", hour.text.toString().toIntOrNull()?.coerceIn(0, 23) ?: 12)
            .putString("msg", msg.text.toString().ifBlank { "🔥" }).apply()
        fun btn(t: String, f: () -> Unit) = Button(this).apply { text = t; setOnClickListener { f() } }

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
            addView(TextView(context).apply {
                text = "1. Включите «TikTok Streak» в спец. возможностях.\n" +
                    "2. Задайте час и сообщение, нажмите «Сохранить».\n" +
                    "3. В это время экран должен быть включён и разблокирован."
            })
            addView(btn("Открыть спец. возможности") {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            })
            addView(hour); addView(msg)
            addView(btn("Сохранить") { save(); Toast.makeText(context, "Сохранено", Toast.LENGTH_SHORT).show() })
            addView(btn("Запустить сейчас") {
                save(); p.edit().putBoolean("now", true).apply()
                Toast.makeText(context, "Запуск в течение 10 секунд", Toast.LENGTH_SHORT).show()
            })
        })
    }
}
