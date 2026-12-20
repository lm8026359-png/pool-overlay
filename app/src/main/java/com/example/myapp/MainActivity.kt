package com.example.myapp

import android.Manifest
import android.app.AlertDialog
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PointF
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import kotlin.math.hypot

// ---------- PANTALLA PRINCIPAL ----------

class MainActivity : AppCompatActivity() {

    private val pedirNotif = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { activar() }

    override fun onCreate(estado: Bundle?) {
        super.onCreate(estado)

        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(0xFF0B0F14.toInt())
            setPadding(60, 60, 60, 60)
        }

        raiz.addView(TextView(this).apply {
            text = "Menú Pool"
            setTextColor(0xFF00E676.toInt())
            textSize = 26f
        })

        raiz.addView(boton("ACTIVAR MENÚ FLOTANTE") {
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED) {
                pedirNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else activar()
        })

        raiz.addView(boton("ELEGIR JUEGO") { elegirJuego() })

        setContentView(raiz)
    }

    private fun boton(t: String, accion: () -> Unit) =
        Button(this).apply {
            text = t
            setOnClickListener { accion() }
        }

    private fun activar() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
            Toast.makeText(this, "Activá el permiso y volvé a pulsar", Toast.LENGTH_LONG).show()
            return
        }
        ContextCompat.startForegroundService(
            this, Intent(this, ServicioFlotante::class.java)
        )
        Toast.makeText(this, "Menú activo", Toast.LENGTH_SHORT).show()
    }

    private fun elegirJuego() {
        val lista = packageManager.getInstalledPackages(0)
            .map { it.packageName }
            .filter {
                val n = it.lowercase()
                n.contains("pool") || n.contains("billiard") || n.contains("billar")
            }
        if (lista.isEmpty()) {
            Toast.makeText(this, "No encontré nada", Toast.LENGTH_LONG).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Elegí el juego")
            .setItems(lista.toTypedArray()) { _, i ->
                getSharedPreferences("cfg", 0).edit()
                    .putString("paquete", lista[i]).apply()
                Toast.makeText(this, "Guardado: ${lista[i]}", Toast.LENGTH_LONG).show()
            }
            .show()
    }
}

// ---------- SERVICIO DEL MENÚ FLOTANTE ----------

class ServicioFlotante : Service() {

    private lateinit var wm: WindowManager
    private lateinit var panel: LinearLayout
    private lateinit var pp: WindowManager.LayoutParams
    private lateinit var capa: CapaLineas
    private lateinit var cp: WindowManager.LayoutParams
    private var ancho = 0
    private var alto = 0

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        startForeground(1, notificacion())
        medir()

        capa = CapaLineas(this)
        cp = WindowManager.LayoutParams(
            ancho, alto,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        wm.addView(capa, cp)

        panel = armarPanel()
        pp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 20
            y = 300
        }
        wm.addView(panel, pp)
    }

    private fun medir() {
        val m = resources.displayMetrics
        ancho = m.widthPixels
        alto = m.heightPixels
    }

    private fun armarPanel(): LinearLayout {
        val p = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xCC11161C.toInt())
            setPadding(24, 24, 24, 24)
        }

        val cabecera = TextView(this).apply {
            text = "MOVER DESDE AQUÍ"
            setTextColor(0xFF00E676.toInt())
            gravity = Gravity.CENTER
            setBackgroundColor(0x3300E676)
            setPadding(0, 30, 0, 30)
        }
        p.addView(cabecera)

        p.addView(TextView(this).apply {
            text = "Radio de bola"
            setTextColor(0xFF9EABB8.toInt())
        })

        p.addView(SeekBar(this).apply {
            max = 40
            progress = 13
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, v: Int, u: Boolean) {
                    capa.radio = 10f + v * 0.6f
                    capa.invalidate()
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })

        val bLineas = Button(this).apply { text = "MODO LÍNEAS" }
        bLineas.setOnClickListener {
            capa.capturando = !capa.capturando
            cp.flags = if (capa.capturando)
                cp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            else
                cp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            wm.updateViewLayout(capa, cp)
            capa.reiniciar()
            bLineas.text = if (capa.capturando) "CERRAR MODO" else "MODO LÍNEAS"
            if (capa.capturando) {
                Toast.makeText(
                    this, "Tocá la blanca, la bola y la boca", Toast.LENGTH_LONG
                ).show()
            }
        }
        p.addView(bLineas)

        p.addView(Button(this).apply {
            text = "IR AL JUEGO"
            setOnClickListener {
                val pkg = getSharedPreferences("cfg", 0)
                    .getString("paquete", "") ?: ""
                val i = if (pkg.isEmpty()) null
                        else packageManager.getLaunchIntentForPackage(pkg)
                if (i == null) {
                    Toast.makeText(this@ServicioFlotante,
                        "Primero elegí el juego en la app",
                        Toast.LENGTH_LONG).show()
                } else {
                    startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        })

        val bOcultar = Button(this).apply { text = "OCULTAR" }
        val bMostrar = Button(this).apply {
            text = "MOSTRAR MENÚ"
            visibility = View.GONE
        }
        bOcultar.setOnClickListener {
            p.visibility = View.GONE
            bMostrar.visibility = View.VISIBLE
        }
        bMostrar.setOnClickListener {
            p.visibility = View.VISIBLE
            bMostrar.visibility = View.GONE
        }
        p.addView(bOcultar)
        p.addView(bMostrar)

        conectarArrastre(cabecera)
        return p
    }

    private fun conectarArrastre(asa: View) {
        var ix = 0
        var iy = 0
        var tx = 0f
        var ty = 0f
        asa.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    medir()
                    ix = pp.x
                    iy = pp.y
                    tx = e.rawX
                    ty = e.rawY
                }
                MotionEvent.ACTION_MOVE -> {
                    pp.x = (ix + (e.rawX - tx).toInt())
                        .coerceIn(0, (ancho - panel.width).coerceAtLeast(0))
                    pp.y = (iy + (e.rawY - ty).toInt())
                        .coerceIn(0, (alto - panel.height).coerceAtLeast(0))
                    wm.updateViewLayout(panel, pp)
                }
            }
            true
        }
    }

    private fun notificacion(): Notification {
        val g = getSystemService(NotificationManager::class.java)
        if (g.getNotificationChannel("flotante") == null) {
            g.createNotificationChannel(
                NotificationChannel(
                    "flotante", "Menú", NotificationManager.IMPORTANCE_LOW
                )
            )
        }
        return Notification.Builder(this, "flotante")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Menú Pool activo")
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        runCatching { wm.removeView(panel) }
        runCatching { wm.removeView(capa) }
    }
}

// ---------- CAPA QUE DIBUJA LAS LÍNEAS ----------

class CapaLineas(ctx: Context) : View(ctx) {

    private var blanca: PointF? = null
    private var objetivo: PointF? = null
    private var boca: PointF? = null

    var radio = 18f
    var capturando = false

    private val verde = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF00E676.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }

    private val amarillo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFD54F.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }

    override fun onDraw(c: Canvas) {
        val c0 = blanca ?: return
        val t = objetivo ?: return
        val p = boca ?: return

        val dx = p.x - t.x
        val dy = p.y - t.y
        val l = hypot(dx, dy)
        if (l < 1f) return

        val ux = dx / l
        val uy = dy / l
        val gx = t.x - ux * 2f * radio
        val gy = t.y - uy * 2f * radio

        c.drawLine(c0.x, c0.y, gx, gy, verde)
        c.drawCircle(gx, gy, radio, verde)
        c.drawLine(t.x, t.y, p.x, p.y, amarillo)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!capturando || e.actionMasked != MotionEvent.ACTION_DOWN) return false
        val pt = PointF(e.x, e.y)
        when {
            blanca == null -> blanca = pt
            objetivo == null -> objetivo = pt
            boca == null -> boca = pt
            else -> { blanca = pt; objetivo = null; boca = null }
        }
        invalidate()
        return true
    }

    fun reiniciar() {
        blanca = null
        objetivo = null
        boca = null
        invalidate()
    }
}
