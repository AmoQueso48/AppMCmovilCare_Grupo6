# MCmovil Care — Evaluación transversal

**Desarrollo de Aplicaciones Móviles (DSY1105) · Duoc UC, sede Alameda · Grupo 6**

MCmovil Care es una aplicación Android que desarrollamos durante el semestre a partir del caso de MCmovil SpA, empresa dedicada al soporte, reparación y mantenimiento de equipos tecnológicos. Su objetivo es facilitar el seguimiento de los equipos, órdenes de trabajo y solicitudes de atención, tanto para los clientes como para los trabajadores del taller.

En esta evaluación transversal mantuvimos el caso y la arquitectura de la tercera parcial, aplicamos las correcciones del docente e incorporamos cuatro roles con permisos diferenciados, edición de perfil, recuperación de contraseña, microservicios con persistencia en SQLite mediante Sequelize y nuevas pruebas unitarias. Trabajamos con datos ficticios en un entorno académico, sin conexión al sistema productivo de la empresa.

## Integrantes y gestión del proyecto

- Lucas Sepúlveda
- Valentín Salfate
- GitHub: https://github.com/AmoQueso48/AppMCmovilCare_Grupo6
- Trello: https://trello.com/b/DbPyzi25/appmcmovilcaregrupo6

## Funcionalidades y roles

| Rol | Funcionalidades principales |
| --- | --- |
| Cliente | Consultar equipos propios, órdenes, garantías e historial; crear, editar, cancelar y eliminar solicitudes según su estado; aprobar o rechazar cotizaciones; buscar guías iFixit. |
| Técnico | Consultar equipos, órdenes y solicitudes del taller; crear órdenes, registrar diagnósticos, elaborar cotizaciones, actualizar reparaciones y atender solicitudes. |
| Recepcionista | Consultar clientes, registrar equipos, crear órdenes de trabajo y revisar solicitudes recibidas. |
| Administrador | Consultar usuarios y roles, registrar equipos, gestionar órdenes, cotizaciones y solicitudes conforme a las reglas del servidor. |

Todos los roles pueden iniciar y cerrar sesión, consultar y modificar su propio perfil y utilizar la recuperación de contraseña. Conservamos la personalización local del perfil mediante cámara y galería y las notificaciones locales del proyecto anterior.

El registro público crea cuentas de cliente. Los perfiles de trabajadores se encuentran preparados en los datos de demostración. El rol determina las acciones visibles en Android, pero el servidor valida los permisos y la propiedad de los recursos antes de ejecutar operaciones protegidas.

## Arquitectura y tecnologías

Utilizamos Kotlin, Jetpack Compose, Material 3, MVVM, ViewModel, StateFlow, Navigation Compose, DataStore Preferences, Retrofit, OkHttp, Gson y corrutinas. El backend está desarrollado con Node.js, Express, Sequelize 6 y SQLite mediante el paquete `sqlite3` 5. Las pruebas utilizan Kotest, JUnit, MockK, Coroutines Test y las herramientas de testing de Compose.

```text
Android (Jetpack Compose)
    -> ViewModel / StateFlow
    -> Repository
       -> DataStore (sesión y preferencias locales)
       -> Retrofit / OkHttp
          -> API Gateway :3000
             -> Usuarios :3001 -> usuarios.sqlite
             -> Taller :3002   -> taller.sqlite
                              -> API externa iFixit
```

El microservicio de taller consulta al de usuarios para validar la sesión y los permisos. El Gateway concentra el acceso HTTP de la aplicación y reenvía las peticiones al servicio correspondiente.

### Organización de Android

```text
app/src/main/java/com/example/mcmovilcare/
├── model/          Modelos, estados y permisos
├── data/           Persistencia local y mappers
│   └── remote/     Servicios Retrofit y DTO
├── repository/     Acceso a datos y peticiones REST
├── viewmodels/     Validaciones, lógica y estados de interfaz
├── navigation/     Rutas y eventos de navegación
├── screens/        Pantallas y componentes Compose
├── ui/theme/       Tema y estilos
└── utils/          Utilidades de la aplicación
```

Los ViewModels validan los formularios y coordinan las operaciones mediante los repositorios. La interfaz observa los estados y actualiza los componentes correspondientes. `Permisos.kt` organiza las acciones por rol; `TallerRepository` y `TallerViewModel` gestionan las operaciones del personal.

### Organización del backend

Los archivos necesarios son:
```text
mcmovilcare-api-/
├── package.json
├── package-lock.json
├── server.js
├── gateway.js
├── migrar-sequelize.js
├── comprobar-sqlite.js
├── servicios/
│   ├── usuarios.js
│   ├── taller.js
│   ├── modelos.js
│   ├── almacenamiento.js
│   └── claves.js
└── data/
    └── db.ejemplo.json
```

Las bases `usuarios.sqlite` y `taller.sqlite` se generan en `data/`. La primera contiene usuarios, sesiones y recuperaciones (esta última tabla se crea al iniciar usuarios). La segunda contiene equipos, órdenes, mantenciones y solicitudes. Los JSON anteriores se conservan como respaldo de migración, no como almacenamiento activo.

DataStore mantiene los datos de sesión, token y rol, y las preferencias locales. Las fotografías de perfil se conservan localmente. Las modificaciones de perfil, solicitudes, órdenes y cotizaciones se realizan en el servidor y persisten en SQLite. Las contraseñas se almacenan mediante hash en el backend.

## Requisitos para ejecutar el proyecto

- Android Studio compatible con el proyecto y su versión de Android Gradle Plugin (9.4.1 en nuestra configuración), SDK 37 instalado y el JDK que solicita Gradle.
- Dispositivo Android API 24 o superior, o emulador compatible.
- Node.js y npm (probamos el backend con Node.js 24.21.0 en Windows).
- Backend actualizado con sus dependencias declaradas y archivo de bloqueo. No es necesario instalar SQLite como programa independiente.
- PowerShell para los comandos de esta guía; Postman es opcional para comprobar la API.
- Conexión a Internet y una API Key válida de iFixit para consultar guías externas.

## 1. Preparar el backend (Windows)

Abrir una terminal PowerShell dentro de la carpeta del backend, no dentro de la carpeta Android. Si se está utilizando CMD, ejecutar `powershell` primero.

```powershell
node -v
npm.cmd -v
npm.cmd ci
```

Si las dependencias de Sequelize y SQLite todavía no están declaradas en una copia anterior del backend, actualizarla a la versión transversal y ejecutar `npm.cmd install sequelize@6 sqlite3@5` para generar el archivo de bloqueo correspondiente. Una copia definitiva ya debe incluir esas dependencias.

Si npm informa que bloqueó el script de instalación de `sqlite3`, autorizar solamente ese paquete y reconstruirlo:

```powershell
npm.cmd install-scripts approve sqlite3
npm.cmd rebuild sqlite3 --foreground-scripts
```

Estos dos comandos corresponden a las versiones de npm que muestran el aviso `install-scripts`; no son necesarios si SQLite ya se instaló correctamente.

Comprobar las dependencias antes de continuar:

```powershell
node -e "require('sqlite3'); require('sequelize'); console.log('Todo correcto')"
```

### Inicializar SQLite

La inicialización se realiza una sola vez. Primero comprobar si existen bases:

```powershell
Get-ChildItem .\data\*.sqlite* -ErrorAction SilentlyContinue
```

- En una instalación nueva, sin bases existentes, cargar los datos ficticios incluidos en `data/db.ejemplo.json`:

```powershell
node migrar-sequelize.js --ejemplo
```

- Si se migra una instalación anterior que ya contiene `data/usuarios.json` y `data/taller.json`, pero todavía no tiene bases SQLite, utilizar en su lugar:

```powershell
node migrar-sequelize.js
```

- Si ambas bases ya existen, no repetir la migración ni eliminarlas. Si falta una de ellas, revisar los respaldos antes de continuar.

Comprobar los registros y la integridad:

```powershell
node comprobar-sqlite.js
```

La migración no sobrescribe bases existentes ni importa los tokens de sesiones anteriores. Después de migrar hay que iniciar sesión nuevamente.

## 2. Configurar iFixit y recuperación de contraseña

La API Key externa se configura exclusivamente en el backend, no en Kotlin ni en el APK. En la misma terminal PowerShell que se utilizará para iniciar los servicios:

```powershell
$clave = Read-Host "Ingresa tu API Key de iFixit" -AsSecureString
$env:IFIXIT_API_KEY = ([System.Management.Automation.PSCredential]::new("ifixit", $clave)).GetNetworkCredential().Password
Remove-Variable clave
$env:RECUPERACION_DEMO = "1"
Test-Path Env:IFIXIT_API_KEY
$env:RECUPERACION_DEMO
```

Los dos últimos comandos deben mostrar `True` y `1`. No se debe reemplazar el nombre `IFIXIT_API_KEY` por la clave real. Las variables pertenecen a la sesión actual de PowerShell; si se cierra la terminal, deben configurarse nuevamente antes de iniciar el backend.

La recuperación es una simulación académica habilitada de forma explícita con `RECUPERACION_DEMO=1`. Al solicitar un código desde Android, este aparece en la terminal privada del servidor con la etiqueta `[RECUPERACION DEMO]`. El usuario introduce el código de seis dígitos y la nueva contraseña en la aplicación. El código tiene una vigencia de diez minutos, un máximo de cinco intentos y es de un solo uso; existe un intervalo de 60 segundos entre solicitudes. El servidor almacena el hash del código e invalida las sesiones anteriores al completar el cambio de contraseña. No se envía correo electrónico real ni se devuelve el código en la respuesta HTTP. Este mecanismo no debe utilizarse como recuperación productiva.

## 3. Iniciar los microservicios

Desde la misma terminal configurada:

```powershell
npm.cmd start
```

| Servicio | Dirección de comprobación |
| --- | --- |
| Gateway | http://localhost:3000/api/salud |
| Usuarios | http://localhost:3001/api/salud |
| Taller | http://localhost:3002/api/salud |

Mantener la terminal abierta. El Gateway debe responder con estado `ok` y ambos servicios disponibles. Para detener los procesos utilizar `Ctrl + C`.

## 4. Conectar y ejecutar Android

Abrir el proyecto en Android Studio, sincronizar Gradle y seleccionar el dispositivo de ejecución. La configuración se encuentra en `data/remote/RetrofitInstance.kt`.

### Dispositivo físico (configuración utilizada en las pruebas)

Activar las opciones de desarrollador y depuración USB, conectar el celular y aceptar la autorización de depuración. En otra terminal PowerShell:

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb devices
& $adb reverse tcp:3000 tcp:3000
```

Si Android SDK está instalado en otra ubicación, utilizar su ruta real a `platform-tools/adb.exe` o el comando `adb` disponible en PATH. El dispositivo debe aparecer como `device`, no `unauthorized`.

Con `USAR_EMULADOR = false` y `HOST_PC = "localhost"`, la aplicación accede al puerto 3000 del computador mediante ADB Reverse. Repetir el comando cuando sea necesario después de desconectar el celular o reiniciar ADB.

### Emulador Android

Configurar `USAR_EMULADOR = true` en `RetrofitInstance.kt` y ejecutar la aplicación en el emulador estándar de Android Studio. La URL utilizada será `http://10.0.2.2:3000/`.

El servidor escucha en la interfaz local del PC; no basta con cambiar `HOST_PC` a una IP de la red para habilitar acceso desde otros dispositivos. Para esta entrega utilizamos la conexión local documentada, sin exponer los microservicios a Internet.

### Cuentas de demostración

Credenciales ficticias iniciales de los datos de ejemplo:

| Rol | Correo | Contraseña inicial |
| --- | --- | --- |
| Cliente | `cafeeee@mcmovil.com` | `cafeeee123` |
| Cliente 2| `cafe@mcmovil.com` | `cafe123456` |
| Técnico | `tecnico@mcmovil.com` | `tecnico1234` |
| Recepcionista | `recepcion@mcmovil.com` | `recepcion1234` |
| Administrador | `admin@mcmovil.com` | `admin1234` |

Si se utiliza una base previamente modificada, las contraseñas pueden haber cambiado. Estas cuentas son únicamente para demostración académica.

## API REST propia

Todas las peticiones de Android se envían al Gateway. Las rutas protegidas utilizan `Authorization: Bearer <token>`; el token se obtiene en el inicio de sesión. El servidor devuelve errores HTTP según la validación, la sesión, los permisos y el estado del recurso.

| Método | Ruta | Función |
| --- | --- | --- |
| GET | `/api/salud` | Comprobar disponibilidad |
| POST | `/api/auth/login` | Iniciar sesión |
| POST | `/api/usuarios` | Registrar cliente |
| GET | `/api/usuarios/perfil` | Consultar perfil propio |
| PUT | `/api/usuarios/perfil` | Actualizar perfil propio |
| POST | `/api/auth/recuperar` | Solicitar código de demostración |
| POST | `/api/auth/restablecer` | Restablecer contraseña |
| POST | `/api/auth/logout` | Cerrar sesión en el servidor |
| GET | `/api/usuarios` | Listar usuarios (admin) |
| GET | `/api/clientes` | Listar clientes (recepción/admin) |
| GET | `/api/equipos` | Consultar equipos visibles para el rol |
| POST | `/api/equipos` | Registrar equipo |
| GET | `/api/ordenes` | Consultar órdenes |
| POST | `/api/ordenes` | Crear orden |
| PATCH | `/api/ordenes/{id}/estado` | Actualizar estado de reparación |
| PUT | `/api/ordenes/{id}/cotizacion` | Elaborar cotización |
| PATCH | `/api/ordenes/{id}/autorizacion` | Aprobar o rechazar cotización propia |
| GET | `/api/mantenciones` | Consultar historial |
| GET | `/api/solicitudes` | Consultar solicitudes |
| POST | `/api/solicitudes` | Crear solicitud |
| PUT | `/api/solicitudes/{id}` | Editar solicitud |
| PATCH | `/api/solicitudes/{id}/estado` | Cambiar estado según rol |
| DELETE | `/api/solicitudes/{id}` | Eliminar solicitud según permisos y estado |
| GET | `/api/ifixit/suggest/{consulta}` | Buscar guías externas |

El CRUD de solicitudes permite crear, leer, actualizar y eliminar registros. Se mantienen las validaciones del formulario y las restricciones de estado para impedir modificaciones no permitidas.

### Integración con iFixit

Android utiliza `RetrofitIfixit.kt` e `IfixitService.kt` para consultar `/api/ifixit/suggest/{consulta}` mediante el Gateway y el token de sesión. El microservicio de taller realiza la petición a `https://www.ifixit.com/api/2.0/suggest/{consulta}?doctypes=guide` con la API Key configurada en el servidor. De esta forma no exponemos la clave externa en la aplicación.

Si iFixit falla mientras las demás funciones siguen operativas, comprobar la variable de entorno, la conexión a Internet del PC y la respuesta del endpoint del Gateway en Postman utilizando un token válido de MCmovil Care.

## Correcciones del parcial 3 y persistencia

Incorporamos `SavedStateHandle` en `EquiposViewModel` para conservar los identificadores del equipo y la orden seleccionada cuando Android termina el proceso. Al regresar a la aplicación se recupera la sesión y se recargan los datos desde la API. La restauración de sesión consulta el servidor para comprobar la vigencia del token; si no está disponible o el token no es válido, puede solicitar un nuevo inicio de sesión.

Comprobamos la recuperación de selección desde un dispositivo físico durante el trabajo de correcciones. Para repetirla, abrir un detalle, enviar la aplicación a segundo plano y, desde el PC, ejecutar `adb shell am kill com.example.mcmovilcare` (con la aplicación en segundo plano). Volver desde recientes y verificar la selección recuperada, manteniendo el backend operativo.

Para validar la persistencia del servidor, registramos un equipo o modificamos información desde Android, ejecutamos `node comprobar-sqlite.js`, reiniciamos los microservicios y consultamos nuevamente los registros. Los cambios se mantuvieron después del reinicio.

## Pruebas y resultados de la transversal

Desde la raíz del proyecto Android:

```powershell
.\gradlew.bat testDebugUnitTest
```

Informe de pruebas: `app/build/reports/tests/testDebugUnitTest/index.html`.

| Indicador | Resultado de la ejecución de validación |
| --- | ---: |
| Pruebas unitarias ejecutadas | 110 |
| Aprobadas | 110 |
| Fallidas | 0 |
| Omitidas | 0 |
| Tasa de éxito | 100 % |
| Cobertura conjunta de líneas de los paquetes lógicos seleccionados | 85,03 % |

La cobertura se midió de forma temporal durante la validación con JaCoCo: 1.034 líneas cubiertas de 1.216 en `viewmodels`, `repository`, `data`, `data.remote`, `model`, `navigation` y `utils`. Este resultado no equivale a la cobertura global de toda la aplicación (44,32 % de líneas y 32 % de instrucciones), ni a un mínimo del 80 % en cada clase individual. La configuración temporal de medición se retiró después de la comprobación; las pruebas se mantienen en el proyecto.

Las pruebas cubren validaciones, repositorios, ViewModels, permisos, formularios de cuenta, mappers, DataStore y manejo de errores. Utilizamos mocks para ejecutar las pruebas unitarias sin depender del servidor. Las pruebas instrumentadas se encuentran en `app/src/androidTest/` y pueden ejecutarse con un dispositivo conectado mediante `./gradlew.bat connectedDebugAndroidTest` (PowerShell: `.\gradlew.bat connectedDebugAndroidTest`). No están incluidas en las 110 pruebas unitarias reportadas.

También realizamos pruebas manuales de los cuatro roles, edición de perfil, recuperación de contraseña, búsqueda iFixit y persistencia en SQLite desde el dispositivo físico.

## Demostración sugerida

1. Iniciar los microservicios y comprobar el Gateway.
2. Iniciar sesión como recepcionista, registrar un equipo y crear su orden.
3. Iniciar sesión como técnico, diagnosticar el equipo y generar una cotización.
4. Iniciar sesión como cliente, consultar su equipo y responder la cotización.
5. Continuar la reparación como técnico y revisar los registros como administrador.
6. Comprobar edición de perfil, recuperación de contraseña y consulta de guías iFixit.
7. Reiniciar el backend y verificar los cambios persistidos con `node comprobar-sqlite.js`.
8. Mostrar el informe de pruebas unitarias.

## Generación del APK firmado

El proyecto conserva la configuración de firma release del parcial 3. Para generar la versión transversal, utilizar Android Studio (Build > Generate Signed Bundle / APK > APK), seleccionando la variante `release` y la llave correspondiente. Si ya se dispone de la configuración local de firma (`keystore.properties`), también se puede utilizar:

```powershell
.\gradlew.bat signingReport
.\gradlew.bat assembleRelease
```

Ubicaciones de archivos:
-- APK: Proyectos/app/release/MCmovilCare_Grupo6_Transversal.apk
-- Llave de firma: Proyectos/MCmovilCare.jks
-- Configuración local: Proyectos/keystore.properties

## Consideraciones de entrega
Con esta transversal completamos la evolución del proyecto original, manteniendo MVVM, la persistencia local y la comunicación REST, y ampliando sus funcionalidades para representar el flujo de atención de un taller técnico con cuatro roles diferenciados.
