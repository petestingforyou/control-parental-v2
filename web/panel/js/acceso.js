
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
    onSnapshot,
    runTransaction,
    serverTimestamp,
    Timestamp
} from "https://www.gstatic.com/firebasejs/12.6.0/firebase-firestore.js";

// Elementos de la interfaz
const formulario = document.getElementById("formularioAcceso");
const correo = document.getElementById("correo");
const contrasena = document.getElementById("contrasena");

const btnRegistro = document.getElementById("btnRegistro");
const btnCerrarSesion = document.getElementById("btnCerrarSesion");
const btnCrearFamilia = document.getElementById("btnCrearFamilia");
const btnGenerarCodigo = document.getElementById("btnGenerarCodigo");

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

const ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

let usuarioActual = null;
let detenerDispositivos = null;

// Mensajes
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
    mostrarMensaje(mensajeGeneral, error.message || "Ocurrió un error.");
}

// Generación aleatoria de identificadores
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

// Crear alias único de familia
async function asegurarAliasFamilia(uid) {
    const referenciaFamilia = doc(db, "familias", uid);

    for (let intento = 0; intento < 20; intento++) {
        const alias = generarAlias();
        const referenciaAlias = doc(db, "familiasAlias", alias);

        const resultado = await runTransaction(db, async (transaccion) => {
            const familia = await transaccion.get(referenciaFamilia);

            if (!familia.exists()) {
                throw new Error("La familia no existe.");
            }

            const datosFamilia = familia.data();

            if (datosFamilia.codigoFamilia) {
                return datosFamilia.codigoFamilia;
            }

            const aliasExistente = await transaccion.get(referenciaAlias);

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
        });

        if (resultado) {
            return resultado;
        }
    }

    throw new Error("No fue posible generar un alias único.");
}

// Crear familia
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
        nombre: nombre,
        creadoEn: serverTimestamp()
    });

    await cargarFamilia(usuarioActual.uid);
}

// Cargar familia existente
async function cargarFamilia(uid) {
    const referenciaFamilia = doc(db, "familias", uid);
    const resultado = await getDoc(referenciaFamilia);

    if (!resultado.exists()) {
        familiaNoCreada.classList.remove("oculto");
        familiaCreada.classList.add("oculto");

        if (detenerDispositivos) {
            detenerDispositivos();
            detenerDispositivos = null;
        }

        return;
    }

    const datos = resultado.data();

    const alias = await asegurarAliasFamilia(uid);

    familiaNoCreada.classList.add("oculto");
    familiaCreada.classList.remove("oculto");

    aliasFamilia.textContent = alias;

    escucharDispositivos(uid);
}

// Escuchar cambios en los dispositivos vinculados
function escucharDispositivos(uid) {
    if (detenerDispositivos) {
        detenerDispositivos();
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
                aviso.textContent = "Todavía no hay dispositivos vinculados.";
                listaDispositivos.appendChild(aviso);
                return;
            }

            resultado.forEach((documento) => {
                const datos = documento.data();

                const elemento = document.createElement("div");
                elemento.className = "dispositivo";

                const nombre = document.createElement("strong");
                nombre.textContent =
                    datos.modelo || "Dispositivo Android";

                const detalle = document.createElement("p");
                detalle.textContent =
                    "Fabricante: " + (datos.fabricante || "No especificado");

                const uidElemento = document.createElement("small");
                uidElemento.textContent = "ID: " + documento.id;

                elemento.appendChild(nombre);
                elemento.appendChild(detalle);
                elemento.appendChild(uidElemento);

                listaDispositivos.appendChild(elemento);
            });
        },
        (error) => {
            mensajeError(error);
        }
    );
}

// Generar código de vinculación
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

        const creado = await runTransaction(db, async (transaccion) => {
            const existente = await transaccion.get(referenciaCodigo);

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
        });

        if (creado) {
            codigoVinculacion.textContent = codigo;

            expiracionCodigo.textContent =
                "Este código vence en 5 minutos y solo puede utilizarse una vez.";

            contenedorCodigo.classList.remove("oculto");

            return;
        }
    }

    throw new Error("No fue posible generar un código disponible.");
}

// Acceso de padres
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

// Registro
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

// Crear familia
btnCrearFamilia.addEventListener("click", async () => {
    btnCrearFamilia.disabled = true;
    ocultarMensaje(mensajeGeneral);

    try {
        await crearFamilia();
        mostrarMensaje(mensajeGeneral, "Familia creada correctamente.");
    } catch (error) {
        mensajeError(error);
    } finally {
        btnCrearFamilia.disabled = false;
    }
});

// Generar código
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

// Cerrar sesión
btnCerrarSesion.addEventListener("click", async () => {
    try {
        await signOut(auth);
    } catch (error) {
        mensajeError(error);
    }
});

// Estado de autenticación
onAuthStateChanged(auth, async (usuario) => {
    ocultarMensaje(mensajeAcceso);
    ocultarMensaje(mensajeGeneral);

    usuarioActual = usuario;

    if (detenerDispositivos) {
        detenerDispositivos();
        detenerDispositivos = null;
    }

    if (!usuario) {
        seccionPanel.classList.add("oculto");
        seccionAcceso.classList.remove("oculto");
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
