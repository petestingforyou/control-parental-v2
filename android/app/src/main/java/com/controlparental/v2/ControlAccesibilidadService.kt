package com.controlparental.v2

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class ControlAccesibilidadService : AccessibilityService() {

    private var escuchaDispositivo: ListenerRegistration? = null
    private var escuchaConfiguracion: ListenerRegistration? = null

    private var familiaActual = ""

    @Volatile
    private var controlesActivos = false

    @Volatile
    private var aplicacionesBloqueadas: Set<String> = emptySet()

    @Volatile
    private var aplicacionesPermitidas: Set<String> = emptySet()

    override fun onServiceConnected() {
        super.onServiceConnected()
        iniciarConexionFirebase()
    }

    private fun iniciarConexionFirebase() {

        val auth = FirebaseAuth.getInstance()
        val usuario = auth.currentUser

        if (usuario != null) {
            escucharDispositivo(usuario.uid)
            return
        }

        auth.signInAnonymously()
            .addOnSuccessListener { resultado ->

                val uid = resultado.user?.uid

                if (uid != null) {
                    escucharDispositivo(uid)
                }
            }
    }

    private fun escucharDispositivo(uid: String) {

        escuchaDispositivo?.remove()

        val referencia = FirebaseFirestore.getInstance()
            .collection("dispositivos")
            .document(uid)

        escuchaDispositivo =
            referencia.addSnapshotListener { documento, error ->

                if (error != null || documento == null) {
                    return@addSnapshotListener
                }

                val familiaId =
                    documento.getString("familiaId") ?: ""

                if (familiaId.isBlank()) {

                    detenerConfiguracion()

                    controlesActivos = false
                    aplicacionesBloqueadas = emptySet()
                    aplicacionesPermitidas = emptySet()

                    return@addSnapshotListener
                }

                escucharConfiguracion(uid, familiaId)
            }
    }

    private fun escucharConfiguracion(
        uid: String,
        familiaId: String
    ) {

        if (
            familiaActual == familiaId &&
            escuchaConfiguracion != null
        ) {
            return
        }

        detenerConfiguracion()

        familiaActual = familiaId

        val referencia = FirebaseFirestore.getInstance()
            .collection("familias")
            .document(familiaId)
            .collection("dispositivos")
            .document(uid)
            .collection("configuracion")
            .document("control")

        escuchaConfiguracion =
            referencia.addSnapshotListener { documento, error ->

                if (error != null || documento == null) {
                    return@addSnapshotListener
                }

                if (!documento.exists()) {

                    controlesActivos = false
                    aplicacionesBloqueadas = emptySet()
                    aplicacionesPermitidas = emptySet()

                    return@addSnapshotListener
                }

                controlesActivos =
                    documento.getBoolean("activo") ?: false

                aplicacionesBloqueadas =
                    (documento.get("aplicacionesBloqueadas") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?.filter { it.isNotBlank() }
                        ?.toSet()
                        ?: emptySet()

                aplicacionesPermitidas =
                    (documento.get("aplicacionesPermitidas") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?.filter { it.isNotBlank() }
                        ?.toSet()
                        ?: emptySet()
            }
    }

    private fun detenerConfiguracion() {

        escuchaConfiguracion?.remove()
        escuchaConfiguracion = null

        familiaActual = ""
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {

        if (event == null) return

        if (event.eventType !=
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        ) {
            return
        }

        if (!controlesActivos) return

        val paquete = event.packageName?.toString() ?: return

        // Golden Cage nunca debe bloquearse a sí misma.

        if (paquete == packageName) return

        // Las aplicaciones permitidas tienen prioridad.

        if (paquete in aplicacionesPermitidas) return

        // Solo actuar cuando el paquete está en la lista de bloqueadas.

        if (paquete !in aplicacionesBloqueadas) return

        val regresoCorrecto =
            performGlobalAction(GLOBAL_ACTION_HOME)

        if (regresoCorrecto) {

            Toast.makeText(
                applicationContext,
                "Golden Cage: aplicación bloqueada",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onInterrupt() {
        // Android interrumpió temporalmente el servicio.
    }

    override fun onDestroy() {

        escuchaDispositivo?.remove()
        escuchaDispositivo = null

        detenerConfiguracion()

        super.onDestroy()
    }
}
