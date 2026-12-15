package com.example.aamirror;

// Servicio que corre en el proceso "shell" gracias a Shizuku.
interface IUserService {
    // Método de destrucción exigido por Shizuku (no cambiar el número).
    void destroy() = 16777114;

    // Ejecuta un comando de shell y devuelve su salida.
    String exec(String command) = 1;

    // Enciende/apaga el panel físico sin cambiar el estado lógico de la pantalla. Devuelve "ok" o el error.
    String setPanelPower(boolean on) = 2;
}
