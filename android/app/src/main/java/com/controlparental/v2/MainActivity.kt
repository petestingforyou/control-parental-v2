
package com.controlparental.v2

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private val azul = Color.rgb(37, 99, 235)
    private val oscuro = Color.rgb(23, 37, 84)
    private val gris = Color.rgb(100, 116, 139)
    private val fondo = Color.rgb(241, 245, 249)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(crearPantalla())
    }

    private fun crearPantalla(): View {

        val scroll = ScrollView(this).apply {
            setBackgroundColor(fondo)
            isFillViewport = true
        }

        val contenido = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(24))
        }

        scroll.addView(contenido)

        // Encabezado
        val encabezado = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val logo = TextView(this).apply {
            text = "CP"
            textSize = 20f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = redondeado(azul, 14)
        }

        encabezado.addView(
            logo,
            LinearLayout.LayoutParams(dp(48), dp(48))
        )

        val titulo = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }

        titulo.addView(texto("Control Parental", 21f, oscuro, true))
        titulo.addView(texto("Protección familiar", 13f, gris))

        encabezado.addView(
            titulo,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        encabezado.addView(
            etiqueta("V2", azul, Color.WHITE)
        )

        contenido.addView(encabezado)
        espacio(contenido, 28)

        // Tarjeta principal
        val principal = tarjeta(Color.WHITE)

        principal.addView(
            texto("MI DISPOSITIVO", 12f, gris, true)
        )

        espacio(principal, 12)

        principal.addView(
            texto("Bienvenido", 25f, oscuro, true)
        )

        espacio(principal, 8)

        principal.addView(
            texto(
                "Este dispositivo todavía no está vinculado a una familia.",
                14f,
                gris
            )
        )

        espacio(principal, 16)

        principal.addView(
            etiqueta(
                "Sin vincular",
                Color.rgb(254, 243, 199),
                Color.rgb(146, 64, 14)
            )
        )

        contenido.addView(principal)
        espacio(contenido, 28)

        // Configuración
        contenido.addView(
            texto("Configuración", 20f, oscuro, true)
        )

        espacio(contenido, 14)

        contenido.addView(
            crearOpcion(
                "Vinculación familiar",
                "Conecta este dispositivo con el panel familiar."
            )
        )

        espacio(contenido, 12)

        contenido.addView(
            crearOpcion(
                "Permisos del dispositivo",
                "Configura los permisos necesarios de Android."
            )
        )

        espacio(contenido, 12)

        contenido.addView(
            crearOpcion(
                "Límites de uso",
                "Administra los tiempos de utilización."
            )
        )

        espacio(contenido, 28)

        // Pie de pantalla
        val pie = texto(
            "Control Parental V2 · Versión 1.0",
            12f,
            gris
        ).apply {
            gravity = Gravity.CENTER
        }

        contenido.addView(pie)

        return scroll
    }

    private fun crearOpcion(
        titulo: String,
        descripcion: String
    ): View {

        val tarjeta = tarjeta(Color.WHITE)

        val fila = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val textos = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        textos.addView(texto(titulo, 16f, oscuro, true))

        espacio(textos, 6)

        textos.addView(texto(descripcion, 13f, gris))

        fila.addView(
            textos,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        fila.addView(
            etiqueta(
                "Pendiente",
                Color.rgb(241, 245, 249),
                gris
            )
        )

        tarjeta.addView(fila)

        return tarjeta
    }

    private fun tarjeta(color: Int): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = redondeado(color, 18)

            layoutParams = LinearLayout.LayoutParams(
                -1,
                -2
            )
        }
    }

    private fun texto(
        contenido: String,
        tamano: Float,
        color: Int,
        negrita: Boolean = false
    ): TextView {

        return TextView(this).apply {
            text = contenido
            textSize = tamano
            setTextColor(color)

            if (negrita) {
                typeface = Typeface.DEFAULT_BOLD
            }
        }
    }

    private fun etiqueta(
        contenido: String,
        colorFondo: Int,
        colorTexto: Int
    ): TextView {

        return TextView(this).apply {
            text = contenido
            textSize = 11f
            setTextColor(colorTexto)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(7), dp(12), dp(7))
            background = redondeado(colorFondo, 30)
        }
    }

    private fun redondeado(
        color: Int,
        radio: Int
    ): GradientDrawable {

        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radio).toFloat()
        }
    }

    private fun espacio(
        layout: LinearLayout,
        alto: Int
    ) {
        val separador = View(this)

        layout.addView(
            separador,
            LinearLayout.LayoutParams(1, dp(alto))
        )
    }

    private fun dp(valor: Int): Int {
        return (valor * resources.displayMetrics.density).toInt()
    }
}
