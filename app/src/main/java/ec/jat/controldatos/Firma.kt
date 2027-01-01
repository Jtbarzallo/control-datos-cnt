package ec.jat.controldatos

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Firma de autor al pie de la pantalla, en una tarjeta blanca:
 *   ~~  JanOceans
 *   ~~  JAT – Jorge Andrés Toledo · Cuenca, Ecuador · Nov 2026
 */
object Firma {
    const val VERDE = 0xFF2EAF6B.toInt()
    private const val BLANCO = 0xFFFFFFFF.toInt()
    private const val OSCURO = 0xFF1A1A2E.toInt()
    private const val GRIS_TEXTO = 0xFF4A5160.toInt()
    const val FECHA = "Nov 2026"

    /** Pone [contenido] en pantalla con la firma fija abajo. */
    fun poner(a: Activity, contenido: View, fondo: Int, texto: Int) {
        val caja = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(fondo)
            fitsSystemWindows = contenido.fitsSystemWindows
        }
        contenido.fitsSystemWindows = false
        caja.addView(contenido, LinearLayout.LayoutParams(-1, 0, 1f))
        caja.addView(TextView(a).apply {
            val p = (a.resources.displayMetrics.density * 48).toInt()
            text = "⬇ Buscar actualización (tienes la ${Actualizador.version(a)})"; textSize = 16f; setTextColor(texto); typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER; minHeight = p; isClickable = true; isFocusable = true; setOnClickListener { Actualizador.buscar(a) }
        }, LinearLayout.LayoutParams(-1, -2))
        caja.addView(vista(a, texto), LinearLayout.LayoutParams(-1, -2))
        a.setContentView(caja)
    }

    fun vista(c: Context, texto: Int): View {
        val d = c.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val fila = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(8), dp(16), dp(8))
            background = GradientDrawable().apply { setColor(BLANCO); cornerRadius = dp(14).toFloat() }
            contentDescription = "JanOceans. JAT, Jorge Andrés Toledo. Cuenca, Ecuador. $FECHA"
        }
        fila.addView(Olas(c), LinearLayout.LayoutParams(dp(40), dp(24)).apply { marginEnd = dp(10) })
        val col = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        val nombre = SpannableString("JanOceans").apply {
            setSpan(ForegroundColorSpan(VERDE), 0, 3, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        col.addView(TextView(c).apply {
            text = nombre; textSize = 18f; setTextColor(OSCURO); typeface = Typeface.DEFAULT_BOLD
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        })
        col.addView(TextView(c).apply {
            text = "JAT – Jorge Andrés Toledo · Cuenca, Ecuador · $FECHA"
            textSize = 13f; setTextColor(GRIS_TEXTO)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        })
        fila.addView(col)
        // Tarjeta blanca centrada, con margen sobre el fondo de la app
        val marco = LinearLayout(c).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(6), dp(12), dp(8))
        }
        marco.addView(fila, LinearLayout.LayoutParams(-2, -2))
        return marco
    }

    private class Olas(c: Context) : View(c) {
        private val lapiz = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 3f * c.resources.displayMetrics.density
            color = VERDE
        }
        private val camino = Path()

        override fun onDraw(canvas: Canvas) {
            val m = lapiz.strokeWidth
            val w = width - 2 * m
            val h = height.toFloat()
            ola(canvas, m, w, h * 0.38f, h * 0.22f, 255)
            ola(canvas, m, w, h * 0.78f, h * 0.22f, 128)
        }

        private fun ola(canvas: Canvas, x0: Float, w: Float, y: Float, alto: Float, alfa: Int) {
            camino.reset()
            camino.moveTo(x0, y)
            val paso = w / 4f
            for (i in 0 until 4) {
                val x = x0 + i * paso
                val pico = if (i % 2 == 0) y - alto else y + alto
                camino.quadTo(x + paso / 2f, pico, x + paso, y)
            }
            lapiz.alpha = alfa
            canvas.drawPath(camino, lapiz)
        }
    }
}
