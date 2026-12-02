# Saldo Tigo — widget de megas para Android

Widget para la pantalla de inicio que muestra cuántos megas te quedan de tu plan Tigo El Salvador.

- **Lee Mi Tigo web**: la app abre `mi.tigo.com.sv` adentro, tú inicias sesión con tu número y la app lee los paquetes que ahí se ven (por ejemplo "4.21 GB disponibles de 4.5 GB, vence en 1 día 16 horas"). La clave y el código por SMS los escribes tú en la página de Tigo; la app nunca los ve.
- **Tú eliges qué paquetes suman**: los de redes o WhatsApp no vienen marcados, porque solo sirven para esas apps.
- **Va bajando solo**: entre lecturas resta los megas que gasta tu teléfono, con el contador de datos de Android.
- **Otras opciones**: consultar con un código de Tigo (solo si responde con tus megas directamente) o escribirlos a mano.
- La barra muestra cuánto queda, y el número se pone naranja cuando quedan menos de 200 MB.

## Cómo sacar el APK

1. Sube los archivos a un repositorio de GitHub (incluida la carpeta `.github`).
2. GitHub Actions compila la app sola. Tarda unos 3 a 5 minutos.
3. El archivo `SaldoTigo.apk` aparece en **Releases**.

## Cómo instalar y usar

1. Descarga `SaldoTigo.apk` en tu teléfono y ábrelo. Permite "Instalar apps desconocidas" y, si Play Protect avisa, toca "Instalar de todas formas".
2. Abre **Saldo Tigo**:
   - **Activar contador**: si dice "Controlado por ajustes restringidos", ve a la información de la app, toca ⋮ y elige "Permitir ajustes restringidos"; luego activa el permiso.
   - **Abrir Mi Tigo**: inicia sesión, abre la pantalla donde ves tus paquetes y toca **Leer mis megas**.
   - En **Qué paquetes cuentan**, marca los que quieres sumar.
3. Toca **Poner widget en la pantalla**.

La flechita del widget abre Mi Tigo unos segundos, lee tus megas y se cierra sola. Si la sesión de Tigo venció, te pide iniciar sesión otra vez.

## Notas

- Android 8.0 o más nuevo.
- Cargar Mi Tigo gasta algunos megas.
- Entre lecturas el número es un estimado: el contador del teléfono no sabe de cuál paquete sale cada consumo.
- La copia de seguridad de Android está apagada para que tu sesión de Mi Tigo no se respalde en la nube.

## Código

`app/src/main/java/sv/saldotigo/`

| Archivo | Qué hace |
|---|---|
| `SaldoWidget.java` | Dibuja el widget |
| `TigoWebActivity.java` | Abre Mi Tigo web y lee el texto de la página |
| `PaquetesParser.java` | Saca cada paquete (nombre, megas, vencimiento) del texto de Mi Tigo |
| `JsText.java` | Convierte la respuesta de la página en texto normal |
| `SaldoStore.java` | Guarda paquetes y saldo, y calcula lo que queda |
| `UsoDatos.java` | Lee el contador de datos móviles del teléfono |
| `ConsultaUssd.java` | Marca un código de Tigo y recibe la respuesta |
| `SaldoParser.java` | Saca los megas del texto de una respuesta por código |
| `RefrescarReceiver.java` | Botón de actualizar cuando no hay Mi Tigo conectado |
| `MainActivity.java` | Pantalla de la app |
