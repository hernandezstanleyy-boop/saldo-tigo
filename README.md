# Saldo Tigo — widget de megas para Android

Widget para la pantalla de inicio que muestra cuántos megas te quedan de tu plan Tigo El Salvador.

- **Consulta a Tigo** marcando el código de saldo (`*725#`, `*611#`, `*123#` o el que tú pongas) sin abrir el marcador, y lee la respuesta.
- **Va bajando solo**: entre consultas resta los megas que gasta tu teléfono, con el contador de datos de Android. No consume megas ni saldo.
- **Si el código no trae megas**, los escribes a mano (los ves en Mi Tigo) y el contador sigue desde ahí.
- La barra muestra cuánto queda del paquete, y el número se pone naranja cuando te quedan menos de 200 MB.

## Cómo sacar el APK

1. Sube todos los archivos de esta carpeta a un repositorio de GitHub (incluida la carpeta `.github`).
2. GitHub Actions compila la app sola. Tarda unos 3 a 5 minutos.
3. El archivo `SaldoTigo.apk` aparece en **Releases**, a la derecha de la página del repositorio.

## Cómo instalar y usar

1. Descarga `SaldoTigo.apk` en tu teléfono y ábrelo. Si Android te pregunta, permite "Instalar apps desconocidas". Si Play Protect avisa, toca "Instalar de todas formas".
2. Abre **Saldo Tigo**:
   - **Activar contador**: busca Saldo Tigo en la lista y activa el permiso.
   - **Permitir consultar**: acepta el permiso de llamadas. Sirve para marcar el código de Tigo.
   - **Consultar ahora**: prueba los códigos. Si la respuesta trae tus megas, listo.
   - Si ningún código trae megas, escríbelos a mano en el paso 3.
3. Toca **Poner widget en la pantalla**.

En el widget, la flechita vuelve a consultar a Tigo, pero solo si el código ya funcionó antes. Si no, solo recalcula con el contador. Al tocar el resto del widget se abre la app.

## Detalles

- Android 8.0 o más nuevo.
- La app solo consulta a Tigo cuando tú lo pides, porque muchas consultas al día podrían tener costo.
- El widget se actualiza solo cada 30 minutos usando el contador del teléfono.
- Cada compilación publica un APK nuevo. Se instala encima del anterior sin perder tus datos.

## Código

`app/src/main/java/sv/saldotigo/`

| Archivo | Qué hace |
|---|---|
| `SaldoWidget.java` | Dibuja el widget |
| `RefrescarReceiver.java` | Botón de actualizar del widget |
| `ConsultaUssd.java` | Marca el código de Tigo y recibe la respuesta |
| `SaldoParser.java` | Saca los megas y la fecha de vencimiento del texto de Tigo |
| `UsoDatos.java` | Lee el contador de datos móviles del teléfono |
| `SaldoStore.java` | Guarda el saldo y calcula lo que queda |
| `MainActivity.java` | Pantalla de la app |
