# ControlH — iOS

Port nativo en **Swift + SwiftUI** del proyecto Android. Monitorea el encendido/apagado de PCs de empresa y envía notificaciones push cuando un equipo sigue encendido pasada la hora de salida programada.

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
9. [Equivalencias Android → iOS](#equivalencias-android--ios)
10. [Configuración del entorno](#configuración-del-entorno)
11. [Cómo compilar y ejecutar](#cómo-compilar-y-ejecutar)
12. [Pantallas de la app](#pantallas-de-la-app)
13. [Reglas críticas](#reglas-críticas)

---

## Descripción general

| Aspecto | Detalle |
|---|---|
| Plataforma | iOS 16+ / iPhone |
| Lenguaje | Swift 5.9 |
| UI | SwiftUI |
| Autenticación | Email/contraseña propio + Keycloak (AppAuth-iOS, opcional) |
| Notificaciones | APNs → Novu (self-hosted) |
| Almacenamiento seguro | iOS Keychain (`Security.framework`) |
| Tareas en segundo plano | `BGTaskScheduler` (`BGProcessingTask`) |

---

## Tech stack

```
Swift 5.9+
SwiftUI (iOS 16+)
URLSession + async/await  (sin dependencias externas de red)
Security.framework         (Keychain)
BackgroundTasks.framework  (BGTaskScheduler)
UserNotifications.framework
AppAuth-iOS (opcional, para login Keycloak)
```

> **Sin CocoaPods ni SPM obligatorio** — toda la capa de red usa URLSession nativo.

---

## Arquitectura

```
MVVM + servicios de red

ControlHApp (@main)
    └── SplashView
            ├── AuthView          → login / registro
            └── MainTabView       → TabView con tabs dinámicos por rol
                    ├── HomeView              → HomeViewModel + ControlViewModel
                    │     ├── AdminHomeView   → panel admin (ROLE_ADMIN)
                    │     └── UserHomeView    → panel usuario normal
                    ├── ListHorasView         → sesiones con filtros
                    ├── DetailView            → detalle de sesión
                    ├── ListUserView          → gestión usuarios (admin)
                    └── IncidenciaView        → gestión incidencias (admin)
```

### Capas

```
View (SwiftUI)  ──►  ViewModel (@Published)  ──►  Service (URLSession async/await)
```

| Clase | Responsabilidad |
|---|---|
| `AuthViewModel` | Login, signup, fetchCurrentUser, logout, parseo JWT |
| `HomeViewModel` | Carga Horas, estadísticas semanales/mensuales |
| `ControlViewModel` | Estado encendido/apagado, togglePower (SSH) |
| `TokenManager` | Keychain: JWT, of_control, nickname, novu_email |
| `APIClient` | URLSession base con auth header, métodos GET/POST/PATCH/PUT/DELETE |
| `AuthService` | Llamadas a todos los endpoints `/auth/*` |
| `ControlService` | Llamadas a `/control/listhoras` y `/control/find/{id}` |
| `IncidenciaService` | CRUD `/api/incidencias` |
| `NovuService` | Bind APNs token + trigger notificación Novu |
| `NotificationManager` | BGTaskScheduler: refresca datos → revisa PC → envía Novu |

---

## Backends y endpoints

### Servidores

| Nombre | Base URL | Cliente |
|---|---|---|
| Auth | `https://auth.meta4bim.com/` | `AuthService` vía `APIClient` |
| Control | `https://control.meta4bim.com/` | `ControlService` + `IncidenciaService` |
| Novu | `http://4.245.229.134:3000/v1/` | `NovuService` (URLSession propio) |
| SSH | `http://4.245.225.143:8087/` | `AuthService.sendCommand()` |
| Keycloak | `https://keycloak.meta4bim.com/auth/realms/bim6d/...` | AppAuth-iOS (opcional) |

### Endpoints principales

| Método | Ruta | Descripción |
|---|---|---|
| `POST` | `/auth/signin` | Login con email + contraseña |
| `POST` | `/auth/signup` | Registro de nuevo usuario |
| `GET` | `/auth/me` | Perfil del usuario (**nunca devuelve `of_control`**) |
| `GET` | `/auth/admin/user/{email}` | Perfil completo con `of_control` |
| `GET` | `/auth/admin/users` | Lista todos los usuarios (admin) |
| `PATCH` | `/auth/admin/user/{email}` | Actualizar datos de usuario |
| `DELETE` | `/auth/admin/user/{email}` | Eliminar usuario |
| `POST` | `/auth/admin/user/{email}/role/{roleName}` | Asignar rol |
| `GET` | `/control/listhoras` | Sesiones de PC |
| `GET` | `/control/find/{id}` | Detalle de sesión |
| `GET` | `/api/incidencias` | Listado de incidencias |
| `POST` | `/api/incidencias` | Crear incidencia |
| `PUT` | `/api/incidencias/{id}` | Actualizar incidencia |
| `DELETE` | `/api/incidencias/{id}` | Eliminar incidencia |
| `PUT` | `/v1/subscribers/{id}/credentials` | Registrar token APNs en Novu |
| `POST` | `/v1/events/trigger` | Disparar notificación Novu |
| `GET` | `/api/ssh/execute?command=...` | Comando SSH remoto |

---

## Modelos de datos

```swift
// Sesión de PC — hora_apagado == nil → PC sigue encendida
struct Horas: Codable, Identifiable {
    let id: Int
    let user: String            // nickname, NO email
    let hora_encendido: Date?
    let hora_apagado: Date?
    let minutosInactivo: Int?
    let listaApps: String?
}

// Perfil completo — de /auth/admin/user/{email}
struct UserFull: Codable, Identifiable {
    let id: Int
    var nickname: String?
    var email: String?
    var on_control: String?     // "09:00:00"
    var of_control: String?     // "18:00:00"
    var roles: [Role]
    var role: String?
    // Campos de configuración PC: cpu, memoria_ram, mac, direccion_ip, etc.
}

// Respuesta de /auth/me — of_control SIEMPRE nil aquí
struct UserMe: Codable {
    let token: String?
    let email: String?
    let nickname: String?
    let roles: [String]?
    let of_control: String?
}

// Incidencia de soporte
struct Incidencia: Codable, Identifiable {
    let id: Int
    let pc: PcRef               // objeto completo embebido
    let gestor_incidencia: String
    let incidencia: String
    let fecha: Date?
    let estado: String?         // "ABIERTA" | "EN_PROCESO" | "CERRADA"
}
```

---

## Flujo de autenticación

```
┌─────────────────────────────────────────────────────┐
│                   INICIO DE SESIÓN                  │
└─────────────────────────────────────────────────────┘
         │
         ▼
   ¿Tiene JWT en Keychain?
         │
   SÍ ──►│──► parseTokenAndPopulateUser(token)
         │         └── decodifica Base64URL del payload JWT
         │             extrae email, preferred_username, realm_access.roles
         │
   NO ──►│──► AuthView
              └── email/contraseña ──► POST /auth/signin
                      └── guarda JWT en Keychain via TokenManager

         ▼
   fetchCurrentUser()  (async/await)
         ├── GET /auth/me  →  nickname, email, roles
         │       └── of_control nunca llega aquí
         ├── GET /auth/admin/user/{email}  →  of_control real
         │       └── TokenManager.saveOfControl()
         └── APNs device token disponible?
                 └── SÍ → NovuService.vincularDispositivo(email, token)
                          PUT /v1/subscribers/{email}/credentials
```

---

## Flujo de notificaciones

```
┌──────────────────────────────────────────────────────┐
│          NOTIFICATIONMANAGER (BGTaskScheduler)       │
└──────────────────────────────────────────────────────┘

  AppDelegate.didFinishLaunching
         │
         └── NotificationManager.registerBackgroundTask()
         └── NotificationManager.scheduleNextCheck()
         └── application.registerForRemoteNotifications()

  BGProcessingTask disparado por el sistema
  ┌────────────────────────────────────────────────┐
  │  1. ¿Hay JWT en Keychain? → NO → reschedule    │
  │                                                 │
  │  2. GET /auth/me                                │
  │     └── si falta of_control:                    │
  │         GET /auth/admin/user/{email}            │
  │                                                 │
  │  3. Date() >= of_control?                       │
  │     └── SÍ → GET /control/listhoras            │
  │              └── Horas.user == nickname         │
  │                  && hora_apagado == nil?        │
  │                  └── SÍ → isPcStillOn = true    │
  │                                                 │
  │  4. isPcStillOn?                                │
  │     └── SÍ → POST /v1/events/trigger           │
  │              + sendLocalNotification()          │
  │              (UNUserNotificationCenter)         │
  │                                                 │
  │  5. scheduleNextCheck()                         │
  │     ├── isPcStillOn → earliestBeginDate +15min  │
  │     └── PC apagada → segundos hasta of_control  │
  └────────────────────────────────────────────────┘
```

---

## Estructura de ficheros

```
ControlH-iOS/
├── Secrets.xcconfig               ← NOVU_API_KEY (NO subir a git)
└── ControlH/
    ├── ControlHApp.swift          ← @main + AppDelegate (APNs)
    ├── AppState.swift             ← Singleton: APNs device token
    ├── Constants.swift            ← URLs base, IDs Keycloak, workflow Novu
    ├── Info.plist                 ← BGTask IDs, URL schemes, NSAppTransport
    │
    ├── Models/
    │   ├── User.swift             ← User, UserFull, UserMe, Role
    │   ├── Horas.swift            ← Horas + helpers de duración
    │   ├── Incidencia.swift       ← Incidencia, PcRef, request types
    │   └── Auth.swift             ← LoginRequest, JwtResponse, UpdateUserRequest
    │
    ├── Network/
    │   ├── APIClient.swift        ← URLSession base (GET/POST/PATCH/PUT/DELETE)
    │   ├── AuthService.swift      ← /auth/* endpoints
    │   ├── ControlService.swift   ← /control/listhoras, /control/find/{id}
    │   ├── IncidenciaService.swift← /api/incidencias CRUD
    │   └── NovuService.swift      ← PUT credentials + POST trigger
    │
    ├── Storage/
    │   └── TokenManager.swift     ← Keychain (JWT, of_control, nickname, email)
    │
    ├── ViewModels/
    │   ├── AuthViewModel.swift    ← @MainActor ObservableObject
    │   ├── HomeViewModel.swift    ← Horas + estadísticas
    │   └── ControlViewModel.swift ← Estado PC + togglePower
    │
    ├── Views/
    │   ├── SplashView.swift       ← Detecta auth → dirige a AuthView o MainTabView
    │   ├── AuthView.swift         ← Login / Registro con FormField reutilizable
    │   ├── MainTabView.swift      ← TabView con tabs dinámicos según rol
    │   ├── HomeView.swift         ← AdminHomeView + UserHomeView
    │   ├── ListHorasView.swift    ← Lista con filtros (todos/encendidas/por usuario)
    │   ├── DetailView.swift       ← Detalle de una sesión Horas
    │   ├── ListUserView.swift     ← CRUD usuarios (admin)
    │   ├── IncidenciaView.swift   ← CRUD incidencias (admin)
    │   └── Components/
    │       ├── PowerButton.swift  ← Botón circular con animación de color
    │       ├── HoraRow.swift      ← Fila de sesión para List
    │       └── UserStatsSheet.swift ← Sheet de estadísticas por usuario
    │
    └── Background/
        └── NotificationManager.swift ← BGProcessingTask + UNUserNotificationCenter
```

---

## Equivalencias Android → iOS

| Concepto | Android (Kotlin) | iOS (Swift) |
|---|---|---|
| Estado reactivo | `StateFlow` / `MutableStateFlow` | `@Published` en `ObservableObject` |
| Suscripción en UI | `.collectAsState()` | `@StateObject` / `@ObservedObject` |
| Corrutinas | `viewModelScope.launch { }` | `Task { }` + `async/await` |
| Efecto al montar | `LaunchedEffect(key) { }` | `.task { }` / `.onAppear { }` |
| Navegación | `NavController.navigate()` | `NavigationLink` / `@Environment(\.dismiss)` |
| Stack de navegación | `NavHost` + `composable()` | `NavigationStack` |
| Tabs inferiores | `NavigationBar` + `NavigationBarItem` | `TabView` + `.tabItem` |
| Pantalla completa | `Scaffold` + `TopAppBar` | `NavigationStack` + `.navigationTitle` |
| Lista lazy | `LazyColumn` + `items()` | `List` / `LazyVStack` |
| Tarjeta | `Card` | `RoundedRectangle` + `.background` |
| Diálogo de alerta | `AlertDialog` | `.alert(isPresented:)` |
| Sheet modal | `BottomSheetScaffold` | `.sheet(isPresented:)` |
| Indicador de carga | `CircularProgressIndicator` | `ProgressView()` |
| Campo de texto | `OutlinedTextField` | `TextField` / `SecureField` |
| HTTP client | Retrofit + OkHttp | `URLSession` + `async throws` |
| Modelo JSON | `data class` + `@SerializedName` (Gson) | `struct Codable` + `CodingKeys` |
| Almacenamiento seguro | `EncryptedSharedPreferences` | iOS Keychain (`Security.framework`) |
| Tareas background | `WorkManager` `CoroutineWorker` | `BGTaskScheduler` `BGProcessingTask` |
| Push notifications | Firebase Cloud Messaging (FCM) | APNs + `UNUserNotificationCenter` |
| Token push | `FirebaseMessaging.token` | `UIApplication.registerForRemoteNotifications()` |

---

## Configuración del entorno

### 1. Requisitos

- **macOS** (obligatorio para compilar iOS)
- **Xcode 15+**
- **iOS 16+** en el dispositivo o simulador
- Cuenta **Apple Developer** (para APNs en dispositivo real)

### 2. Crear el proyecto en Xcode

```
Xcode → File → New → Project
  Plataforma: iOS
  Plantilla:  App
  Interface:  SwiftUI
  Language:   Swift
  Product Name: ControlH
  Bundle ID:    com.meta4bim.controlh
  Deployment:   iOS 16.0
```

### 3. Añadir los ficheros Swift

1. Click derecho en el grupo `ControlH` → **Add Files to "ControlH"…**
2. Selecciona toda la carpeta `ControlH-iOS/ControlH/`
3. Marca **"Copy items if needed"** + **"Create groups"**

### 4. Configurar la Novu API Key

El fichero `Secrets.xcconfig` ya existe en `ControlH-iOS/`:

```xcconfig
NOVU_API_KEY = a9470a49ff639faee7192102182ba376
```

Para que Xcode lo use:

```
Project → Info → Configurations
  Debug   → Secrets.xcconfig
  Release → Secrets.xcconfig
```

### 5. Añadir recursos de imagen

- Arrastra `logo.jpg` (de `app/src/main/res/drawable/`) al **Assets.xcassets** de Xcode
- Nómbralo exactamente `logo`

### 6. Configurar APNs y BGTaskScheduler

En **Signing & Capabilities** del target:

```
+ Push Notifications
+ Background Modes
    ✓ Remote notifications
    ✓ Background processing
```

Genera un **APNs Key** (.p8) en el Apple Developer Portal y súbelo al panel de Novu
(proveedor `apns`) para que las notificaciones lleguen al iPhone.

### 7. Añadir Secrets.xcconfig al .gitignore

```gitignore
# En ControlH-iOS/.gitignore
Secrets.xcconfig
*.xcuserstate
DerivedData/
```

---

## Cómo compilar y ejecutar

### Simulador

```
Xcode → Product → Run  (⌘R)
```

Selecciona cualquier simulador iPhone con iOS 16+.

### Dispositivo físico

1. Conecta el iPhone por USB
2. Confía en el Mac desde el iPhone
3. Selecciona el dispositivo en Xcode
4. Xcode instalará automáticamente el perfil de desarrollo

### Depurar BGTaskScheduler (en simulador)

El sistema no dispara `BGProcessingTask` automáticamente. Para simularlo:

```
Xcode → Debug → Simulate Background Fetch
```

O desde la consola de Xcode (paused en breakpoint):

```objc
e -l objc -- (void)[[BGTaskScheduler sharedScheduler] _simulateLaunchForTaskWithIdentifier:@"com.controlh.daily_check"]
```

---

## Pantallas de la app

| Pantalla | Vista Swift | Acceso |
|---|---|---|
| Splash | `SplashView` | Todos |
| Auth (login/registro) | `AuthView` | No autenticados |
| Home usuario | `UserHomeView` | `ROLE_USER` |
| Home admin | `AdminHomeView` | `ROLE_ADMIN` |
| Listado de Horas | `ListHorasView` | Todos autenticados |
| Detalle de sesión | `DetailView` | Todos autenticados |
| Gestión de Usuarios | `ListUserView` | `ROLE_ADMIN` |
| Gestión de Incidencias | `IncidenciaView` | `ROLE_ADMIN` |

### Lógica de tabs dinámicos

```swift
// MainTabView.swift
if authVM.currentUser?.isAdmin == true {
    // Aparecen las tabs "Usuarios" e "Incidencias"
}
```

---

## Reglas críticas

> Leer antes de modificar cualquier fichero de red o autenticación.

1. **`/auth/me` nunca devuelve `of_control`** — siempre llamar a `/auth/admin/user/{email}` para obtenerlo (igual que en Android).
2. **`Horas.user` es el `nickname`** (ej. `bim6d.21`), no el email. La comparación en `NotificationManager` debe usar el nickname guardado en Keychain.
3. **`NovuService` tiene su propio `URLSession`** — no añade el header `Authorization: Bearer` del JWT. Usa `Authorization: ApiKey <clave>`.
4. **`scheduleNextCheck()` debe llamarse siempre** al final del BGProcessingTask, incluso si hubo error, o el ciclo de notificaciones se rompe.
5. **`BGTaskScheduler`** en simulador no se ejecuta automáticamente — usar el comando de debug de Xcode.
6. **Fechas de Horas**: el decoder prueba milisegundos (Java/epoch) e ISO-8601. Si el servidor cambia el formato, ajustar `JSONDecoder.apiDecoder` en `APIClient.swift`.
7. **HTTP plano** para Novu (`4.245.229.134`) y SSH (`4.245.225.143`) — permitido en `Info.plist` via `NSAppTransportSecurity`. No eliminar esas excepciones.
