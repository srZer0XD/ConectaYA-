# ConectaYa! con Spring Boot

React y Vite muestran la interfaz. El navegador consume la API de **Spring Boot 3.5.8**, escrita en **Java 21**. La API consulta **PostgreSQL** mediante Spring JDBC. Vite reenvía las peticiones de `/api` al puerto 3000 en desarrollo.

## Iniciar en Windows con VS Code

### 1. Preparar las herramientas y la base

- Instala **JDK 21** y comprueba que `java -version` y `javac -version` muestran la versión 21. Si acabas de instalarlo, vuelve a abrir VS Code. Si tienes varias versiones de Java, configura `JAVA_HOME` para que apunte al JDK 21.
- Usa **Node.js 22** para el frontend y comprueba `node -v`. Si ya tienes fnm, puedes ejecutar `fnm env --shell powershell | Out-String | Invoke-Expression`, `fnm install 22` y `fnm use 22` en la terminal.
- En pgAdmin, abre **Databases → Create → Database**, crea **conectaya_spring** y deja PostgreSQL encendido. Usa el nombre en minúsculas. El usuario configurado para el primer arranque debe poder crear tablas y las extensiones `pgcrypto` y `btree_gist`. La configuración de ejemplo usa `postgres`.

### 2. Levantar Spring Boot

Abre en VS Code la carpeta principal descomprimida. En la primera terminal PowerShell ejecuta:

```powershell
cd backend
Copy-Item config.local.example.properties config.local.properties
([guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N'))
code config.local.properties
```

Escribe en `DB_PASSWORD` la contraseña de tu usuario PostgreSQL. Copia la clave que imprimió PowerShell y pégala después de `JWT_SECRET=`. Guarda el archivo. En esa misma terminal ejecuta:

```powershell
.\mvnw.cmd spring-boot:run
```

Maven Wrapper descarga Maven y las dependencias la primera vez. Al iniciar, Spring Boot prepara el esquema en la base nueva y carga los datos de demostración. Deja la terminal abierta. Si el puerto 3000 ya está ocupado, detén la instancia anterior que todavía lo usa.

### 3. Levantar React

Abre una segunda terminal desde la carpeta principal del proyecto.

```powershell
cd frontend
npm.cmd install
npm.cmd run dev
```

Abre **http://localhost:5173** o la dirección que indique Vite. Si usas fnm y esta terminal aún no reconoce Node, activa Node 22 aquí también. Los comandos `npm.cmd` funcionan en PowerShell cuando está bloqueado `npm.ps1`.

| Cuenta de demostración | Correo | Contraseña |
| --- | --- | --- |
| Cliente | cliente@conectaya.com | Cliente123 |
| Profesional | angelo@conectaya.com | Pro12345 |
| Administrador | admin@conectaya.com | Admin123 |

Después del primer arranque, puedes cambiar `DB_INIT` y `DB_DEMO` a `false`. Para volver a abrir la página al día siguiente, enciende PostgreSQL y ejecuta de nuevo `.\mvnw.cmd spring-boot:run` desde `backend` y `npm.cmd run dev` desde `frontend`. La base y las dependencias se conservan.

## Demostración con un solo servidor

Desde `frontend`, ejecuta `npm.cmd run build`. Después, desde `backend`, puedes usar `.\mvnw.cmd package` y `java -jar target/conectaya-1.0.0.jar`. Abre **http://localhost:3000**. El JAR se ejecuta desde `backend` y sirve el frontend compilado en `../frontend/dist`. Conserva también la carpeta `sql` si inicializas bases con esta aplicación.

## Qué cambió en la arquitectura

| Parte | Implementación |
| --- | --- |
| Vista | React mantiene las vistas, componentes, imágenes y el logo de la versión anterior. |
| Controlador | Spring MVC recibe las mismas operaciones de `/api` mediante clases `@RestController`. |
| Modelo y persistencia | `Consultas` y `BaseDatos` acceden a PostgreSQL con Spring JDBC y parámetros enlazados. Las operaciones que cambian varios registros usan transacciones. |
| Autenticación y autorización | `Sesiones` valida JWT y consulta el estado actual de la cuenta. `@Acceso` indica los roles permitidos. Los controladores y el servicio de archivos comprueban la pertenencia de los recursos. BCrypt protege las contraseñas. |

El esquema SQL conserva las reglas de reservas y calificaciones. Los documentos se guardan en `backend/uploads` y se descargan desde una ruta protegida. La recuperación de contraseña por enlace está disponible para la demostración local con `RECUPERACION_DEMO=true`. El envío real por correo queda pendiente. Activa esta opción y las cuentas de prueba únicamente en la demostración local.

Para usar una base anterior, haz un respaldo, configura `DB_URL` con su nombre exacto, usa `DB_INIT=true` para aplicar los complementos y deja `DB_DEMO=false`. Copia los archivos de la carpeta de subidas de esa instalación si quieres conservar sus descargas. Inicia sesión de nuevo al cambiar de backend.

Este README actualiza las referencias al backend y al arranque del informe técnico anterior. La ejecución descrita es local. Publicar la aplicación requiere configurar alojamiento, HTTPS y secretos propios.
