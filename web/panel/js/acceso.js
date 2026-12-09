import { auth } from "./firebase.js";

import {
    createUserWithEmailAndPassword,
    signInWithEmailAndPassword,
    onAuthStateChanged,
    signOut
} from "https://www.gstatic.com/firebasejs/12.6.0/firebase-auth.js";

const formulario = document.getElementById("formularioAcceso");
const correo = document.getElementById("correo");
const contrasena = document.getElementById("contrasena");
const mensaje = document.getElementById("mensaje");
const btnRegistro = document.getElementById("btnRegistro");
const btnAcceder = document.getElementById("btnAcceder");

function mostrarMensaje(texto, error = false) {
    mensaje.textContent = texto;
    mensaje.style.color = error ? "#b91c1c" : "#15803d";
}

// INICIAR SESION

formulario.addEventListener("submit", async (evento) => {

    evento.preventDefault();

    const email = correo.value.trim();
    const password = contrasena.value;

    try {

        btnAcceder.disabled = true;
        mostrarMensaje("Iniciando sesión...");

        await signInWithEmailAndPassword(
            auth,
            email,
            password
        );

    } catch (error) {

        console.error(error);

        mostrarMensaje(
            obtenerMensajeError(error.code),
            true
        );

    } finally {

        btnAcceder.disabled = false;
    }
});

// REGISTRAR CUENTA DE PADRE

btnRegistro.addEventListener("click", async () => {

    const email = correo.value.trim();
    const password = contrasena.value;

    if (!email || !password) {

        mostrarMensaje(
            "Escribe tu correo y contraseña para registrarte.",
            true
        );

        return;
    }

    try {

        btnRegistro.disabled = true;
        mostrarMensaje("Creando cuenta...");

        await createUserWithEmailAndPassword(
            auth,
            email,
            password
        );

    } catch (error) {

        console.error(error);

        mostrarMensaje(
            obtenerMensajeError(error.code),
            true
        );

    } finally {

        btnRegistro.disabled = false;
    }
});

// DETECTAR SESION

onAuthStateChanged(auth, (usuario) => {

    if (usuario) {

        mostrarMensaje(
            "Sesión iniciada correctamente: " + usuario.email
        );

        // El siguiente paso será mostrar el panel principal.

    } else {

        mostrarMensaje("No hay una sesión iniciada.");
    }
});

// MENSAJES DE ERROR

function obtenerMensajeError(codigo) {

    const errores = {

        "auth/email-already-in-use":
            "Este correo ya tiene una cuenta.",

        "auth/invalid-email":
            "El correo electrónico no es válido.",

        "auth/weak-password":
            "La contraseña debe tener al menos 6 caracteres.",

        "auth/invalid-credential":
            "Correo o contraseña incorrectos.",

        "auth/too-many-requests":
            "Demasiados intentos. Inténtalo más tarde.",

        "auth/network-request-failed":
            "No se pudo conectar con Firebase."

    };

    return errores[codigo] || "Error: " + codigo;
}
