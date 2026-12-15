import { auth, db } from "./firebase.js";

import {
    createUserWithEmailAndPassword,
    signInWithEmailAndPassword,
    onAuthStateChanged,
    signOut
} from "https://www.gstatic.com/firebasejs/12.6.0/firebase-auth.js";

import {
    doc,
    getDoc,
    setDoc,
    updateDoc,
    collection,
    getDocs,
    onSnapshot,
    runTransaction,
    serverTimestamp,
    Timestamp,
    writeBatch,
    deleteField
} from "https://www.gstatic.com/firebasejs/12.6.0/firebase-firestore.js";

// =====================================================
// ELEMENTOS DE LA INTERFAZ
// =====================================================

const formulario = document.getElementById("formularioAcceso");
const correo = document.getElementById("correo");
const contrasena = document.getElementById("contrasena");

const btnRegistro = document.getElementById("btnRegistro");
const btnCerrarSesion = document.getElementById("btnCerrarSesion");
const btnCrearFamilia = document.getElementById("btnCrearFamilia");
const btnGenerarCodigo = document.getElementById("btnGenerarCodigo");
const btnEliminarFamilia = document.getElementById("btnEliminarFamilia");

const seccionAcceso = document.getElementById("seccionAcceso");
const seccionPanel = document.getElementById("seccionPanel");

const mensajeAcceso = document.getElementById("mensajeAcceso");
const mensajeGeneral = document.getElementById("mensajeGeneral");

const correoUsuario = document.getElementById("correoUsuario");
const nombreFamilia = document.getElementById("nombreFamilia");

const familiaNoCreada = document.getElementById("familiaNoCreada");
const familiaCreada = document.getElementById("familiaCreada");

const aliasFamilia = document.getElementById("aliasFamilia");
const contenedorCodigo = document.getElementById("contenedorCodigo");
const codigoVinculacion = document.getElementById("codigoVinculacion");
const expiracionCodigo = document.getElementById("expiracionCodigo");

const listaDispositivos = document.getElementById("listaDispositivos");
const listaSolicitudesRecuperacion =
    document.getElementById("listaSolicitudesRecuperacion");

const editorDispositivo = document.getElementById("editorDispositivo");
const nombreDispositivoSeleccionado = document.getElementById("nombreDispositivoSeleccionado");
const idDispositivoSeleccionado = document.getElementById("idDispositivoSeleccionado");

const estadoConfiguracion = document.getElementById("estadoConfiguracion");
const limiteGeneralMinutos = document.getElementById("limiteGeneralMinutos");
const editorSemana = document.getElementById("editorSemana");

const aplicacionesBloqueadas = document.getElementById("aplicacionesBloqueadas");
const aplicacionesPermitidas = document.getElementById("aplicacionesPermitidas");

const estadoPestillo = document.getElementById("estadoPestillo");
const btnActivarBloqueo = document.getElementById("btnActivarBloqueo");
const btnDesactivarBloqueo = document.getElementById("btnDesactivarBloqueo");

const btnGuardarConfiguracion = document.getElementById("btnGuardarConfiguracion");
const btnCerrarEditor = document.getElementById("btnCerrarEditor");

const estadoDeviceOwner = document.getElementById("estadoDeviceOwner");

// =====================================================
// VARIABLES GENERALES
// =====================================================

const ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

const DIAS = [
    { id: "lunes", nombre: "Lunes", inicio: "07:00", fin: "21:00" },
    { id: "martes", nombre: "Martes", inicio: "07:00", fin: "21:00" },
    { id: "miercoles", nombre: "Miércoles", inicio: "07:00", fin: "21:00" },
    { id: "jueves", nombre: "Jueves", inicio: "07:00", fin: "21:00" },
    { id: "viernes", nombre: "Viernes", inicio: "07:00", fin: "22:00" },
    { id: "sabado", nombre: "Sábado", inicio: "09:00", fin: "23:00" },
    { id: "domingo", nombre: "Domingo", inicio: "09:00", fin: "21:00" }
];

let usuarioActual = null;
let detenerDispositivos = null;
let detenerSolicitudesRecuperacion = null;

let familiaActualId = null;
let dispositivoSeleccionadoId = null;

let bloqueoTotalSolicitado = false;

// =====================================================
// MENSAJES
// =====================================================

function mostrarMensaje(elemento, mensaje) {
    elemento.textContent = mensaje;
    elemento.classList.remove("oculto");
}

function ocultarMensaje(elemento) {
    elemento.textContent = "";
    elemento.classList.add("oculto");
}

function mensajeError(error) {
    console.error(error);

    mostrarMensaje(
        mensajeGeneral,
        error.message || "Ocurrió un error."
    );
}

function mostrarEstadoConfiguracion(mensaje, tipo = "") {
    estadoConfiguracion.textContent = mensaje;
    estadoConfiguracion.className = "estado";

    if (tipo) {
        estadoConfiguracion.classList.add(tipo);
    }
}

// =====================================================
// GENERACIÓN DE IDENTIFICADORES
// =====================================================

function generarTexto(longitud) {
    const valores = new Uint32Array(longitud);

    crypto.getRandomValues(valores);

    return Array.from(
        valores,
        valor => ALFABETO[valor % ALFABETO.length]
    ).join("");
}

function generarAlias() {
    return "FAM-" + generarTexto(6);
}

function generarCodigo() {
    return generarTexto(10);
}

// =====================================================
// FECHA DE VINCULACIÓN
// =====================================================

function obtenerFechaVinculacion(datos) {
    const fecha = datos?.vinculadoEn;

    if (fecha && typeof fecha.toMillis === "function") {
        return fecha.toMillis();
    }

    if (fecha instanceof Date) {
        return fecha.getTime();
    }

    return null;
}

function obtenerFechaSolicitud(fecha) {
    if (fecha && typeof fecha.toDate === "function") {
        return fecha.toDate().toLocaleString();
    }

    if (fecha instanceof Date) {
        return fecha.toLocaleString();
    }

    return "Fecha no disponible";
}

// =====================================================
// CONFIGURACIÓN PREDETERMINADA
// =====================================================

function obtenerConfiguracionPredeterminada() {
    const horarios = {};

    for (const dia of DIAS) {
        horarios[dia.id] = {
            activo: true,
            inicio: dia.inicio,
            fin: dia.fin,
            limiteMinutos: 0
        };
    }

    return {
        version: 1,
        activo: false,
        limiteDiarioMinutos: 120,
        horarios,
        aplicacionesBloqueadas: [],
        aplicacionesPermitidas: [],
        bloqueoTotalSolicitado: false
    };
}

// =====================================================
// CREAR LOS CONTROLES SEMANALES
// =====================================================

function crearEditorSemana() {
    editorSemana.replaceChildren();

    for (const dia of DIAS) {
        const contenedor = document.createElement("div");
        contenedor.className = "dia";

        const nombre = document.createElement("strong");
        nombre.className = "nombre-dia";
        nombre.textContent = dia.nombre;

        const inicio = document.createElement("input");
        inicio.type = "time";
        inicio.id = `inicio_${dia.id}`;
        inicio.setAttribute("aria-label", `Inicio ${dia.nombre}`);

        const fin = document.createElement("input");
        fin.type = "time";
        fin.id = `fin_${dia.id}`;
        fin.setAttribute("aria-label", `Fin ${dia.nombre}`);

        const limite = document.createElement("input");
        limite.type = "number";
        limite.min = "0";
        limite.max = "1440";
        limite.id = `limite_${dia.id}`;
        limite.placeholder = "Sin límite";
        limite.title = `Límite de minutos para ${dia.nombre}`;

        const etiquetaLimite = document.createElement("label");
        etiquetaLimite.textContent = "Min/día";
        etiquetaLimite.htmlFor = limite.id;

        const grupoLimite = document.createElement("div");
        grupoLimite.appendChild(etiquetaLimite);
        grupoLimite.appendChild(limite);

        const activo = document.createElement("input");
        activo.type = "checkbox";
        activo.id = `activo_${dia.id}`;
        activo.checked = true;

        const etiquetaActivo = document.createElement("label");
        etiquetaActivo.className = "dia-activo";
        etiquetaActivo.htmlFor = activo.id;
        etiquetaActivo.appendChild(activo);
        etiquetaActivo.appendChild(
            document.createTextNode(" Habilitado")
        );

        contenedor.appendChild(nombre);
        contenedor.appendChild(inicio);
        contenedor.appendChild(fin);
        contenedor.appendChild(grupoLimite);
        contenedor.appendChild(etiquetaActivo);

        editorSemana.appendChild(contenedor);
    }
}

crearEditorSemana();

// =====================================================
// ALIAS ÚNICO DE FAMILIA
// =====================================================

async function asegurarAliasFamilia(uid) {
    const referenciaFamilia = doc(db, "familias", uid);

    for (let intento = 0; intento < 20; intento++) {
        const alias = generarAlias();

        const referenciaAlias = doc(
            db,
            "familiasAlias",
            alias
        );

        const resultado = await runTransaction(
            db,
            async (transaccion) => {
                const familia = await transaccion.get(
                    referenciaFamilia
                );

                if (!familia.exists()) {
                    throw new Error("La familia no existe.");
                }

                const datosFamilia = familia.data();

                if (datosFamilia.codigoFamilia) {
                    return datosFamilia.codigoFamilia;
                }

                const aliasExistente = await transaccion.get(
                    referenciaAlias
                );

                if (aliasExistente.exists()) {
                    return null;
                }

                transaccion.set(referenciaAlias, {
                    familiaId: uid,
                    propietarioUid: uid,
                    creadoEn: serverTimestamp()
                });

                transaccion.update(referenciaFamilia, {
                    codigoFamilia: alias
                });

                return alias;
            }
        );

        if (resultado) {
            return resultado;
        }
    }

    throw new Error("No fue posible generar un alias único.");
}

// =====================================================
// CREAR FAMILIA
// =====================================================

async function crearFamilia() {
    if (!usuarioActual) {
        throw new Error("No hay una sesión activa.");
    }

    const nombre = nombreFamilia.value.trim();

    if (!nombre) {
        throw new Error("Escribe el nombre de la familia.");
    }

    const referenciaFamilia = doc(
        db,
        "familias",
        usuarioActual.uid
    );

    await setDoc(referenciaFamilia, {
        propietarioUid: usuarioActual.uid,
        nombre,
        creadoEn: serverTimestamp()
    });

    await cargarFamilia(usuarioActual.uid);
}

// =====================================================
// DETENER ESCUCHAS
// =====================================================

function detenerEscuchasFamilia() {
    if (detenerDispositivos) {
        detenerDispositivos();
        detenerDispositivos = null;
    }

    if (detenerSolicitudesRecuperacion) {
        detenerSolicitudesRecuperacion();
        detenerSolicitudesRecuperacion = null;
    }
}

// =====================================================
// CARGAR FAMILIA
// =====================================================

async function cargarFamilia(uid) {
    const referenciaFamilia = doc(
        db,
        "familias",
        uid
    );

    const resultado = await getDoc(referenciaFamilia);

    if (!resultado.exists()) {
        familiaNoCreada.classList.remove("oculto");
        familiaCreada.classList.add("oculto");
        editorDispositivo.classList.add("oculto");

        familiaActualId = null;
        dispositivoSeleccionadoId = null;

        detenerEscuchasFamilia();

        if (listaSolicitudesRecuperacion) {
            listaSolicitudesRecuperacion.replaceChildren();
        }

        return;
    }

    const alias = await asegurarAliasFamilia(uid);

    familiaActualId = uid;

    familiaNoCreada.classList.add("oculto");
    familiaCreada.classList.remove("oculto");

    aliasFamilia.textContent = alias;

    escucharDispositivos(uid);
    escucharSolicitudesRecuperacion(uid);
}

// =====================================================
// ESCUCHAR DISPOSITIVOS Y DETECTAR DUPLICADOS
// =====================================================

function escucharDispositivos(uid) {
    if (detenerDispositivos) {
        detenerDispositivos();
        detenerDispositivos = null;
    }

    const referenciaDispositivos = collection(
        db,
        "familias",
        uid,
        "dispositivos"
    );

    detenerDispositivos = onSnapshot(
        referenciaDispositivos,
        (resultado) => {
            listaDispositivos.replaceChildren();

            if (resultado.empty) {
                const aviso = document.createElement("p");
                aviso.className = "nota";
                aviso.textContent =
                    "Todavía no hay dispositivos vinculados.";

                listaDispositivos.appendChild(aviso);

                editorDispositivo.classList.add("oculto");

                return;
            }

            const gruposPorIdentificador = new Map();

            for (const documento of resultado.docs) {
                const datos = documento.data();

                const identificador =
                    typeof datos.identificadorDispositivo === "string"
                        ? datos.identificadorDispositivo.trim()
                        : "";

                if (!identificador) {
                    continue;
                }

                if (!gruposPorIdentificador.has(identificador)) {
                    gruposPorIdentificador.set(identificador, []);
                }

                gruposPorIdentificador
                    .get(identificador)
                    .push({
                        uid: documento.id,
                        datos
                    });
            }

            const duplicados = new Map();

            for (const [identificador, dispositivos] of gruposPorIdentificador) {
                if (dispositivos.length > 1) {
                    const fechas = dispositivos
                        .map(item => obtenerFechaVinculacion(item.datos))
                        .filter(fecha => Number.isFinite(fecha));

                    const fechaMasReciente = fechas.length > 0
                        ? Math.max(...fechas)
                        : null;

                    duplicados.set(identificador, {
                        cantidad: dispositivos.length,
                        fechaMasReciente
                    });
                }
            }

            if (duplicados.size > 0) {
                const avisoDuplicados = document.createElement("p");
                avisoDuplicados.className = "nota";
                avisoDuplicados.textContent =
                    "Atención: se detectaron posibles vínculos duplicados. Revisa los avisos de los dispositivos.";

                listaDispositivos.appendChild(avisoDuplicados);
            }

            let dispositivoSeleccionadoExiste = false;

            resultado.forEach((documento) => {
                const datos = documento.data();
                const uidDispositivo = documento.id;

                if (uidDispositivo === dispositivoSeleccionadoId) {
                    dispositivoSeleccionadoExiste = true;
                }

                const elemento = document.createElement("div");
                elemento.className = "dispositivo";

                const nombre = document.createElement("strong");
                nombre.textContent =
                    datos.modelo || "Dispositivo Android";

                const detalle = document.createElement("p");
                detalle.textContent =
                    "Fabricante: " +
                    (datos.fabricante || "No especificado");

                const uidElemento = document.createElement("small");
                uidElemento.className = "nota";
                uidElemento.textContent =
                    "ID: " + uidDispositivo;

                elemento.appendChild(nombre);
                elemento.appendChild(detalle);
                elemento.appendChild(uidElemento);

                const identificador =
                    typeof datos.identificadorDispositivo === "string"
                        ? datos.identificadorDispositivo.trim()
                        : "";

                const grupoDuplicado = identificador
                    ? duplicados.get(identificador)
                    : null;

                if (grupoDuplicado) {
                    const aviso = document.createElement("p");
                    aviso.className = "nota";
                    aviso.textContent =
                        "Posible duplicado: este teléfono comparte su identificador con otro vínculo de esta familia.";

                    elemento.appendChild(aviso);

                    const fechaDispositivo =
                        obtenerFechaVinculacion(datos);

                    const puedeRetirar =
                        Number.isFinite(fechaDispositivo) &&
                        Number.isFinite(grupoDuplicado.fechaMasReciente) &&
                        fechaDispositivo < grupoDuplicado.fechaMasReciente;

                    if (puedeRetirar) {
                        const botonRetirar = document.createElement("button");

                        botonRetirar.type = "button";
                        botonRetirar.textContent =
                            "Retirar vínculo anterior";
                        botonRetirar.className = "boton-peligro";

                        botonRetirar.addEventListener("click", async () => {
                            const confirmar = window.confirm(
                                "Este registro tiene una fecha de vinculación anterior a otro registro con el mismo identificador de teléfono.\n\nSe eliminarán el vínculo familiar, su configuración y su estado administrativo. El registro principal de Firebase se conservará.\n\n¿Deseas retirar este vínculo anterior?"
                            );

                            if (!confirmar) {
                                return;
                            }

                            botonRetirar.disabled = true;

                            try {
                                await desvincularDispositivo(uidDispositivo);
                            } catch (error) {
                                mensajeError(error);
                                botonRetirar.disabled = false;
                            }
                        });

                        elemento.appendChild(botonRetirar);
                    } else {
                        const notaFecha = document.createElement("p");
                        notaFecha.className = "nota";
                        notaFecha.textContent =
                            "No se puede determinar con seguridad que este sea el vínculo anterior. No se ofrece su eliminación automática.";

                        elemento.appendChild(notaFecha);
                    }
                }

                const boton = document.createElement("button");

                boton.type = "button";
                boton.textContent =
                    uidDispositivo === dispositivoSeleccionadoId
                        ? "Dispositivo seleccionado"
                        : "Administrar dispositivo";

                boton.disabled =
                    uidDispositivo === dispositivoSeleccionadoId;

                boton.addEventListener("click", () => {
                    seleccionarDispositivo(
                        uidDispositivo,
                        datos
                    );
                });

                const botonDesvincular = document.createElement("button");

                botonDesvincular.type = "button";
                botonDesvincular.textContent = "Desvincular dispositivo";
                botonDesvincular.className = "boton-peligro";

                botonDesvincular.addEventListener("click", async () => {
                    const confirmar = window.confirm(
                        "¿Deseas desvincular este dispositivo? Se eliminarán su configuración y su estado administrativo de esta familia. El registro del dispositivo se conservará para permitir una nueva vinculación."
                    );

                    if (!confirmar) {
                        return;
                    }

                    botonDesvincular.disabled = true;

                    try {
                        await desvincularDispositivo(uidDispositivo);
                    } catch (error) {
                        mensajeError(error);
                    } finally {
                        botonDesvincular.disabled = false;
                    }
                });

                elemento.appendChild(boton);
                elemento.appendChild(botonDesvincular);

                listaDispositivos.appendChild(elemento);
            });

            if (
                dispositivoSeleccionadoId &&
                !dispositivoSeleccionadoExiste
            ) {
                dispositivoSeleccionadoId = null;
                editorDispositivo.classList.add("oculto");
            }
        },
        (error) => {
            mensajeError(error);
        }
    );
}

// =====================================================
// SOLICITUDES DE RECUPERACIÓN
// =====================================================

function escucharSolicitudesRecuperacion(familiaId) {
    if (detenerSolicitudesRecuperacion) {
        detenerSolicitudesRecuperacion();
        detenerSolicitudesRecuperacion = null;
    }

    if (!listaSolicitudesRecuperacion) {
        console.error(
            "No se encontró el contenedor de solicitudes de recuperación."
        );
        return;
    }

    const referenciaSolicitudes = collection(
        db,
        "familias",
        familiaId,
        "solicitudesRecuperacion"
    );

    detenerSolicitudesRecuperacion = onSnapshot(
        referenciaSolicitudes,
        async (resultado) => {
            listaSolicitudesRecuperacion.replaceChildren();

            if (resultado.empty) {
                const aviso = document.createElement("p");
                aviso.className = "nota";
                aviso.textContent =
                    "No hay solicitudes de recuperación pendientes.";

                listaSolicitudesRecuperacion.appendChild(aviso);
                return;
            }

            let dispositivosFamilia = [];

            try {
                const resultadoDispositivos = await getDocs(
                    collection(
                        db,
                        "familias",
                        familiaId,
                        "dispositivos"
                    )
                );

                dispositivosFamilia = resultadoDispositivos.docs.map(
                    documento => ({
                        uid: documento.id,
                        datos: documento.data()
                    })
                );
            } catch (error) {
                console.error(
                    "No se pudieron consultar los dispositivos para comparar solicitudes:",
                    error
                );

                const aviso = document.createElement("p");
                aviso.className = "nota";
                aviso.textContent =
                    "No fue posible comprobar los dispositivos anteriores. No se pueden aprobar solicitudes en este momento.";

                listaSolicitudesRecuperacion.appendChild(aviso);
                return;
            }

            for (const documento of resultado.docs) {
                const solicitud = documento.data();
                const uidNuevo = documento.id;

                const elemento = document.createElement("div");
                elemento.className = "dispositivo";

                const titulo = document.createElement("strong");
                titulo.textContent =
                    solicitud.modelo || "Dispositivo Android";

                const fabricante = document.createElement("p");
                fabricante.textContent =
                    "Fabricante: " +
                    (solicitud.fabricante || "No especificado");

                const plataforma = document.createElement("p");
                plataforma.textContent =
                    "Plataforma: " +
                    (solicitud.plataforma || "No especificada");

                const uidElemento = document.createElement("small");
                uidElemento.className = "nota";
                uidElemento.textContent =
                    "Nuevo UID: " + uidNuevo;

                const fecha = document.createElement("p");
                fecha.className = "nota";
                fecha.textContent =
                    "Solicitado: " +
                    obtenerFechaSolicitud(solicitud.solicitadoEn);

                const estado = document.createElement("p");
                estado.className = "nota";
                estado.textContent =
                    "Estado: " + (solicitud.estado || "desconocido");

                elemento.appendChild(titulo);
                elemento.appendChild(fabricante);
                elemento.appendChild(plataforma);
                elemento.appendChild(uidElemento);
                elemento.appendChild(fecha);
                elemento.appendChild(estado);

                if (solicitud.estado !== "pendiente") {
                    const detalle = document.createElement("p");
                    detalle.className = "nota";

                    if (solicitud.estado === "aprobado") {
                        detalle.textContent =
                            "Solicitud aprobada. El teléfono debe completar la recuperación.";
                    } else if (solicitud.estado === "rechazado") {
                        detalle.textContent =
                            "Esta solicitud fue rechazada.";
                    } else {
                        detalle.textContent =
                            "Esta solicitud ya fue atendida.";
                    }

                    elemento.appendChild(detalle);
                    listaSolicitudesRecuperacion.appendChild(elemento);
                    continue;
                }

                const identificadorSolicitud =
                    typeof solicitud.identificadorDispositivo === "string"
                        ? solicitud.identificadorDispositivo.trim()
                        : "";

                const coincidencias = identificadorSolicitud
                    ? dispositivosFamilia.filter(item => {
                        const identificadorAnterior =
                            typeof item.datos.identificadorDispositivo === "string"
                                ? item.datos.identificadorDispositivo.trim()
                                : "";

                        return (
                            identificadorAnterior !== "" &&
                            identificadorAnterior === identificadorSolicitud
                        );
                    })
                    : [];

                if (coincidencias.length === 0) {
                    const aviso = document.createElement("p");
                    aviso.className = "nota";
                    aviso.textContent =
                        "No existe un dispositivo anterior con el mismo identificador. Por seguridad, no se puede aprobar esta solicitud.";

                    elemento.appendChild(aviso);
                } else {
                    const aviso = document.createElement("p");
                    aviso.className = "nota";
                    aviso.textContent =
                        "Se encontraron " +
                        coincidencias.length +
                        " dispositivo(s) anterior(es) con el mismo identificador.";

                    elemento.appendChild(aviso);

                    for (const coincidencia of coincidencias) {
                        const grupo = document.createElement("div");
                        grupo.className = "dia";

                        const nombreAnterior = document.createElement("strong");
                        nombreAnterior.textContent =
                            coincidencia.datos.modelo ||
                            "Dispositivo anterior";

                        const fabricanteAnterior = document.createElement("p");
                        fabricanteAnterior.textContent =
                            "Fabricante: " +
                            (coincidencia.datos.fabricante || "No especificado");

                        const uidAnterior = document.createElement("small");
                        uidAnterior.className = "nota";
                        uidAnterior.textContent =
                            "UID anterior: " + coincidencia.uid;

                        const botonAprobar = document.createElement("button");
                        botonAprobar.type = "button";
                        botonAprobar.textContent =
                            "Aprobar usando este dispositivo anterior";

                        botonAprobar.addEventListener("click", async () => {
                            const confirmar = window.confirm(
                                "¿Confirmas que el nuevo teléfono corresponde a este dispositivo anterior?\n\nDispositivo anterior: " +
                                (coincidencia.datos.modelo || "Android") +
                                "\nUID anterior: " + coincidencia.uid +
                                "\n\nLa aprobación permitirá que el teléfono complete la recuperación."
                            );

                            if (!confirmar) {
                                return;
                            }

                            botonAprobar.disabled = true;

                            try {
                                await aprobarSolicitudRecuperacion(
                                    familiaId,
                                    uidNuevo,
                                    coincidencia.uid
                                );

                                mostrarMensaje(
                                    mensajeGeneral,
                                    "Solicitud aprobada. El teléfono podrá completar la recuperación."
                                );
                            } catch (error) {
                                mensajeError(error);
                                botonAprobar.disabled = false;
                            }
                        });

                        grupo.appendChild(nombreAnterior);
                        grupo.appendChild(fabricanteAnterior);
                        grupo.appendChild(uidAnterior);
                        grupo.appendChild(botonAprobar);

                        elemento.appendChild(grupo);
                    }
                }

                const botonRechazar = document.createElement("button");
                botonRechazar.type = "button";
                botonRechazar.textContent = "Rechazar solicitud";
                botonRechazar.className = "boton-peligro";

                botonRechazar.addEventListener("click", async () => {
                    const confirmar = window.confirm(
                        "¿Deseas rechazar esta solicitud de recuperación?"
                    );

                    if (!confirmar) {
                        return;
                    }

                    botonRechazar.disabled = true;

                    try {
                        await rechazarSolicitudRecuperacion(
                            familiaId,
                            uidNuevo
                        );

                        mostrarMensaje(
                            mensajeGeneral,
                            "Solicitud de recuperación rechazada."
                        );
                    } catch (error) {
                        mensajeError(error);
                        botonRechazar.disabled = false;
                    }
                });

                elemento.appendChild(botonRechazar);
                listaSolicitudesRecuperacion.appendChild(elemento);
            }
        },
        (error) => {
            console.error(
                "Error al escuchar solicitudes de recuperación:",
                error
            );

            listaSolicitudesRecuperacion.replaceChildren();

            const aviso = document.createElement("p");
            aviso.className = "nota";
            aviso.textContent =
                "No se pudieron cargar las solicitudes de recuperación: " +
                error.message;

            listaSolicitudesRecuperacion.appendChild(aviso);
        }
    );
}

// =====================================================
// APROBAR SOLICITUD DE RECUPERACIÓN
// =====================================================

async function aprobarSolicitudRecuperacion(
    familiaId,
    uidNuevo,
    uidAnterior
) {
    if (!usuarioActual || usuarioActual.uid !== familiaId) {
        throw new Error(
            "Solo el propietario puede aprobar una recuperación."
        );
    }

    const referenciaSolicitud = doc(
        db,
        "familias",
        familiaId,
        "solicitudesRecuperacion",
        uidNuevo
    );

    const referenciaAnterior = doc(
        db,
        "familias",
        familiaId,
        "dispositivos",
        uidAnterior
    );

    const [resultadoSolicitud, resultadoAnterior] = await Promise.all([
        getDoc(referenciaSolicitud),
        getDoc(referenciaAnterior)
    ]);

    if (!resultadoSolicitud.exists()) {
        throw new Error("La solicitud ya no existe.");
    }

    if (!resultadoAnterior.exists()) {
        throw new Error("El dispositivo anterior ya no existe.");
    }

    const solicitud = resultadoSolicitud.data();
    const dispositivoAnterior = resultadoAnterior.data();

    if (solicitud.estado !== "pendiente") {
        throw new Error("Esta solicitud ya fue atendida.");
    }

    const identificadorSolicitud =
        typeof solicitud.identificadorDispositivo === "string"
            ? solicitud.identificadorDispositivo.trim()
            : "";

    const identificadorAnterior =
        typeof dispositivoAnterior.identificadorDispositivo === "string"
            ? dispositivoAnterior.identificadorDispositivo.trim()
            : "";

    if (
        !identificadorSolicitud ||
        identificadorSolicitud !== identificadorAnterior
    ) {
        throw new Error(
            "El identificador del teléfono no coincide con el dispositivo anterior."
        );
    }

    await updateDoc(referenciaSolicitud, {
        estado: "aprobado",
        resueltoEn: serverTimestamp(),
        resueltoPor: usuarioActual.uid,
        dispositivoAnteriorUid: uidAnterior
    });
}

// =====================================================
// RECHAZAR SOLICITUD DE RECUPERACIÓN
// =====================================================

async function rechazarSolicitudRecuperacion(
    familiaId,
    uidNuevo
) {
    if (!usuarioActual || usuarioActual.uid !== familiaId) {
        throw new Error(
            "Solo el propietario puede rechazar una recuperación."
        );
    }

    const referenciaSolicitud = doc(
        db,
        "familias",
        familiaId,
        "solicitudesRecuperacion",
        uidNuevo
    );

    const resultado = await getDoc(referenciaSolicitud);

    if (!resultado.exists()) {
        throw new Error("La solicitud ya no existe.");
    }

    if (resultado.data().estado !== "pendiente") {
        throw new Error("Esta solicitud ya fue atendida.");
    }

    await updateDoc(referenciaSolicitud, {
        estado: "rechazado",
        resueltoEn: serverTimestamp(),
        resueltoPor: usuarioActual.uid
    });
}

// =====================================================
// DESVINCULAR DISPOSITIVO
// =====================================================

async function desvincularDispositivo(uid) {
    if (!usuarioActual || !familiaActualId) {
        throw new Error("No hay una familia activa.");
    }

    const referenciaDispositivoFamilia = doc(
        db,
        "familias",
        familiaActualId,
        "dispositivos",
        uid
    );

    const referenciaConfiguracion = doc(
        db,
        "familias",
        familiaActualId,
        "dispositivos",
        uid,
        "configuracion",
        "control"
    );

    const referenciaEstado = doc(
        db,
        "familias",
        familiaActualId,
        "dispositivos",
        uid,
        "estado",
        "administracion"
    );

    const referenciaDispositivoPrincipal = doc(
        db,
        "dispositivos",
        uid
    );

    const lote = writeBatch(db);

    lote.delete(referenciaConfiguracion);
    lote.delete(referenciaEstado);
    lote.delete(referenciaDispositivoFamilia);

    lote.update(referenciaDispositivoPrincipal, {
        familiaId: "",
        aliasFamilia: "",
        estado: "sin_vincular",
        codigoVinculacion: "",
        vinculadoEn: deleteField()
    });

    await lote.commit();

    if (dispositivoSeleccionadoId === uid) {
        dispositivoSeleccionadoId = null;
        editorDispositivo.classList.add("oculto");
    }

    mostrarMensaje(
        mensajeGeneral,
        "Dispositivo desvinculado correctamente. Su registro se conservó y puede volver a vincularse."
    );
}

// =====================================================
// ELIMINAR FAMILIA COMPLETA
// =====================================================

async function eliminarFamiliaCompleta() {
    if (!usuarioActual || !familiaActualId) {
        throw new Error("No hay una familia activa.");
    }

    if (usuarioActual.uid !== familiaActualId) {
        throw new Error("La cuenta actual no es propietaria de esta familia.");
    }

    const idFamilia = familiaActualId;
    const referenciaFamilia = doc(db, "familias", idFamilia);
    const resultadoFamilia = await getDoc(referenciaFamilia);

    if (!resultadoFamilia.exists()) {
        throw new Error("La familia ya no existe.");
    }

    const datosFamilia = resultadoFamilia.data();
    const alias = datosFamilia.codigoFamilia || null;

    const resultadoDispositivos = await getDocs(
        collection(db, "familias", idFamilia, "dispositivos")
    );

    const resultadoCodigos = await getDocs(
        collection(db, "familias", idFamilia, "codigosVinculacion")
    );

    const resultadoSolicitudes = await getDocs(
        collection(db, "familias", idFamilia, "solicitudesRecuperacion")
    );

    const dispositivos = resultadoDispositivos.docs;
    const codigos = resultadoCodigos.docs;
    const solicitudes = resultadoSolicitudes.docs;

    const TAMANO_LOTE_DISPOSITIVOS = 100;

    for (
        let inicio = 0;
        inicio < dispositivos.length;
        inicio += TAMANO_LOTE_DISPOSITIVOS
    ) {
        const lote = writeBatch(db);

        const grupo = dispositivos.slice(
            inicio,
            inicio + TAMANO_LOTE_DISPOSITIVOS
        );

        for (const documento of grupo) {
            const uid = documento.id;

            const referenciaDispositivoFamilia = doc(
                db,
                "familias",
                idFamilia,
                "dispositivos",
                uid
            );

            const referenciaConfiguracion = doc(
                db,
                "familias",
                idFamilia,
                "dispositivos",
                uid,
                "configuracion",
                "control"
            );

            const referenciaEstado = doc(
                db,
                "familias",
                idFamilia,
                "dispositivos",
                uid,
                "estado",
                "administracion"
            );

            const referenciaDispositivoPrincipal = doc(
                db,
                "dispositivos",
                uid
            );

            lote.update(referenciaDispositivoPrincipal, {
                familiaId: "",
                aliasFamilia: "",
                estado: "sin_vincular",
                codigoVinculacion: "",
                vinculadoEn: deleteField()
            });

            lote.delete(referenciaConfiguracion);
            lote.delete(referenciaEstado);
            lote.delete(referenciaDispositivoFamilia);
        }

        await lote.commit();
    }

    const TAMANO_LOTE_CODIGOS = 450;

    for (
        let inicio = 0;
        inicio < codigos.length;
        inicio += TAMANO_LOTE_CODIGOS
    ) {
        const lote = writeBatch(db);

        const grupo = codigos.slice(
            inicio,
            inicio + TAMANO_LOTE_CODIGOS
        );

        for (const documento of grupo) {
            lote.delete(documento.ref);
        }

        await lote.commit();
    }

    const TAMANO_LOTE_SOLICITUDES = 450;

    for (
        let inicio = 0;
        inicio < solicitudes.length;
        inicio += TAMANO_LOTE_SOLICITUDES
    ) {
        const lote = writeBatch(db);

        const grupo = solicitudes.slice(
            inicio,
            inicio + TAMANO_LOTE_SOLICITUDES
        );

        for (const documento of grupo) {
            lote.delete(documento.ref);
        }

        await lote.commit();
    }

    if (alias) {
        const referenciaAlias = doc(
            db,
            "familiasAlias",
            alias
        );

        const loteAlias = writeBatch(db);
        loteAlias.delete(referenciaAlias);
        await loteAlias.commit();
    }

    const loteFinal = writeBatch(db);
    loteFinal.delete(referenciaFamilia);
    await loteFinal.commit();

    detenerEscuchasFamilia();

    familiaActualId = null;
    dispositivoSeleccionadoId = null;
    bloqueoTotalSolicitado = false;

    editorDispositivo.classList.add("oculto");
    familiaCreada.classList.add("oculto");
    familiaNoCreada.classList.remove("oculto");

    aliasFamilia.textContent = "";
    listaDispositivos.replaceChildren();
    listaSolicitudesRecuperacion.replaceChildren();
    contenedorCodigo.classList.add("oculto");

    mostrarMensaje(
        mensajeGeneral,
        "La familia fue eliminada correctamente. Los dispositivos quedaron desvinculados y sus registros principales se conservaron."
    );
}

// =====================================================
// RUTAS DE CONFIGURACIÓN
// =====================================================

function referenciaConfiguracion(uid) {
    return doc(
        db,
        "familias",
        familiaActualId,
        "dispositivos",
        uid,
        "configuracion",
        "control"
    );
}

// =====================================================
// SELECCIONAR DISPOSITIVO
// =====================================================

async function seleccionarDispositivo(uid, datos) {
    dispositivoSeleccionadoId = uid;

    nombreDispositivoSeleccionado.textContent =
        datos.modelo || "Dispositivo Android";

    idDispositivoSeleccionado.textContent =
        "ID: " + uid;

    editorDispositivo.classList.remove("oculto");

    mostrarEstadoConfiguracion(
        "Cargando configuración del dispositivo..."
    );

    await cargarConfiguracion(uid);
    await cargarEstadoAdministracion(uid);
}

// =====================================================
// CARGAR CONFIGURACIÓN
// =====================================================

async function cargarConfiguracion(uid) {
    const referencia = referenciaConfiguracion(uid);
    const resultado = await getDoc(referencia);

    const configuracion = resultado.exists()
        ? resultado.data()
        : obtenerConfiguracionPredeterminada();

    limiteGeneralMinutos.value =
        configuracion.limiteDiarioMinutos ?? 120;

    for (const dia of DIAS) {
        const horario = configuracion.horarios?.[dia.id] || {
            activo: true,
            inicio: dia.inicio,
            fin: dia.fin,
            limiteMinutos: 0
        };

        document.getElementById(
            `inicio_${dia.id}`
        ).value = horario.inicio;

        document.getElementById(
            `fin_${dia.id}`
        ).value = horario.fin;

        document.getElementById(
            `limite_${dia.id}`
        ).value = horario.limiteMinutos ?? 0;

        document.getElementById(
            `activo_${dia.id}`
        ).checked = horario.activo !== false;
    }

    aplicacionesBloqueadas.value = (
        configuracion.aplicacionesBloqueadas || []
    ).join("\n");

    aplicacionesPermitidas.value = (
        configuracion.aplicacionesPermitidas || []
    ).join("\n");

    bloqueoTotalSolicitado =
        configuracion.bloqueoTotalSolicitado === true;

    actualizarEstadoPestillo();

    mostrarEstadoConfiguracion(
        resultado.exists()
            ? "Configuración cargada."
            : "Este dispositivo todavía no tiene una configuración guardada.",
        resultado.exists() ? "activo" : ""
    );
}

// =====================================================
// RECOPILAR CONFIGURACIÓN
// =====================================================

function obtenerListaAplicaciones(texto) {
    return [
        ...new Set(
            texto
                .split(/\r?\n/)
                .map(item => item.trim())
                .filter(Boolean)
        )
    ];
}

function validarListaAplicaciones(lista, nombre) {
    const patron =
        /^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z][a-zA-Z0-9_]*)+$/;

    for (const paquete of lista) {
        if (!patron.test(paquete)) {
            throw new Error(
                `Identificador inválido en ${nombre}: ${paquete}`
            );
        }
    }

    if (lista.length > 200) {
        throw new Error(
            `La lista ${nombre} no puede superar 200 aplicaciones.`
        );
    }
}

function obtenerConfiguracionFormulario() {
    const limiteGeneral = Number(
        limiteGeneralMinutos.value
    );

    if (
        !Number.isInteger(limiteGeneral) ||
        limiteGeneral < 0 ||
        limiteGeneral > 1440
    ) {
        throw new Error(
            "El límite general debe estar entre 0 y 1440 minutos."
        );
    }

    const horarios = {};

    for (const dia of DIAS) {
        const inicio = document.getElementById(
            `inicio_${dia.id}`
        ).value;

        const fin = document.getElementById(
            `fin_${dia.id}`
        ).value;

        const limite = Number(
            document.getElementById(`limite_${dia.id}`).value || 0
        );

        const activo = document.getElementById(
            `activo_${dia.id}`
        ).checked;

        if (!inicio || !fin) {
            throw new Error(
                `Completa los horarios de ${dia.nombre}.`
            );
        }

        if (
            !Number.isInteger(limite) ||
            limite < 0 ||
            limite > 1440
        ) {
            throw new Error(
                `El límite de ${dia.nombre} debe estar entre 0 y 1440 minutos.`
            );
        }

        horarios[dia.id] = {
            activo,
            inicio,
            fin,
            limiteMinutos: limite
        };
    }

    const bloqueadas = obtenerListaAplicaciones(
        aplicacionesBloqueadas.value
    );

    const permitidas = obtenerListaAplicaciones(
        aplicacionesPermitidas.value
    );

    validarListaAplicaciones(
        bloqueadas,
        "aplicaciones bloqueadas"
    );

    validarListaAplicaciones(
        permitidas,
        "aplicaciones permitidas"
    );

    const coincidencias = bloqueadas.filter(
        paquete => permitidas.includes(paquete)
    );

    if (coincidencias.length > 0) {
        throw new Error(
            "Una aplicación no puede estar bloqueada y permitida al mismo tiempo: " +
            coincidencias.join(", ")
        );
    }

    return {
        version: 1,
        activo: true,
        limiteDiarioMinutos: limiteGeneral,
        horarios,
        aplicacionesBloqueadas: bloqueadas,
        aplicacionesPermitidas: permitidas,
        bloqueoTotalSolicitado
    };
}

// =====================================================
// GUARDAR CONFIGURACIÓN
// =====================================================

async function guardarConfiguracion() {
    if (!usuarioActual || !familiaActualId) {
        throw new Error("No hay una familia activa.");
    }

    if (!dispositivoSeleccionadoId) {
        throw new Error("Selecciona un dispositivo.");
    }

    const configuracion = obtenerConfiguracionFormulario();

    const referencia = referenciaConfiguracion(
        dispositivoSeleccionadoId
    );

    btnGuardarConfiguracion.disabled = true;

    try {
        await setDoc(referencia, {
            ...configuracion,
            actualizadoEn: serverTimestamp(),
            actualizadoPor: usuarioActual.uid
        });

        mostrarEstadoConfiguracion(
            "Configuración guardada. Pendiente de sincronización con Android.",
            "activo"
        );

        mostrarMensaje(
            mensajeGeneral,
            "Configuración guardada correctamente en Firebase."
        );
    } finally {
        btnGuardarConfiguracion.disabled = false;
    }
}

// =====================================================
// PESTILLO DE BLOQUEO TOTAL
// =====================================================

function actualizarEstadoPestillo() {
    estadoPestillo.textContent = bloqueoTotalSolicitado
        ? "Existe una orden de bloqueo total pendiente de aplicación por Android."
        : "No hay una orden de bloqueo total activa.";

    estadoPestillo.className = bloqueoTotalSolicitado
        ? "estado bloqueado"
        : "estado";
}

async function cambiarPestillo(nuevoEstado) {
    if (!dispositivoSeleccionadoId) {
        throw new Error("Selecciona un dispositivo.");
    }

    const estadoAnterior = bloqueoTotalSolicitado;

    bloqueoTotalSolicitado = nuevoEstado;

    actualizarEstadoPestillo();

    try {
        await guardarConfiguracion();
    } catch (error) {
        bloqueoTotalSolicitado = estadoAnterior;
        actualizarEstadoPestillo();

        throw error;
    }
}

// =====================================================
// ESTADO DE ADMINISTRACIÓN ANDROID
// =====================================================

async function cargarEstadoAdministracion(uid) {
    const referencia = doc(
        db,
        "familias",
        familiaActualId,
        "dispositivos",
        uid,
        "estado",
        "administracion"
    );

    const resultado = await getDoc(referencia);

    if (!resultado.exists()) {
        estadoDeviceOwner.textContent =
            "Android todavía no ha informado su estado Device Owner.";

        return;
    }

    const datos = resultado.data();

    if (datos.deviceOwner === true) {
        estadoDeviceOwner.textContent =
            "Android informa que este dispositivo tiene Device Owner.";

        estadoDeviceOwner.className = "estado activo";
    } else if (datos.deviceOwner === false) {
        estadoDeviceOwner.textContent =
            "Android informa que este dispositivo no tiene Device Owner.";

        estadoDeviceOwner.className = "estado";
    } else {
        estadoDeviceOwner.textContent =
            "Estado Device Owner sin verificar.";

        estadoDeviceOwner.className = "estado";
    }

    if (datos.verificadoEn) {
        const fecha = datos.verificadoEn.toDate();

        const detalle = document.createElement("p");
        detalle.className = "nota";
        detalle.textContent =
            "Último reporte: " + fecha.toLocaleString();

        estadoDeviceOwner.appendChild(detalle);
    }
}

// =====================================================
// GENERAR CÓDIGO DE VINCULACIÓN
// =====================================================

async function crearCodigoVinculacion() {
    if (!usuarioActual) {
        throw new Error("No hay una sesión activa.");
    }

    for (let intento = 0; intento < 20; intento++) {
        const codigo = generarCodigo();

        const referenciaCodigo = doc(
            db,
            "familias",
            usuarioActual.uid,
            "codigosVinculacion",
            codigo
        );

        const creado = await runTransaction(
            db,
            async (transaccion) => {
                const existente = await transaccion.get(
                    referenciaCodigo
                );

                if (existente.exists()) {
                    return false;
                }

                const expiracion = new Date(
                    Date.now() + 5 * 60 * 1000
                );

                transaccion.set(referenciaCodigo, {
                    estado: "pendiente",
                    creadoPor: usuarioActual.uid,
                    creadoEn: serverTimestamp(),
                    expiraEn: Timestamp.fromDate(expiracion),
                    usadoPor: null,
                    consumidoEn: null
                });

                return true;
            }
        );

        if (creado) {
            codigoVinculacion.textContent = codigo;

            expiracionCodigo.textContent =
                "Este código vence en 5 minutos y solo puede utilizarse una vez.";

            contenedorCodigo.classList.remove("oculto");

            return;
        }
    }

    throw new Error(
        "No fue posible generar un código disponible."
    );
}

// =====================================================
// INICIO DE SESIÓN
// =====================================================

formulario.addEventListener("submit", async (evento) => {
    evento.preventDefault();

    ocultarMensaje(mensajeAcceso);

    try {
        await signInWithEmailAndPassword(
            auth,
            correo.value.trim(),
            contrasena.value
        );
    } catch (error) {
        mostrarMensaje(
            mensajeAcceso,
            "No se pudo iniciar sesión: " + error.message
        );
    }
});

// =====================================================
// REGISTRO
// =====================================================

btnRegistro.addEventListener("click", async () => {
    ocultarMensaje(mensajeAcceso);

    try {
        await createUserWithEmailAndPassword(
            auth,
            correo.value.trim(),
            contrasena.value
        );
    } catch (error) {
        mostrarMensaje(
            mensajeAcceso,
            "No se pudo crear la cuenta: " + error.message
        );
    }
});

// =====================================================
// CREAR FAMILIA
// =====================================================

btnCrearFamilia.addEventListener("click", async () => {
    btnCrearFamilia.disabled = true;

    ocultarMensaje(mensajeGeneral);

    try {
        await crearFamilia();

        mostrarMensaje(
            mensajeGeneral,
            "Familia creada correctamente."
        );
    } catch (error) {
        mensajeError(error);
    } finally {
        btnCrearFamilia.disabled = false;
    }
});

// =====================================================
// ELIMINAR FAMILIA
// =====================================================

btnEliminarFamilia.addEventListener("click", async () => {
    const primeraConfirmacion = window.confirm(
        "¿Estás seguro de eliminar permanentemente esta familia? Se eliminarán sus códigos, solicitudes, configuraciones y vinculaciones."
    );

    if (!primeraConfirmacion) {
        return;
    }

    const segundaConfirmacion = window.confirm(
        "CONFIRMACIÓN FINAL: esta acción no se puede deshacer. Los dispositivos quedarán sin vincular. ¿Continuar?"
    );

    if (!segundaConfirmacion) {
        return;
    }

    btnEliminarFamilia.disabled = true;
    ocultarMensaje(mensajeGeneral);

    try {
        await eliminarFamiliaCompleta();
    } catch (error) {
        mensajeError(error);
    } finally {
        btnEliminarFamilia.disabled = false;
    }
});

// =====================================================
// GENERAR CÓDIGO
// =====================================================

btnGenerarCodigo.addEventListener("click", async () => {
    btnGenerarCodigo.disabled = true;

    ocultarMensaje(mensajeGeneral);

    try {
        await crearCodigoVinculacion();
    } catch (error) {
        mensajeError(error);
    } finally {
        btnGenerarCodigo.disabled = false;
    }
});

// =====================================================
// BOTONES DE CONFIGURACIÓN
// =====================================================

btnGuardarConfiguracion.addEventListener("click", async () => {
    ocultarMensaje(mensajeGeneral);

    try {
        await guardarConfiguracion();
    } catch (error) {
        mensajeError(error);
    }
});

btnActivarBloqueo.addEventListener("click", async () => {
    const confirmar = window.confirm(
        "¿Deseas activar el pestillo de bloqueo total para este dispositivo?"
    );

    if (!confirmar) {
        return;
    }

    ocultarMensaje(mensajeGeneral);

    try {
        await cambiarPestillo(true);
    } catch (error) {
        mensajeError(error);
    }
});

btnDesactivarBloqueo.addEventListener("click", async () => {
    const confirmar = window.confirm(
        "¿Deseas retirar la orden de bloqueo total?"
    );

    if (!confirmar) {
        return;
    }

    ocultarMensaje(mensajeGeneral);

    try {
        await cambiarPestillo(false);
    } catch (error) {
        mensajeError(error);
    }
});

btnCerrarEditor.addEventListener("click", () => {
    dispositivoSeleccionadoId = null;

    editorDispositivo.classList.add("oculto");

    if (familiaActualId) {
        escucharDispositivos(familiaActualId);
    }
});

// =====================================================
// CERRAR SESIÓN
// =====================================================

btnCerrarSesion.addEventListener("click", async () => {
    try {
        await signOut(auth);
    } catch (error) {
        mensajeError(error);
    }
});

// =====================================================
// ESTADO DE AUTENTICACIÓN
// =====================================================

onAuthStateChanged(auth, async (usuario) => {
    ocultarMensaje(mensajeAcceso);
    ocultarMensaje(mensajeGeneral);

    usuarioActual = usuario;

    detenerEscuchasFamilia();

    familiaActualId = null;
    dispositivoSeleccionadoId = null;

    editorDispositivo.classList.add("oculto");

    if (!usuario) {
        seccionPanel.classList.add("oculto");
        seccionAcceso.classList.remove("oculto");

        if (listaSolicitudesRecuperacion) {
            listaSolicitudesRecuperacion.replaceChildren();
        }

        return;
    }

    seccionAcceso.classList.add("oculto");
    seccionPanel.classList.remove("oculto");

    correoUsuario.textContent =
        usuario.email || "Usuario autenticado";

    try {
        await cargarFamilia(usuario.uid);
    } catch (error) {
        mensajeError(error);
    }
});
