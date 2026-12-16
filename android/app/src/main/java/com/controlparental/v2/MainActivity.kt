
package com.controlparental.v2

import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Intent
import android.provider.Settings
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions

class MainActivity : AppCompatActivity() {

    // IDENTIFICADOR ESTABLE DEL DISPOSITIVO

    private fun obtenerIdentificadorDispositivo(): String {
        return try {
            Settings.Secure.getString(
                contentResolver,
                Settings.Secure.ANDROID_ID
            ) ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    // IDENTIDAD VISUAL GOLDEN CAGE

    private val azul = Color.rgb(18, 100, 216)
    private val oscuro = Color.rgb(7, 27, 85)
    private val dorado = Color.rgb(244, 183, 46)
    private val gris = Color.rgb(100, 116, 139)
    private val fondo = Color.rgb(243, 246, 252)

    private lateinit var estadoFirebase: TextView
    private lateinit var estadoVinculacion: TextView
    private lateinit var etiquetaEstado: TextView
    private lateinit var campoAlias: EditText
    private lateinit var campoCodigo: EditText
    private lateinit var botonVincular: Button
    private lateinit var botonRecuperar: Button

    // ELEMENTOS DE CONFIGURACION RECIBIDA

    private lateinit var estadoConfiguracion: TextView
    private lateinit var textoEstadoControl: TextView
    private lateinit var textoLimiteDiario: TextView
    private lateinit var textoBloqueoTotal: TextView
    private lateinit var textoHorarios: TextView
    private lateinit var textoAplicacionesBloqueadas: TextView
    private lateinit var textoAplicacionesPermitidas: TextView

    // ELEMENTOS DEL PERMISO DE USO

    private lateinit var estadoPermisoUso: TextView
    private lateinit var botonPermisoUso: Button

    // ELEMENTOS DEL SERVICIO DE ACCESIBILIDAD

    private lateinit var estadoAccesibilidad: TextView
    private lateinit var botonAccesibilidad: Button

    // ESCUCHAS FIREBASE

    private var escuchaRecuperacion: ListenerRegistration? = null
    private var escuchaDispositivo: ListenerRegistration? = null
    private var escuchaConfiguracion: ListenerRegistration? = null

    private var familiaConfiguracionActual = ""
    private var procesandoRecuperacion = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = oscuro
        window.navigationBarColor = oscuro

        setContentView(crearPantalla())

        botonVincular.setOnClickListener {
            vincularDispositivo()
        }

        botonRecuperar.setOnClickListener {
            solicitarRecuperacion()
        }

        botonPermisoUso.setOnClickListener {
            abrirAjustesPermisoUso()
        }

        botonAccesibilidad.setOnClickListener {
            abrirAjustesAccesibilidad()
        }

        actualizarEstadoPermisoUso()
        actualizarEstadoAccesibilidad()

        iniciarAutenticacion()
    }

    override fun onResume() {
        super.onResume()

        if (::estadoPermisoUso.isInitialized) {
            actualizarEstadoPermisoUso()
        }

        if (::estadoAccesibilidad.isInitialized) {
            actualizarEstadoAccesibilidad()
        }
    }

    override fun onDestroy() {
        escuchaRecuperacion?.remove()
        escuchaRecuperacion = null

        escuchaDispositivo?.remove()
        escuchaDispositivo = null

        escuchaConfiguracion?.remove()
        escuchaConfiguracion = null

        super.onDestroy()
    }

    // COMPROBAR PERMISO DE ACCESO AL USO DE APLICACIONES

    private fun tienePermisoUso(): Boolean {

        return try {

            val appOps = getSystemService(
                APP_OPS_SERVICE
            ) as AppOpsManager

            val resultado = appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                packageName
            )

            resultado == AppOpsManager.MODE_ALLOWED

        } catch (e: Exception) {
            false
        }
    }

    // ABRIR AJUSTES DE ANDROID PARA CONCEDER EL PERMISO

    private fun abrirAjustesPermisoUso() {

        try {

            val intent = Intent(
                Settings.ACTION_USAGE_ACCESS_SETTINGS
            )

            startActivity(intent)

        } catch (e: Exception) {

            estadoPermisoUso.text =
                "No se pudieron abrir los ajustes de acceso al uso."

            estadoPermisoUso.setTextColor(
                Color.rgb(185, 28, 28)
            )

            estadoPermisoUso.background = redondeado(
                Color.rgb(254, 226, 226), 20
            )
        }
    }

    // ACTUALIZAR ESTADO VISUAL DEL PERMISO

    private fun actualizarEstadoPermisoUso() {

        if (!::estadoPermisoUso.isInitialized) {
            return
        }

        val concedido = tienePermisoUso()

        if (concedido) {

            estadoPermisoUso.text =
                "Acceso al uso de aplicaciones: CONCEDIDO"

            estadoPermisoUso.setTextColor(
                Color.rgb(21, 128, 61)
            )

            estadoPermisoUso.background = redondeado(
                Color.rgb(220, 252, 231), 20
            )

            botonPermisoUso.text =
                "Consultar permiso"

        } else {

            estadoPermisoUso.text =
                "Acceso al uso de aplicaciones: PENDIENTE"

            estadoPermisoUso.setTextColor(
                Color.rgb(146, 64, 14)
            )

            estadoPermisoUso.background = redondeado(
                Color.rgb(254, 243, 199), 20
            )

            botonPermisoUso.text =
                "Conceder acceso al uso"
        }
    }

    // COMPROBAR SI GOLDEN CAGE TIENE ACCESIBILIDAD ACTIVADA

    private fun tieneServicioAccesibilidadActivo(): Boolean {

        return try {

            val servicios = Settings.Secure.getString(
                contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false

            val componente = ComponentName(
                this,
                ControlAccesibilidadService::class.java
            )

            val nombreCompleto =
                componente.flattenToString()

            val nombreCorto =
                componente.flattenToShortString()

            servicios.split(":").any { servicio ->

                servicio.equals(
                    nombreCompleto,
                    ignoreCase = true
                ) || servicio.equals(
                    nombreCorto,
                    ignoreCase = true
                )
            }

        } catch (e: Exception) {
            false
        }
    }

    // ABRIR AJUSTES DE ACCESIBILIDAD DE ANDROID

    private fun abrirAjustesAccesibilidad() {

        try {

            val intent = Intent(
                Settings.ACTION_ACCESSIBILITY_SETTINGS
            )

            startActivity(intent)

        } catch (e: Exception) {

            estadoAccesibilidad.text =
                "No se pudieron abrir los ajustes de accesibilidad."

            estadoAccesibilidad.setTextColor(
                Color.rgb(185, 28, 28)
            )

            estadoAccesibilidad.background = redondeado(
                Color.rgb(254, 226, 226), 20
            )
        }
    }

    // ACTUALIZAR ESTADO VISUAL DE ACCESIBILIDAD

    private fun actualizarEstadoAccesibilidad() {

        if (!::estadoAccesibilidad.isInitialized) {
            return
        }

        val activo = tieneServicioAccesibilidadActivo()

        if (activo) {

            estadoAccesibilidad.text =
                "Protección de aplicaciones: ACTIVADA"

            estadoAccesibilidad.setTextColor(
                Color.rgb(21, 128, 61)
            )

            estadoAccesibilidad.background = redondeado(
                Color.rgb(220, 252, 231), 20
            )

            botonAccesibilidad.text =
                "Consultar accesibilidad"

        } else {

            estadoAccesibilidad.text =
                "Protección de aplicaciones: PENDIENTE"

            estadoAccesibilidad.setTextColor(
                Color.rgb(146, 64, 14)
            )

            estadoAccesibilidad.background = redondeado(
                Color.rgb(254, 243, 199), 20
            )

            botonAccesibilidad.text =
                "Activar protección de aplicaciones"
        }
    }

    // AUTENTICACION FIREBASE

    private fun iniciarAutenticacion() {

        estadoFirebase.text = "Conectando con Firebase..."

        val auth = FirebaseAuth.getInstance()
        val usuarioActual = auth.currentUser

        if (usuarioActual != null) {
            registrarDispositivo(usuarioActual.uid)
            return
        }

        auth.signInAnonymously()
            .addOnCompleteListener(this) { tarea ->

                if (tarea.isSuccessful) {

                    val uid = tarea.result?.user?.uid

                    if (uid != null) {
                        registrarDispositivo(uid)
                    } else {
                        mostrarErrorFirebase("No se obtuvo el UID")
                    }

                } else {
                    mostrarErrorFirebase(
                        tarea.exception?.localizedMessage
                            ?: "Error de autenticación"
                    )
                }
            }
    }

    // REGISTRO PRINCIPAL DEL DISPOSITIVO

    private fun registrarDispositivo(uid: String) {

        estadoFirebase.text = "Registrando dispositivo..."

        val firestore = FirebaseFirestore.getInstance()

        val referencia = firestore
            .collection("dispositivos")
            .document(uid)

        val nombreDispositivo =
            "${Build.MANUFACTURER} ${Build.MODEL}".trim()

        val versionApp = packageManager
            .getPackageInfo(packageName, 0)
            .versionName ?: "1.0"

        val identificadorDispositivo =
            obtenerIdentificadorDispositivo()

        val datos = hashMapOf<String, Any>(
            "uid" to uid,
            "nombre" to nombreDispositivo,
            "plataforma" to "Android",
            "version" to versionApp
        )

        if (identificadorDispositivo.isNotEmpty()) {
            datos["identificadorDispositivo"] =
                identificadorDispositivo
        }

        firestore.runTransaction { transaccion ->

            val documento = transaccion.get(referencia)

            if (documento.exists()) {

                transaccion.update(referencia, datos)

            } else {

                datos["familiaId"] = ""
                datos["estado"] = "sin_vincular"
                datos["fechaRegistro"] =
                    FieldValue.serverTimestamp()

                transaccion.set(referencia, datos)
            }

            true

        }.addOnSuccessListener {

            estadoFirebase.text =
                "Dispositivo registrado en Firebase"

            estadoFirebase.setTextColor(
                Color.rgb(21, 128, 61)
            )

            estadoFirebase.background = redondeado(
                Color.rgb(220, 252, 231), 30
            )

            escucharEstadoDispositivo(uid)

            escucharSolicitudRecuperacion(uid)

        }.addOnFailureListener { error ->

            mostrarErrorFirebase(
                "Error al registrar: ${error.localizedMessage}"
            )
        }
    }

    // ESCUCHAR CAMBIOS DE VINCULACION EN TIEMPO REAL

    private fun escucharEstadoDispositivo(uid: String) {

        escuchaDispositivo?.remove()
        escuchaDispositivo = null

        val referencia = FirebaseFirestore.getInstance()
            .collection("dispositivos")
            .document(uid)

        escuchaDispositivo =
            referencia.addSnapshotListener { documento, error ->

                if (error != null) {
                    estadoVinculacion.text =
                        "No se pudo actualizar el estado: " +
                            (error.localizedMessage ?: "")
                    return@addSnapshotListener
                }

                if (documento == null) {
                    return@addSnapshotListener
                }

                if (!documento.exists()) {
                    detenerEscuchaConfiguracion()
                    actualizarEstadoVinculacion(false)
                    estadoVinculacion.text =
                        "El registro del dispositivo no existe."
                    return@addSnapshotListener
                }

                val familiaId =
                    documento.getString("familiaId") ?: ""

                val alias =
                    documento.getString("aliasFamilia") ?: ""

                if (familiaId.isNotBlank()) {

                    actualizarEstadoVinculacion(
                        true,
                        if (alias.isNotBlank()) alias else familiaId
                    )

                    escucharConfiguracion(uid, familiaId)

                } else {

                    detenerEscuchaConfiguracion()
                    actualizarEstadoVinculacion(false)
                }
            }
    }

    // ESCUCHAR CONFIGURACION PARENTAL EN TIEMPO REAL

    private fun escucharConfiguracion(
        uid: String,
        familiaId: String
    ) {

        if (
            familiaConfiguracionActual == familiaId &&
            escuchaConfiguracion != null
        ) {
            return
        }

        escuchaConfiguracion?.remove()
        escuchaConfiguracion = null

        familiaConfiguracionActual = familiaId

        mostrarConfiguracionPendiente(
            "Consultando configuración del panel..."
        )

        val referencia = FirebaseFirestore.getInstance()
            .collection("familias")
            .document(familiaId)
            .collection("dispositivos")
            .document(uid)
            .collection("configuracion")
            .document("control")

        escuchaConfiguracion =
            referencia.addSnapshotListener { documento, error ->

                if (error != null) {
                    estadoConfiguracion.text =
                        "Error al recibir configuración: " +
                            (error.localizedMessage ?: "Error desconocido")
                    return@addSnapshotListener
                }

                if (documento == null) {
                    return@addSnapshotListener
                }

                if (!documento.exists()) {
                    mostrarConfiguracionPendiente(
                        "Todavía no existe una configuración guardada para este dispositivo."
                    )
                    return@addSnapshotListener
                }

                val activo =
                    documento.getBoolean("activo") ?: false

                val limiteDiario =
                    documento.getLong("limiteDiarioMinutos") ?: 0L

                val bloqueoTotal =
                    documento.getBoolean("bloqueoTotalSolicitado") ?: false

                val horarios =
                    documento.get("horarios") as? Map<*, *>

                val aplicacionesBloqueadas =
                    documento.get("aplicacionesBloqueadas") as? List<*>
                        ?: emptyList<Any>()

                val aplicacionesPermitidas =
                    documento.get("aplicacionesPermitidas") as? List<*>
                        ?: emptyList<Any>()

                mostrarConfiguracion(
                    activo = activo,
                    limiteDiario = limiteDiario,
                    bloqueoTotal = bloqueoTotal,
                    horarios = horarios,
                    aplicacionesBloqueadas = aplicacionesBloqueadas,
                    aplicacionesPermitidas = aplicacionesPermitidas
                )
            }
    }

    // MOSTRAR CONFIGURACION RECIBIDA

    private fun mostrarConfiguracion(
        activo: Boolean,
        limiteDiario: Long,
        bloqueoTotal: Boolean,
        horarios: Map<*, *>?,
        aplicacionesBloqueadas: List<*>,
        aplicacionesPermitidas: List<*>
    ) {

        estadoConfiguracion.text =
            "Configuración recibida correctamente."

        estadoConfiguracion.setTextColor(
            Color.rgb(21, 128, 61)
        )

        estadoConfiguracion.background = redondeado(
            Color.rgb(220, 252, 231), 20
        )

        textoEstadoControl.text =
            if (activo) {
                "Controles parentales: ACTIVADOS"
            } else {
                "Controles parentales: DESACTIVADOS"
            }

        textoLimiteDiario.text =
            "Límite diario general: $limiteDiario minutos"

        textoBloqueoTotal.text =
            if (bloqueoTotal) {
                "Bloqueo general solicitado: SÍ"
            } else {
                "Bloqueo general solicitado: NO"
            }

        textoHorarios.text =
            construirTextoHorarios(horarios)

        textoAplicacionesBloqueadas.text =
            construirTextoAplicaciones(aplicacionesBloqueadas)

        textoAplicacionesPermitidas.text =
            construirTextoAplicaciones(aplicacionesPermitidas)
    }

    // FORMATEAR HORARIOS RECIBIDOS

    private fun construirTextoHorarios(
        horarios: Map<*, *>?
    ): String {

        if (horarios == null) {
            return "No hay horarios disponibles."
        }

        val dias = listOf(
            "lunes" to "Lunes",
            "martes" to "Martes",
            "miercoles" to "Miércoles",
            "jueves" to "Jueves",
            "viernes" to "Viernes",
            "sabado" to "Sábado",
            "domingo" to "Domingo"
        )

        val resultado = StringBuilder()

        for ((clave, nombre) in dias) {

            val datosDia = horarios[clave] as? Map<*, *>

            if (datosDia == null) {
                resultado.append("$nombre: Sin datos\n")
                continue
            }

            val activo =
                datosDia["activo"] as? Boolean ?: false

            val inicio =
                datosDia["inicio"] as? String ?: "--:--"

            val fin =
                datosDia["fin"] as? String ?: "--:--"

            val limite =
                datosDia["limiteMinutos"] as? Number

            resultado.append(
                if (activo) {
                    "$nombre: $inicio a $fin"
                } else {
                    "$nombre: Desactivado"
                }
            )

            if (limite != null) {
                resultado.append(" | Límite: ${limite.toInt()} min")
            }

            resultado.append("\n")
        }

        return resultado.toString().trim()
    }

    // FORMATEAR LISTAS DE APLICACIONES

    private fun construirTextoAplicaciones(
        aplicaciones: List<*>
    ): String {

        val paquetes = aplicaciones
            .mapNotNull { it as? String }
            .filter { it.isNotBlank() }

        if (paquetes.isEmpty()) {
            return "Ninguna aplicación registrada."
        }

        return paquetes.joinToString("\n")
    }

    // DETENER ESCUCHA DE CONFIGURACION

    private fun detenerEscuchaConfiguracion() {

        escuchaConfiguracion?.remove()
        escuchaConfiguracion = null

        familiaConfiguracionActual = ""

        if (::estadoConfiguracion.isInitialized) {
            mostrarConfiguracionPendiente(
                "El dispositivo no está vinculado a una familia."
            )
        }
    }

    // RESTABLECER PRESENTACION DE CONFIGURACION

    private fun mostrarConfiguracionPendiente(mensaje: String) {

        estadoConfiguracion.text = mensaje
        estadoConfiguracion.setTextColor(gris)
        estadoConfiguracion.background = redondeado(
            fondo, 20
        )

        textoEstadoControl.text =
            "Controles parentales: Sin información"

        textoLimiteDiario.text =
            "Límite diario general: Sin información"

        textoBloqueoTotal.text =
            "Bloqueo general solicitado: Sin información"

        textoHorarios.text =
            "Esperando configuración..."

        textoAplicacionesBloqueadas.text =
            "Esperando configuración..."

        textoAplicacionesPermitidas.text =
            "Esperando configuración..."
    }

    // VINCULACION FAMILIAR MEDIANTE CODIGO

    private fun vincularDispositivo() {

        val alias = campoAlias.text.toString()
            .trim()
            .uppercase()

        val codigo = campoCodigo.text.toString()
            .trim()
            .uppercase()

        if (!alias.matches(
                Regex("FAM-[A-HJ-NP-Z2-9]{6}")
            )
        ) {
            campoAlias.error =
                "Introduce un alias FAM válido."
            return
        }

        if (!codigo.matches(
                Regex("[A-HJ-NP-Z2-9]{10}")
            )
        ) {
            campoCodigo.error =
                "El código debe tener 10 caracteres."
            return
        }

        val usuario = FirebaseAuth.getInstance().currentUser

        if (usuario == null) {
            estadoVinculacion.text =
                "No hay una sesión de dispositivo activa."
            return
        }

        botonVincular.isEnabled = false
        botonRecuperar.isEnabled = false

        estadoVinculacion.text =
            "Comprobando código de vinculación..."

        val uid = usuario.uid
        val firestore = FirebaseFirestore.getInstance()

        val referenciaAlias = firestore
            .collection("familiasAlias")
            .document(alias)

        referenciaAlias.get()
            .addOnSuccessListener { documentoAlias ->

                if (!documentoAlias.exists()) {
                    finalizarVinculacion(
                        "El alias familiar no existe."
                    )
                    return@addOnSuccessListener
                }

                val familiaId =
                    documentoAlias.getString("familiaId")

                if (familiaId.isNullOrBlank()) {
                    finalizarVinculacion(
                        "El alias no tiene una familia asociada."
                    )
                    return@addOnSuccessListener
                }

                val referenciaPrincipal = firestore
                    .collection("dispositivos")
                    .document(uid)

                referenciaPrincipal.get()
                    .addOnSuccessListener { documentoPrincipal ->

                        val familiaActual =
                            documentoPrincipal.getString("familiaId") ?: ""

                        if (familiaActual.isNotBlank()) {

                            finalizarVinculacion(
                                "Este dispositivo ya está vinculado."
                            )

                            actualizarEstadoVinculacion(
                                true,
                                documentoPrincipal.getString(
                                    "aliasFamilia"
                                ) ?: familiaActual
                            )

                            return@addOnSuccessListener
                        }

                        val referenciaCodigo = firestore
                            .collection("familias")
                            .document(familiaId)
                            .collection("codigosVinculacion")
                            .document(codigo)

                        referenciaCodigo.get()
                            .addOnSuccessListener { documentoCodigo ->

                                if (!documentoCodigo.exists()) {
                                    finalizarVinculacion(
                                        "El código no existe o no está disponible."
                                    )
                                    return@addOnSuccessListener
                                }

                                val datosCodigo =
                                    documentoCodigo.data ?: emptyMap()

                                val estado =
                                    datosCodigo["estado"] as? String

                                val propietario =
                                    datosCodigo["creadoPor"] as? String

                                val expiracion =
                                    datosCodigo["expiraEn"]
                                            as? com.google.firebase.Timestamp

                                if (estado != "pendiente") {
                                    finalizarVinculacion(
                                        "El código ya fue utilizado."
                                    )
                                    return@addOnSuccessListener
                                }

                                if (propietario != familiaId) {
                                    finalizarVinculacion(
                                        "El código no pertenece a esta familia."
                                    )
                                    return@addOnSuccessListener
                                }

                                if (
                                    expiracion == null ||
                                    expiracion.toDate().time <=
                                    System.currentTimeMillis()
                                ) {
                                    finalizarVinculacion(
                                        "El código ha caducado. Genera uno nuevo."
                                    )
                                    return@addOnSuccessListener
                                }

                                ejecutarVinculacion(
                                    uid,
                                    alias,
                                    codigo,
                                    familiaId
                                )
                            }
                            .addOnFailureListener { error ->
                                finalizarVinculacion(
                                    "No se pudo consultar el código: " +
                                        (error.localizedMessage ?: "")
                                )
                            }
                    }
                    .addOnFailureListener { error ->
                        finalizarVinculacion(
                            "No se pudo consultar el dispositivo: " +
                                (error.localizedMessage ?: "")
                        )
                    }
            }
            .addOnFailureListener { error ->
                finalizarVinculacion(
                    "No se pudo consultar la familia: " +
                        (error.localizedMessage ?: "")
                )
            }
    }

    // REGISTRO Y CONSUMO DEL CODIGO EN UNA SOLA OPERACION

    private fun ejecutarVinculacion(
        uid: String,
        alias: String,
        codigo: String,
        familiaId: String
    ) {

        val firestore = FirebaseFirestore.getInstance()

        val referenciaDispositivo = firestore
            .collection("familias")
            .document(familiaId)
            .collection("dispositivos")
            .document(uid)

        val referenciaCodigo = firestore
            .collection("familias")
            .document(familiaId)
            .collection("codigosVinculacion")
            .document(codigo)

        val referenciaPrincipal = firestore
            .collection("dispositivos")
            .document(uid)

        val identificadorDispositivo =
            obtenerIdentificadorDispositivo()

        val lote = firestore.batch()

        val datosDispositivo = hashMapOf<String, Any>(
            "uid" to uid,
            "modelo" to Build.MODEL,
            "fabricante" to Build.MANUFACTURER,
            "plataforma" to "Android",
            "codigoVinculacion" to codigo,
            "aliasFamilia" to alias,
            "vinculadoEn" to FieldValue.serverTimestamp()
        )

        if (identificadorDispositivo.isNotEmpty()) {
            datosDispositivo["identificadorDispositivo"] =
                identificadorDispositivo
        }

        lote.set(
            referenciaDispositivo,
            datosDispositivo
        )

        lote.update(
            referenciaCodigo,
            mapOf(
                "estado" to "consumido",
                "usadoPor" to uid,
                "consumidoEn" to FieldValue.serverTimestamp()
            )
        )

        lote.set(
            referenciaPrincipal,
            mapOf(
                "familiaId" to familiaId,
                "aliasFamilia" to alias,
                "estado" to "vinculado",
                "codigoVinculacion" to codigo,
                "vinculadoEn" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )

        estadoVinculacion.text =
            "Finalizando vinculación..."

        lote.commit()
            .addOnSuccessListener {

                escuchaRecuperacion?.remove()
                escuchaRecuperacion = null

                actualizarEstadoVinculacion(true, alias)

                campoAlias.isEnabled = false
                campoCodigo.isEnabled = false

                estadoVinculacion.text =
                    "Dispositivo vinculado correctamente."
            }
            .addOnFailureListener { error ->

                finalizarVinculacion(
                    "No se pudo completar la vinculación: " +
                        (error.localizedMessage ?: "Error desconocido")
                )
            }
    }

    // SOLICITAR RECUPERACION DEL VINCULO

    private fun solicitarRecuperacion() {

        val alias = campoAlias.text.toString()
            .trim()
            .uppercase()

        if (!alias.matches(
                Regex("FAM-[A-HJ-NP-Z2-9]{6}")
            )
        ) {
            campoAlias.error =
                "Introduce un alias FAM válido."
            return
        }

        val usuario = FirebaseAuth.getInstance().currentUser

        if (usuario == null) {
            estadoVinculacion.text =
                "No hay una sesión de dispositivo activa."
            return
        }

        val identificador =
            obtenerIdentificadorDispositivo()

        if (identificador.isBlank()) {
            estadoVinculacion.text =
                "No se pudo obtener el identificador del teléfono."
            return
        }

        botonVincular.isEnabled = false
        botonRecuperar.isEnabled = false

        estadoVinculacion.text =
            "Buscando la familia..."

        val firestore = FirebaseFirestore.getInstance()
        val uid = usuario.uid

        firestore.collection("familiasAlias")
            .document(alias)
            .get()
            .addOnSuccessListener { documentoAlias ->

                if (!documentoAlias.exists()) {
                    finalizarVinculacion(
                        "El alias familiar no existe."
                    )
                    return@addOnSuccessListener
                }

                val familiaId =
                    documentoAlias.getString("familiaId")

                if (familiaId.isNullOrBlank()) {
                    finalizarVinculacion(
                        "El alias no tiene una familia asociada."
                    )
                    return@addOnSuccessListener
                }

                val referenciaPrincipal = firestore
                    .collection("dispositivos")
                    .document(uid)

                referenciaPrincipal.get()
                    .addOnSuccessListener { documentoPrincipal ->

                        val familiaActual =
                            documentoPrincipal.getString("familiaId") ?: ""

                        if (familiaActual.isNotBlank()) {
                            actualizarEstadoVinculacion(
                                true,
                                documentoPrincipal.getString(
                                    "aliasFamilia"
                                ) ?: familiaActual
                            )
                            return@addOnSuccessListener
                        }

                        val referenciaSolicitud = firestore
                            .collection("familias")
                            .document(familiaId)
                            .collection("solicitudesRecuperacion")
                            .document(uid)

                        referenciaSolicitud.get()
                            .addOnSuccessListener { solicitudExistente ->

                                if (solicitudExistente.exists()) {

                                    escucharSolicitudRecuperacion(uid)

                                    estadoVinculacion.text =
                                        "Ya existe una solicitud. " +
                                        "Esperando respuesta del responsable."

                                    botonRecuperar.isEnabled = true
                                    return@addOnSuccessListener
                                }

                                val datosSolicitud =
                                    hashMapOf<String, Any>(
                                        "uid" to uid,
                                        "aliasFamilia" to alias,
                                        "identificadorDispositivo" to identificador,
                                        "modelo" to Build.MODEL,
                                        "fabricante" to Build.MANUFACTURER,
                                        "plataforma" to "Android",
                                        "estado" to "pendiente",
                                        "solicitadoEn" to
                                            FieldValue.serverTimestamp()
                                    )

                                referenciaSolicitud.set(datosSolicitud)
                                    .addOnSuccessListener {

                                        estadoVinculacion.text =
                                            "Solicitud enviada. " +
                                            "Espera la autorización en el panel web."

                                        escucharSolicitudRecuperacion(uid)
                                    }
                                    .addOnFailureListener { error ->
                                        finalizarVinculacion(
                                            "No se pudo enviar la solicitud: " +
                                                (error.localizedMessage ?: "")
                                        )
                                    }
                            }
                            .addOnFailureListener { error ->
                                finalizarVinculacion(
                                    "No se pudo consultar la solicitud: " +
                                        (error.localizedMessage ?: "")
                                )
                            }
                    }
                    .addOnFailureListener { error ->
                        finalizarVinculacion(
                            "No se pudo comprobar el dispositivo: " +
                                (error.localizedMessage ?: "")
                        )
                    }
            }
            .addOnFailureListener { error ->
                finalizarVinculacion(
                    "No se pudo consultar la familia: " +
                        (error.localizedMessage ?: "")
                )
            }
    }

    // ESCUCHAR LA RESPUESTA DEL PANEL FAMILIAR

    private fun escucharSolicitudRecuperacion(uid: String) {

        escuchaRecuperacion?.remove()
        escuchaRecuperacion = null

        val firestore = FirebaseFirestore.getInstance()

        val referenciaPrincipal = firestore
            .collection("dispositivos")
            .document(uid)

        referenciaPrincipal.get()
            .addOnSuccessListener { documentoPrincipal ->

                val familiaActual =
                    documentoPrincipal.getString("familiaId") ?: ""

                if (familiaActual.isNotBlank()) {
                    return@addOnSuccessListener
                }

                val alias = campoAlias.text.toString()
                    .trim()
                    .uppercase()

                if (alias.isBlank()) {
                    return@addOnSuccessListener
                }

                firestore.collection("familiasAlias")
                    .document(alias)
                    .get()
                    .addOnSuccessListener { documentoAlias ->

                        val familiaId =
                            documentoAlias.getString("familiaId")

                        if (familiaId.isNullOrBlank()) {
                            return@addOnSuccessListener
                        }

                        val referenciaSolicitud = firestore
                            .collection("familias")
                            .document(familiaId)
                            .collection("solicitudesRecuperacion")
                            .document(uid)

                        escuchaRecuperacion =
                            referenciaSolicitud.addSnapshotListener { solicitud, error ->

                                if (error != null || solicitud == null ||
                                    !solicitud.exists()
                                ) {
                                    return@addSnapshotListener
                                }

                                when (
                                    solicitud.getString("estado") ?: ""
                                ) {

                                    "pendiente" -> {

                                        estadoVinculacion.text =
                                            "Solicitud enviada. " +
                                            "Esperando autorización del responsable."

                                        botonVincular.isEnabled = false
                                        botonRecuperar.isEnabled = true
                                    }

                                    "rechazado" -> {

                                        estadoVinculacion.text =
                                            "La solicitud fue rechazada por el responsable."

                                        botonVincular.isEnabled = true
                                        botonRecuperar.isEnabled = true
                                    }

                                    "aprobado" -> {

                                        if (!procesandoRecuperacion) {
                                            procesandoRecuperacion = true

                                            completarRecuperacion(
                                                uid,
                                                familiaId,
                                                alias,
                                                solicitud.getString(
                                                    "identificadorDispositivo"
                                                ) ?: ""
                                            )
                                        }
                                    }

                                    "completado" -> {

                                        estadoVinculacion.text =
                                            "La recuperación ya fue completada."

                                        botonVincular.isEnabled = false
                                        botonRecuperar.isEnabled = false
                                    }
                                }
                            }
                    }
            }
    }

    // COMPLETAR RECUPERACION DESPUES DE LA APROBACION

    private fun completarRecuperacion(
        uid: String,
        familiaId: String,
        alias: String,
        identificadorSolicitud: String
    ) {

        val identificadorActual =
            obtenerIdentificadorDispositivo()

        if (
            identificadorActual.isBlank() ||
            identificadorActual != identificadorSolicitud
        ) {
            procesandoRecuperacion = false

            estadoVinculacion.text =
                "El identificador del teléfono no coincide con la solicitud."

            return
        }

        val firestore = FirebaseFirestore.getInstance()

        val referenciaSolicitud = firestore
            .collection("familias")
            .document(familiaId)
            .collection("solicitudesRecuperacion")
            .document(uid)

        referenciaSolicitud.get()
            .addOnSuccessListener { solicitud ->

                if (!solicitud.exists() ||
                    solicitud.getString("estado") != "aprobado"
                ) {
                    procesandoRecuperacion = false
                    return@addOnSuccessListener
                }

                val uidAnterior =
                    solicitud.getString("dispositivoAnteriorUid")

                if (uidAnterior.isNullOrBlank()) {
                    procesandoRecuperacion = false

                    estadoVinculacion.text =
                        "La aprobación no contiene el dispositivo anterior."

                    return@addOnSuccessListener
                }

                val referenciaDispositivoAnterior = firestore
                    .collection("familias")
                    .document(familiaId)
                    .collection("dispositivos")
                    .document(uidAnterior)

                referenciaDispositivoAnterior.get()
                    .addOnSuccessListener { anterior ->

                        if (!anterior.exists()) {
                            procesandoRecuperacion = false

                            estadoVinculacion.text =
                                "No se encontró el dispositivo anterior."

                            return@addOnSuccessListener
                        }

                        val identificadorAnterior =
                            anterior.getString("identificadorDispositivo") ?: ""

                        if (identificadorAnterior != identificadorActual) {
                            procesandoRecuperacion = false

                            estadoVinculacion.text =
                                "El dispositivo anterior no coincide."

                            return@addOnSuccessListener
                        }

                        // LEER LA CONFIGURACION DEL DISPOSITIVO ANTERIOR

                        val referenciaConfiguracionAnterior =
                            referenciaDispositivoAnterior
                                .collection("configuracion")
                                .document("control")

                        referenciaConfiguracionAnterior.get()
                            .addOnSuccessListener { configuracionAnterior ->

                                val datosConfiguracion =
                                    if (configuracionAnterior.exists()) {
                                        configuracionAnterior.data
                                    } else {
                                        null
                                    }

                                ejecutarRecuperacion(
                                    uid = uid,
                                    familiaId = familiaId,
                                    alias = alias,
                                    referenciaSolicitud = referenciaSolicitud,
                                    datosConfiguracion = datosConfiguracion
                                )
                            }
                            .addOnFailureListener { error ->

                                procesandoRecuperacion = false

                                estadoVinculacion.text =
                                    "No se pudo consultar la configuración anterior: " +
                                        (error.localizedMessage ?: "")
                            }
                    }
                    .addOnFailureListener { error ->

                        procesandoRecuperacion = false

                        estadoVinculacion.text =
                            "No se pudo comprobar el dispositivo anterior: " +
                                (error.localizedMessage ?: "")
                    }
            }
            .addOnFailureListener { error ->

                procesandoRecuperacion = false

                estadoVinculacion.text =
                    "No se pudo consultar la aprobación: " +
                        (error.localizedMessage ?: "")
            }
    }

    // REGISTRAR EL NUEVO DISPOSITIVO RECUPERADO

    private fun ejecutarRecuperacion(
        uid: String,
        familiaId: String,
        alias: String,
        referenciaSolicitud: com.google.firebase.firestore.DocumentReference,
        datosConfiguracion: Map<String, Any>?
    ) {

        val firestore = FirebaseFirestore.getInstance()

        val referenciaDispositivo = firestore
            .collection("familias")
            .document(familiaId)
            .collection("dispositivos")
            .document(uid)

        val referenciaPrincipal = firestore
            .collection("dispositivos")
            .document(uid)

        val referenciaConfiguracionNueva =
            referenciaDispositivo
                .collection("configuracion")
                .document("control")

        val identificador =
            obtenerIdentificadorDispositivo()

        val datosDispositivo = hashMapOf<String, Any>(
            "uid" to uid,
            "modelo" to Build.MODEL,
            "fabricante" to Build.MANUFACTURER,
            "plataforma" to "Android",
            "codigoVinculacion" to "",
            "aliasFamilia" to alias,
            "identificadorDispositivo" to identificador,
            "vinculadoEn" to FieldValue.serverTimestamp()
        )

        val lote = firestore.batch()

        lote.set(
            referenciaDispositivo,
            datosDispositivo
        )

        lote.set(
            referenciaPrincipal,
            mapOf(
                "familiaId" to familiaId,
                "aliasFamilia" to alias,
                "estado" to "vinculado",
                "codigoVinculacion" to "",
                "identificadorDispositivo" to identificador,
                "vinculadoEn" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )

        // COPIAR LA CONFIGURACION ANTERIOR SI EXISTE

        if (datosConfiguracion != null) {
            lote.set(
                referenciaConfiguracionNueva,
                datosConfiguracion
            )
        }

        // MARCAR LA SOLICITUD COMO COMPLETADA

        lote.update(
            referenciaSolicitud,
            mapOf(
                "estado" to "completado",
                "completadoEn" to FieldValue.serverTimestamp()
            )
        )

        estadoVinculacion.text =
            "Autorización recibida. Recuperando vinculación..."

        lote.commit()
            .addOnSuccessListener {

                procesandoRecuperacion = false

                escuchaRecuperacion?.remove()
                escuchaRecuperacion = null

                campoAlias.isEnabled = false
                campoCodigo.isEnabled = false

                actualizarEstadoVinculacion(true, alias)

                estadoVinculacion.text =
                    if (datosConfiguracion != null) {
                        "Vinculación recuperada. Configuración anterior restaurada correctamente."
                    } else {
                        "Vinculación recuperada. El responsable todavía debe guardar la configuración."
                    }
            }
            .addOnFailureListener { error ->

                procesandoRecuperacion = false

                estadoVinculacion.text =
                    "No se pudo completar la recuperación: " +
                        (error.localizedMessage ?: "")
            }
    }

    // FINALIZAR OPERACIONES

    private fun finalizarVinculacion(mensaje: String) {

        estadoVinculacion.text = mensaje

        botonVincular.isEnabled = true
        botonRecuperar.isEnabled = true
    }

    private fun actualizarEstadoVinculacion(
        vinculado: Boolean,
        alias: String = ""
    ) {

        if (vinculado) {

            etiquetaEstado.text = "Vinculado"
            etiquetaEstado.setTextColor(Color.WHITE)
            etiquetaEstado.background = redondeado(
                Color.rgb(21, 128, 61), 30
            )

            estadoVinculacion.text =
                "Familia asociada: $alias"

            campoAlias.isEnabled = false
            campoCodigo.isEnabled = false
            botonVincular.isEnabled = false
            botonRecuperar.isEnabled = false

        } else {

            etiquetaEstado.text = "Sin vincular"
            etiquetaEstado.setTextColor(
                Color.rgb(146, 64, 14)
            )
            etiquetaEstado.background = redondeado(
                Color.rgb(254, 243, 199), 30
            )

            campoAlias.isEnabled = true
            campoCodigo.isEnabled = true
            botonVincular.isEnabled = true
            botonRecuperar.isEnabled = true

            estadoVinculacion.text =
                "Vinculación familiar pendiente."
        }
    }

    // ERRORES DE FIREBASE

    private fun mostrarErrorFirebase(mensaje: String) {

        estadoFirebase.text = mensaje

        estadoFirebase.setTextColor(
            Color.rgb(185, 28, 28)
        )

        estadoFirebase.background = redondeado(
            Color.rgb(254, 226, 226), 30
        )
    }

    // INTERFAZ PRINCIPAL GOLDEN CAGE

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

        // ENCABEZADO

        val encabezado = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val logo = ImageView(this).apply {
            setImageResource(R.drawable.ic_golden_cage)
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = "Logotipo Golden Cage"
        }

        encabezado.addView(
            logo,
            LinearLayout.LayoutParams(dp(64), dp(64))
        )

        val titulo = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }

        titulo.addView(
            texto("Golden Cage", 23f, oscuro, true)
        )

        titulo.addView(
            texto("Control parental inteligente", 12f, gris)
        )

        encabezado.addView(
            titulo,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        encabezado.addView(
            etiqueta("GC", oscuro, Color.WHITE)
        )

        contenido.addView(encabezado)
        espacio(contenido, 28)

        // TARJETA DEL DISPOSITIVO

        val principal = tarjeta(Color.WHITE)

        principal.addView(
            texto("MI DISPOSITIVO", 12f, gris, true)
        )

        espacio(principal, 12)

        principal.addView(
            texto("Bienvenido a Golden Cage", 23f, oscuro, true)
        )

        espacio(principal, 8)

        principal.addView(
            texto(
                "Vincula este teléfono con tu familia.",
                14f,
                gris
            )
        )

        espacio(principal, 16)

        etiquetaEstado = etiqueta(
            "Sin vincular",
            Color.rgb(254, 243, 199),
            Color.rgb(146, 64, 14)
        )

        principal.addView(etiquetaEstado)

        espacio(principal, 14)

        principal.addView(
            texto("ESTADO DE FIREBASE", 12f, gris, true)
        )

        espacio(principal, 8)

        estadoFirebase = etiqueta(
            "Conectando...",
            Color.rgb(219, 234, 254),
            azul
        )

        principal.addView(estadoFirebase)

        contenido.addView(principal)
        espacio(contenido, 28)

        // VINCULACION FAMILIAR

        contenido.addView(
            texto("Vinculación familiar", 20f, oscuro, true)
        )

        espacio(contenido, 14)

        val tarjetaVinculacion = tarjeta(Color.WHITE)

        tarjetaVinculacion.addView(
            texto(
                "Introduce los datos que aparecen en el panel web.",
                14f,
                gris
            )
        )

        espacio(tarjetaVinculacion, 18)

        tarjetaVinculacion.addView(
            texto("Alias de familia", 14f, oscuro, true)
        )

        espacio(tarjetaVinculacion, 8)

        campoAlias = crearCampo(
            "Ejemplo: FAM-ABC234",
            InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        )

        tarjetaVinculacion.addView(campoAlias)

        espacio(tarjetaVinculacion, 16)

        tarjetaVinculacion.addView(
            texto("Código temporal", 14f, oscuro, true)
        )

        espacio(tarjetaVinculacion, 8)

        campoCodigo = crearCampo(
            "Introduce los 10 caracteres",
            InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        )

        tarjetaVinculacion.addView(campoCodigo)

        espacio(tarjetaVinculacion, 18)

        botonVincular = Button(this).apply {
            text = "Vincular con código"
            isAllCaps = false
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(oscuro)
            background = redondeado(dorado, 12)
        }

        tarjetaVinculacion.addView(
            botonVincular,
            LinearLayout.LayoutParams(-1, dp(52))
        )

        espacio(tarjetaVinculacion, 12)

        botonRecuperar = Button(this).apply {
            text = "Solicitar recuperación"
            isAllCaps = false
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = redondeado(azul, 12)
        }

        tarjetaVinculacion.addView(
            botonRecuperar,
            LinearLayout.LayoutParams(-1, dp(52))
        )

        espacio(tarjetaVinculacion, 14)

        tarjetaVinculacion.addView(
            texto(
                "Si reinstalaste la aplicación, introduce el alias familiar " +
                    "y solicita recuperar el vínculo. El responsable deberá " +
                    "autorizarlo desde el panel web.",
                12f,
                gris
            )
        )

        espacio(tarjetaVinculacion, 14)

        estadoVinculacion = texto(
            "Vinculación familiar pendiente.",
            13f,
            gris
        )

        tarjetaVinculacion.addView(estadoVinculacion)

        contenido.addView(tarjetaVinculacion)

        espacio(contenido, 28)

        // PERMISOS DEL TELEFONO

        contenido.addView(
            texto(
                "Permisos del teléfono",
                20f,
                oscuro,
                true
            )
        )

        espacio(contenido, 14)

        // PERMISO DE ACCESO AL USO DE APLICACIONES

        val tarjetaPermiso = tarjeta(Color.WHITE)

        tarjetaPermiso.addView(
            texto(
                "Golden Cage necesita autorización de Android para consultar " +
                    "el tiempo de uso de las aplicaciones y poder aplicar " +
                    "los límites que configure el responsable.",
                13f,
                gris
            )
        )

        espacio(tarjetaPermiso, 14)

        estadoPermisoUso = etiqueta(
            "Comprobando permiso...",
            fondo,
            gris
        )

        tarjetaPermiso.addView(estadoPermisoUso)

        espacio(tarjetaPermiso, 14)

        botonPermisoUso = Button(this).apply {
            text = "Conceder acceso al uso"
            isAllCaps = false
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = redondeado(azul, 12)
        }

        tarjetaPermiso.addView(
            botonPermisoUso,
            LinearLayout.LayoutParams(-1, dp(52))
        )

        espacio(tarjetaPermiso, 12)

        tarjetaPermiso.addView(
            texto(
                "Al pulsar el botón se abrirán los ajustes de Android. " +
                    "Busca Golden Cage en la lista y activa su permiso " +
                    "de acceso a los datos de uso.",
                12f,
                gris
            )
        )

        contenido.addView(tarjetaPermiso)

        espacio(contenido, 14)

        // SERVICIO DE ACCESIBILIDAD

        val tarjetaAccesibilidad = tarjeta(Color.WHITE)

        tarjetaAccesibilidad.addView(
            texto(
                "Bloqueo de aplicaciones",
                17f,
                oscuro,
                true
            )
        )

        espacio(tarjetaAccesibilidad, 10)

        tarjetaAccesibilidad.addView(
            texto(
                "Este servicio permite a Golden Cage detectar qué aplicación " +
                    "está abierta para aplicar los bloqueos configurados por " +
                    "el responsable. No necesita leer el contenido de la pantalla.",
                13f,
                gris
            )
        )

        espacio(tarjetaAccesibilidad, 14)

        estadoAccesibilidad = etiqueta(
            "Comprobando accesibilidad...",
            fondo,
            gris
        )

        tarjetaAccesibilidad.addView(estadoAccesibilidad)

        espacio(tarjetaAccesibilidad, 14)

        botonAccesibilidad = Button(this).apply {
            text = "Activar protección de aplicaciones"
            isAllCaps = false
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = redondeado(azul, 12)
        }

        tarjetaAccesibilidad.addView(
            botonAccesibilidad,
            LinearLayout.LayoutParams(-1, dp(52))
        )

        espacio(tarjetaAccesibilidad, 12)

        tarjetaAccesibilidad.addView(
            texto(
                "Android solicitará que actives manualmente el servicio " +
                    "de Golden Cage en Accesibilidad. Solo se bloquearán " +
                    "las aplicaciones incluidas en la lista de bloqueadas, " +
                    "si los controles parentales están activados.",
                12f,
                gris
            )
        )

        contenido.addView(tarjetaAccesibilidad)

        espacio(contenido, 28)

        // CONFIGURACION RECIBIDA DEL PANEL

        contenido.addView(
            texto(
                "Configuración recibida del panel",
                20f,
                oscuro,
                true
            )
        )

        espacio(contenido, 14)

        val tarjetaConfiguracion = tarjeta(Color.WHITE)

        tarjetaConfiguracion.addView(
            texto(
                "Esta sección muestra los datos que el responsable guarda en el panel web.",
                13f,
                gris
            )
        )

        espacio(tarjetaConfiguracion, 14)

        estadoConfiguracion = etiqueta(
            "Esperando configuración...",
            fondo,
            gris
        )

        tarjetaConfiguracion.addView(estadoConfiguracion)

        espacio(tarjetaConfiguracion, 16)

        textoEstadoControl = texto(
            "Controles parentales: Sin información",
            15f,
            oscuro,
            true
        )

        tarjetaConfiguracion.addView(textoEstadoControl)

        espacio(tarjetaConfiguracion, 12)

        textoLimiteDiario = texto(
            "Límite diario general: Sin información",
            14f,
            oscuro
        )

        tarjetaConfiguracion.addView(textoLimiteDiario)

        espacio(tarjetaConfiguracion, 12)

        textoBloqueoTotal = texto(
            "Bloqueo general solicitado: Sin información",
            14f,
            oscuro
        )

        tarjetaConfiguracion.addView(textoBloqueoTotal)

        espacio(tarjetaConfiguracion, 18)

        tarjetaConfiguracion.addView(
            texto("HORARIOS POR DÍA", 12f, gris, true)
        )

        espacio(tarjetaConfiguracion, 8)

        textoHorarios = texto(
            "Esperando configuración...",
            13f,
            oscuro
        )

        tarjetaConfiguracion.addView(textoHorarios)

        espacio(tarjetaConfiguracion, 18)

        tarjetaConfiguracion.addView(
            texto("APLICACIONES BLOQUEADAS", 12f, gris, true)
        )

        espacio(tarjetaConfiguracion, 8)

        textoAplicacionesBloqueadas = texto(
            "Esperando configuración...",
            13f,
            oscuro
        )

        tarjetaConfiguracion.addView(textoAplicacionesBloqueadas)

        espacio(tarjetaConfiguracion, 18)

        tarjetaConfiguracion.addView(
            texto("APLICACIONES PERMITIDAS", 12f, gris, true)
        )

        espacio(tarjetaConfiguracion, 8)

        textoAplicacionesPermitidas = texto(
            "Esperando configuración...",
            13f,
            oscuro
        )

        tarjetaConfiguracion.addView(textoAplicacionesPermitidas)

        contenido.addView(tarjetaConfiguracion)

        espacio(contenido, 28)

        contenido.addView(
            texto(
                "Golden Cage - Versión 1.0",
                12f,
                gris
            ).apply {
                gravity = Gravity.CENTER
            }
        )

        return scroll
    }

    private fun crearCampo(
        sugerencia: String,
        tipo: Int
    ): EditText {

        return EditText(this).apply {
            hint = sugerencia
            textSize = 15f
            setTextColor(oscuro)
            setHintTextColor(gris)
            inputType = tipo
            isSingleLine = true
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = redondeado(fondo, 10)
        }
    }

    // COMPONENTES VISUALES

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

        layout.addView(
            View(this),
            LinearLayout.LayoutParams(1, dp(alto))
        )
    }

    private fun dp(valor: Int): Int {

        return (
            valor * resources.displayMetrics.density
        ).toInt()
    }
}
