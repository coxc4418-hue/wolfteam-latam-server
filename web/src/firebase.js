import { initializeApp } from "firebase/app";
import { getAnalytics, isSupported } from "firebase/analytics";

const firebaseConfig = {
  apiKey: "AIzaSyA4bwUpytxkUmVlu3RrHGMs82d3jp6W96s",
  authDomain: "wolfteam-latam.firebaseapp.com",
  projectId: "wolfteam-latam",
  storageBucket: "wolfteam-latam.firebasestorage.app",
  messagingSenderId: "989275425935",
  appId: "1:989275425935:web:9de13826d97722104cf4fa",
  measurementId: "G-GZ4MW9PGKQ"
};

// Initialize Firebase
export const app = initializeApp(firebaseConfig);

// Initialize Analytics if supported in the current environment
export let analytics = null;
if (typeof window !== "undefined") {
  isSupported().then((supported) => {
    if (supported) {
      analytics = getAnalytics(app);
    }
  });
}

export default app;
