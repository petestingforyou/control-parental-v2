
import { initializeApp } from "https://www.gstatic.com/firebasejs/12.6.0/firebase-app.js";

import {
    getAuth,
    setPersistence,
    browserLocalPersistence
} from "https://www.gstatic.com/firebasejs/12.6.0/firebase-auth.js";

import {
    getFirestore
} from "https://www.gstatic.com/firebasejs/12.6.0/firebase-firestore.js";

const firebaseConfig = {
    apiKey: "AIzaSyBZZAMG9AFYZrA5rrI27xY-IhTvJhjeKl0",
    authDomain: "control-parental-v2.firebaseapp.com",
    projectId: "control-parental-v2",
    storageBucket: "control-parental-v2.firebasestorage.app",
    messagingSenderId: "811029913096",
    appId: "1:811029913096:web:128f65c6a47991c9e67bbd"
};

const app = initializeApp(firebaseConfig);

const auth = getAuth(app);
const db = getFirestore(app);

await setPersistence(auth, browserLocalPersistence);

export { app, auth, db };
