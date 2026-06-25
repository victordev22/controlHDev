# ControlH — Android

App Android nativa en **Kotlin + Jetpack Compose** que monitorea el encendido/apagado de PCs de empresa y envía notificaciones push cuando un equipo sigue encendido pasada la hora de salida programada.

---

## Índice

1. [Descripción general](#descripción-general)
2. [Tech stack](#tech-stack)
3. [Arquitectura](#arquitectura)
4. [Backends y endpoints](#backends-y-endpoints)
5. [Modelos de datos](#modelos-de-datos)
6. [Flujo de autenticación](#flujo-de-autenticación)
7. [Flujo de notificaciones](#flujo-de-notificaciones)
8. [Estructura de ficheros](#estructura-de-ficheros)
9. [Configuración del entorno](#configuración-del-entorno)
10. [Cómo compilar y ejecutar](#cómo-compilar-y-ejecutar)
11. [Pantallas de la app](#pantallas-de-la-app)
12. [Reglas críticas](#reglas-críticas)

---

## Descripción general

| Aspecto | Detalle |
|---|---|
| Plataforma | Android (minSdk 25 / targetSdk 35) |
| Lenguaje | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Autenticación | Keycloak (AppAuth OpenID) + email/contraseña propio |
| Notificaciones | Firebase Cloud Messaging → Novu (self-hosted) |
| Almacenamiento seguro | EncryptedSharedPreferences (AES-256) |
| Tareas en segundo plano | WorkManager (CoroutineWorker) |

---

## Tech stack

```
Kotlin 1.9 / JVM 11
Jetpack Compose BOM
Material 3
Navigation Compose 2.9.2
Retrofit 2.11.0 + OkHttp 4.12.0 + Gson
WorkManager 2.9.0
Firebase BOM 33.1.0 (messaging + analytics)
AppAuth 0.11.1 (Keycloak / OpenID Connect)
EncryptedSharedPreferences (security-crypto)
```

---

## Arquitectura

```
MVVM + repositorio

LoginActivity  (Keycloak AppAuth)
    └── MainActivity
            └── AppNavigation (NavHost)
                    ├── SplashScreen      → comprueba isAuthenticated
                    ├── AuthScreen        → login email/pwd + botón Keycloak
                    ├── HomeScreen        → usuario normal | panel admin
                    ├── ListScreen        → listado de sesiones (Horas)
                    ├── ListUser          → gestión de usuarios (solo admin)
                    ├── IncidenciaScreen  → gestión de incidencias (solo admin)
                    └── DetailScreen/{id} → detalle de una sesión
```

### Capas

```
View  ──────────►  ViewModel  ──────────►  Repository
(Compose)          (StateFlow)             (Retrofit / WorkManager)
```

| Clase | Responsabilidad |
|---|---|
| `AuthViewModel` | Login, signup, fetchCurrentUser, logout |
| `HomeViewModel` | Carga Horas, estadísticas semanales/mensuales |
| `ControlViewModel` | Estado encendido/apagado del PC, togglePower (SSH) |
| `ProfileViewModel` | Perfil del usuario autenticado |
| `TokenManager` | EncryptedSharedPreferences: JWT, AuthState Keycloak, of_control, nickname |
| `RetrofitClient` | Dos instancias Retrofit (auth + control) con interceptor JWT |
| `NovuManager` | Retrofit propio para Novu, sin interceptor JWT |
| `NotificationWorker` | CoroutineWorker: refresca token → consulta of_control → revisa Horas → envía Novu |

---

## Backends y endpoints

### Servidores

| Nombre | Base URL | Cliente Retrofit |
|---|---|---|
| Auth | `https://auth.meta4bim.com/` | `RetrofitClient.instanceA` |
| Control | `https://control.meta4bim.com/` | `RetrofitClient.instance` |
| Novu | `http://4.245.229.134:3000/v1/` | `NovuManager` (instancia propia) |
| SSH | `http://4.245.225.143:8087/` | `RetrofitClient.instanceA` |
| Keycloak | `https://keycloak.meta4bim.com/auth/realms/bim6d/...` | AppAuth |

### Endpoints principales

| Método | Ruta | Descripción |
|---|---|---|
| `POST` | `/auth/signin` | Login con email + contraseña |
| `POST` | `/auth/signup` | Registro de nuevo usuario |
| `GET` | `/auth/me` | Perfil del usuario autenticado (**nunca devuelve `of_control`**) |
| `GET` | `/auth/admin/user/{email}` | Perfil completo con `on_control` y `of_control` |
| `GET` | `/auth/admin/users` | Lista de todos los usuarios (solo admin) |
| `PATCH` | `/auth/admin/user/{email}` | Actualizar datos de usuario |
| `DELETE` | `/auth/admin/user/{email}` | Eliminar usuario |
| `POST` | `/auth/admin/user/{email}/role/{roleName}` | Asignar rol |
| `GET` | `/control/listhoras` | Sesiones de PC (registros Horas) |
| `GET` | `/control/find/{id}` | Detalle de una sesión |
| `GET` | `/api/incidencias` | Listado de incidencias |
| `POST` | `/api/incidencias` | Crear incidencia |
| `PUT` | `/api/incidencias/{id}` | Actualizar incidencia |
| `DELETE` | `/api/incidencias/{id}` | Eliminar incidencia |
| `PUT` | `/v1/subscribers/{id}/credentials` | Registrar token FCM en Novu |
| `POST` | `/v1/events/trigger` | Disparar notificación Novu |
| `GET` | `/api/ssh/execute?command=...` | Ejecutar comando SSH remoto |

---

## Modelos de datos

```kotlin
// Sesión de PC — hora_apagado == null → PC sigue encendida
data class Horas(
    val id: Int,
    val user: String,            // nickname del usuario, NO el email
    val hora_encendido: Date?,
    val hora_apagado: Date?,
    val minutosInactivo: Int?,
    val listaApps: String?
)

// Perfil completo — obtenido de /auth/admin/user/{email}
data class UserFull(
    val id: Int,
    val nickname: String?,
    val email: String?,
    val on_control: String?,     // hora de entrada, ej. "09:00:00"
    val of_control: String?,     // hora de salida,  ej. "18:00:00"
    val roles: List<Role>,
    val role: String?,
    // campos extra de configuración PC:
    val version_windows: String?, val cpu: String?, val memoria_ram: String?,
    val direccion_ip: String?,   val mac: String?,  val procesador: String?,
    // ... (ver UserFull.kt para el listado completo)
)

// Respuesta de /auth/me — of_control SIEMPRE es null aquí
data class UserMe(
    val token: String?,
    val email: String?,
    val nickname: String?,
    val roles: List<String>?,
    val of_control: String? = null
)

// Incidencia de soporte
data class Incidencia(
    val id: Int,
    val pc: PcRef,               // objeto completo con nickname, email, etc.
    val gestor_incidencia: String,
    val incidencia: String,
    val fecha: Date?,
    val estado: String?          // "ABIERTA" | "EN_PROCESO" | "CERRADA"
)
```

---

## Flujo de autenticación

```
┌─────────────────────────────────────────────────────┐
│                   INICIO DE SESIÓN                  │
└─────────────────────────────────────────────────────┘
         │
         ▼
   ¿Tiene token guardado?
         │
   SÍ ──►│──► parseTokenAndPopulateUser(token)
         │         └── extrae nickname + roles del JWT
         │
   NO ──►│──► AuthScreen
              ├── Email/contraseña ──► POST /auth/signin
              │       └── guarda JWT en TokenManager
              └── Keycloak ──► AppAuth (OpenID Connect)
                      └── guarda AuthState en TokenManager

         ▼
   fetchCurrentUser()
         ├── GET /auth/me  →  obtiene nickname, email, roles
         │       └── of_control = null aquí (siempre)
         ├── GET /auth/admin/user/{email}  →  obtiene of_control real
         │       └── guarda en TokenManager.saveOfControl()
         └── Firebase.getToken()  →  vincularDispositivo(email, fcmToken)
                 └── PUT /v1/subscribers/{email}/credentials
```

---

## Flujo de notificaciones

```
┌──────────────────────────────────────────────────────┐
│              NOTIFICATIONWORKER (WorkManager)        │
└──────────────────────────────────────────────────────┘

  MainActivity.setupWorkManager()
         │
         ▼
  NotificationWorker.doWork()
  ┌────────────────────────────────────────────────┐
  │  1. ¿Hay token? → NO → return success          │
  │                                                 │
  │  2. refreshTokenIfNeeded()                      │
  │     └── AppAuth.performActionWithFreshTokens()  │
  │                                                 │
  │  3. GET /auth/me                                │
  │     └── si falta of_control:                    │
  │         GET /auth/admin/user/{email}            │
  │                                                 │
  │  4. LocalTime.now() >= of_control?              │
  │     └── SÍ → GET /control/listhoras            │
  │              └── Horas.user == nickname         │
  │                  && hora_apagado == null?       │
  │                  └── SÍ → isPcStillOn = true    │
  │                                                 │
  │  5. isPcStillOn && email != ""?                 │
  │     └── SÍ → POST /v1/events/trigger           │
  │              (workflow: horas-notification)     │
  │                                                 │
  │  6. reprogramarSiguienteEjecucion()             │
  │     ├── isPcStillOn → +15 min                   │
  │     └── PC apagada → mañana a of_control        │
  └────────────────────────────────────────────────┘
```

---

## Estructura de ficheros

```
app/src/main/java/com/example/controlh/
│
├── MainActivity.kt              ← setupWorkManager(), NavHost
├── LoginActivity.kt             ← Keycloak AppAuth
├── MyApp.kt                     ← Application, init TokenManager
│
├── data/
│   ├── User.kt                  ← User, Role
│   ├── UserMe.kt                ← Respuesta /auth/me
│   ├── UserFull.kt              ← Perfil completo con of_control
│   ├── Horas.kt                 ← Sesión de PC
│   ├── Incidencia.kt            ← Incidencia + PcRef + requests
│   ├── JwtResponse.kt           ← Token de login
│   ├── LoginRequest.kt
│   ├── SignupRequest.kt
│   └── ...
│
├── service/
│   ├── AuthService.kt           ← Interfaz Retrofit /auth/*
│   ├── ControlService.kt        ← Interfaz Retrofit /control/*
│   ├── IncidenciaService.kt     ← Interfaz Retrofit /api/incidencias
│   ├── ApiService.kt            ← Interfaz SSH
│   ├── NovuApiService.kt        ← Interfaz Novu
│   └── MyFirebaseMessagingService.kt  ← onNewToken → re-bind Novu
│
├── navigation/
│   ├── AppNavigation.kt         ← NavHost con todas las rutas
│   └── AppScreens.kt            ← Enum de rutas
│
├── view/
│   ├── SplashScreen.kt
│   ├── AuthScreen.kt            ← Login / Registro
│   ├── HomeScreen.kt            ← Home usuario + panel admin
│   ├── List.kt                  ← Listado Horas con filtros
│   ├── ListUser.kt              ← Gestión usuarios (admin)
│   ├── IncidenciaScreen.kt      ← Gestión incidencias (admin)
│   ├── DetailScreen.kt          ← Detalle de sesión
│   ├── PowerOnOf.kt             ← Botón circular encendido/apagado
│   ├── GraficaUso.kt            ← Gráfica de uso semanal
│   ├── EditUserDialog.kt        ← Diálogo edición usuario
│   ├── EditUserSettingsDialog.kt← Diálogo config PC
│   └── UserStatsDialog.kt       ← Estadísticas por usuario
│
├── AuthViewModel.kt
├── HomeViewModel.kt
├── ControlViewModel.kt
├── ProfileViewModel.kt
├── TokenManager.kt              ← EncryptedSharedPreferences
├── RetrofitClient.kt            ← Instancias Retrofit + interceptor JWT
├── NovuManager.kt               ← Cliente Retrofit Novu
├── NotificationWorker.kt        ← WorkManager CoroutineWorker
├── AuthInterceptor.kt           ← OkHttp interceptor (añade Bearer token)
├── ControlRepository.kt         ← Capa repositorio para Horas
├── HorasUiState.kt              ← Sealed class (Initial/Loading/Success/Error)
└── Constants.kt                 ← URLs base

app/src/main/
├── AndroidManifest.xml
├── google-services.json         ← Firebase config (NO subir a git)
└── res/
    ├── drawable/logo.jpg
    └── values/strings.xml
```

---

## Configuración del entorno

### 1. Clonar e importar

```bash
git clone <repo-url>
# Abrir con Android Studio (Electric Eel o superior)
```

### 2. Crear `local.properties`

En la raíz del proyecto (junto a `settings.gradle.kts`):

```properties
sdk.dir=C:\Users\<tu-usuario>\AppData\Local\Android\Sdk
NOVU_API_KEY=ApiKey a9470a49ff639faee7192102182ba376
```

> **Nunca subas este archivo a git** — contiene la clave Novu.

### 3. Firebase

- Coloca tu `google-services.json` en `app/`
- Si no tienes uno, descárgalo desde [Firebase Console](https://console.firebase.google.com) para el package `com.example.controlh`

### 4. Gradle sync

Android Studio detectará automáticamente las dependencias y hará sync.

---

## Cómo compilar y ejecutar

```bash
# Desde la raíz del proyecto

# Debug en dispositivo/emulador
./gradlew installDebug

# Generar APK debug
./gradlew assembleDebug
# → app/build/outputs/apk/debug/app-debug.apk

# Generar APK release
./gradlew assembleRelease
```

O desde Android Studio: **Run → Run 'app'** (Shift+F10).

---

## Pantallas de la app

| Pantalla | Ruta | Acceso |
|---|---|---|
| Splash | `splash` | Todos |
| Auth (login/registro) | `auth` | No autenticados |
| Home usuario | `home` | Usuarios normales |
| Home admin (panel) | `home` | ROLE_ADMIN |
| Listado de Horas | `list` | Todos autenticados |
| Gestión de Usuarios | `list_u` | ROLE_ADMIN |
| Gestión de Incidencias | `incidencias` | ROLE_ADMIN |
| Detalle de sesión | `detail/{id}` | Todos autenticados |

### HomeScreen — lógica de bifurcación

```
currentUser.role == "ROLE_ADMIN"  ─── SÍ ──► AdminBodyContent
                                   └── NO ──► HomeBodyContent
```

---

## Reglas críticas

> Leer antes de modificar cualquier fichero de red o autenticación.

1. **`/auth/me` nunca devuelve `of_control`** — siempre llamar a `/auth/admin/user/{email}` para obtenerlo.
2. **`Horas.user` es el `nickname`** (ej. `bim6d.21`), no el email.
3. **`NovuManager` tiene su propio Retrofit** — no usa el interceptor JWT. La cabecera es `Authorization: ApiKey <clave>`.
4. **`reprogramarSiguienteEjecucion` debe llamarse siempre** al final de `NotificationWorker.doWork()`, nunca dentro de un try/catch que pueda silenciarlo.
5. **WorkManager unique work name** es `"DailyCheck"` — `KEEP` en primer enqueue, `REPLACE` en auto-reprogramación.
6. **`NOVU_API_KEY`** se lee de `local.properties` → `BuildConfig.NOVU_API_KEY`. No hardcodear nunca en el código fuente.
