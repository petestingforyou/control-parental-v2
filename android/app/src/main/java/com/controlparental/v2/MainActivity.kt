package com.controlparental.v2

import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import android.view.Gravity
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
        }

        val titulo = TextView(this).apply {
            text = "Control Parental V2"
            textSize = 26f
            gravity = Gravity.CENTER
        }

        val estado = TextView(this).apply {
            text = "Aplicación iniciada correctamente"
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 0)
        }

        layout.addView(titulo)
        layout.addView(estado)

        setContentView(layout)
    }
}
