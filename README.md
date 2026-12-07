# Logística: inventario y cadena de suministro

Sistema de logística para una empresa distribuidora: catálogo de productos, bodegas, entradas, salidas,
transferencias, inventario con alertas de stock mínimo, despachos con seguimiento hasta la entrega, reportes y
administración de usuarios con roles.

Este repositorio es la **versión con microservicios** del proyecto. La versión anterior, un solo programa (Spring MVC +
Thymeleaf + una base de datos), se conserva como referencia en [`monolito-referencia/`](monolito-referencia/): **no es
el punto de entrada**; todo lo que sigue se refiere a la versión nueva.

> **Datos y claves:** todo lo que trae el repositorio (cuentas, datos, claves) es ficticio y exclusivo de laboratorio.
> No hay credenciales reales ni tokens personales.

---

## 1. Qué hay aquí

| Aplicación | Carpeta | Puerto | Base de datos propia | Cuenta SQL | Depende de | Responsabilidad |
|---|---|---|---|---|---|---|
| **Portal web** | [`portal-web`](portal-web) | **8090** | *ninguna* | — | los cuatro servicios | Sesión del navegador, pantallas (Thymeleaf), formularios. Solo consume APIs. |
| **Usuarios** | [`usuarios-service`](usuarios-service) | **8091** | `logistica_usuarios` | `svc_usuarios` | nadie | Cuentas, roles, inicio de sesión, bloqueo por intentos fallidos, emisión del token (JWT). |
| **Catálogo** | [`catalogo-service`](catalogo-service) | **8092** | `logistica_catalogo` | `svc_catalogo` | nadie | Categorías, productos, proveedores y clientes. |
| **Inventario** | [`inventario-service`](inventario-service) | **8093** | `logistica_inventario` | `svc_inventario` | catálogo | Bodegas, existencias, entradas, salidas, transferencias, movimientos, alertas y reportes. |
| **Despachos** | [`despachos-service`](despachos-service) | **8094** | `logistica_despachos` | `svc_despachos` | usuarios, catálogo, inventario | Despachos, estados, seguimiento, y la orden al inventario cuando la mercancía sale o regresa. |

Reglas de la arquitectura:

* **Cada servicio es dueño de sus tablas.** Su cuenta SQL solo tiene permisos (`SELECT, INSERT, UPDATE, DELETE`) sobre
  su propio esquema: un servicio **no puede** leer ni modificar las tablas de otro. La única puerta entre servicios es
  su API HTTP. El portal no tiene base de datos.
* **Sin relaciones entre bases.** Donde antes había una llave foránea entre módulos (por ejemplo, una salida que apunta
  a un producto) ahora hay solo un identificador, más una copia del nombre para poder mostrarlo aunque el otro
  servicio no responda. Las relaciones JPA se conservan solo *dentro* de un mismo servicio.
* **Despachos coordina, inventario ejecuta.** Quien decide cuánto hay de cada producto es inventario; despachos le
  pide mover mercancía y registra el resultado (ver [sección 7](#7-fallas-parciales-qué-pasa-si-algo-se-cae-a-mitad-de-camino)).

```
                         ┌──────────────┐
        navegador ─────► │  portal-web  │  8090  (sesión + pantallas, sin base de datos)
                         └──────┬───────┘
          ┌──────────────┬──────┴───────┬───────────────┐     cada flecha es una llamada REST con el
          ▼              ▼              ▼               ▼     token del usuario (RestClient)
   ┌────────────┐ ┌────────────┐ ┌─────────────┐ ┌─────────────┐
   │  usuarios  │ │  catálogo  │ │ inventario  │ │  despachos  │
   │    8091    │ │    8092    │ │    8093     │ │    8094     │
   └─────┬──────┘ └─────┬──────┘ └──┬───────┬──┘ └─┬─────┬───┬─┘
         │              │           │       └──────┼─────┘   │
         ▼              ▼           │ catálogo ◄───┘ usuarios, catálogo, inventario
   logistica_      logistica_       ▼
    usuarios        catalogo   logistica_inventario                       logistica_despachos
                          └───────────── una sola instancia de MariaDB, un esquema y una cuenta por servicio ─────┘
```

---

## 2. Requisitos y versiones

| Herramienta | Versión | Comentario |
|---|---|---|
| **JDK** | 17 o superior | Compilado para Java 17; probado con JDK 25. |
| **MariaDB** | 10.6 o superior | Probado con 12.3. Los scripts usan sintaxis de MariaDB (`CREATE OR REPLACE USER`); con MySQL no corren tal cual. |
| **Maven** | *no se instala* | Cada aplicación trae su Maven Wrapper (`mvnw.cmd`), que descarga Maven 3.10.0 la primera vez. |
| **Spring Boot** | 4.1.1 | Spring Framework 7, Spring Security 7, Hibernate 7, Tomcat 11, Thymeleaf. |
| **PowerShell** | 5.1 (el de Windows) o 7 | Para los scripts de `scripts/`. |
| **Internet** | solo la primera vez | Maven descarga sus dependencias; después todo funciona sin conexión (la interfaz no usa librerías externas). |

---

## 3. Instalación desde cero

Todos los comandos se ejecutan desde la carpeta raíz del repositorio, en PowerShell.

**1. Obtener el código.** Si recibió el ZIP, descomprímalo y abra PowerShell dentro de la carpeta resultante (la que
contiene este `README.md`). Si lo trae de GitHub:

```powershell
git clone https://github.com/XAHL19/Log-stica-Inventario-y-Cadena-de-Suministro.git xio
cd xio
git checkout microservicios
```

**2. Configurar la conexión a MariaDB.** Copie el archivo de ejemplo y ajuste el puerto (y, si quiere, la clave de
administrador; si la deja vacía, el script la pide por pantalla). El archivo `.env` **no se sube a git**.

```powershell
Copy-Item .env.example .env
notepad .env
```

**3. Crear los esquemas, las cuentas, las tablas y los datos ficticios.** Es repetible: se puede ejecutar varias
veces sin duplicar datos. Con `-Recrear` se borran los cuatro esquemas y quedan como nuevos.

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\preparar-bases.ps1
```

Si prefiere ejecutar los SQL a mano (HeidiSQL, DBeaver…), este es el orden y lo que hace cada uno:

| Orden | Script | Con qué cuenta | Qué hace |
|---|---|---|---|
| 0 | [`sql/00_cuentas_y_bases.sql`](sql/00_cuentas_y_bases.sql) | administrador (`root`) | Crea los 4 esquemas y las 4 cuentas `svc_*`, cada una solo con permisos sobre el suyo. |
| 1 | `sql/usuarios/01_esquema.sql` y `02_datos_demo.sql` | administrador | Tablas `rol`, `usuarios`, `usuarios_roles` y las cuentas de demostración. |
| 2 | `sql/catalogo/01_esquema.sql` y `02_datos_demo.sql` | administrador | Tablas `categorias`, `productos`, `proveedores`, `clientes` y sus datos. |
| 3 | `sql/inventario/01_esquema.sql` y `02_datos_demo.sql` | administrador | Tablas `bodegas`, `existencias`, `entradas`, `salidas`, `transferencias`, `movimientos`, `operaciones`, `consecutivos` y sus detalles. |
| 4 | `sql/despachos/01_esquema.sql` y `02_datos_demo.sql` | administrador | Tablas `despachos`, `detalle_despacho`, `seguimiento_despacho`, `consecutivos` y cuatro despachos de ejemplo. |

**4. Arrancar todo.** Abre cada aplicación en su propia consola de PowerShell (así se ve el registro de cada una) y
espera a que cada una responda antes de arrancar la siguiente. La primera vez tarda varios minutos por las descargas.

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\iniciar-todo.ps1
```

Al terminar, abra <http://localhost:8090>.

**5. Detener.** Cierra cada aplicación y sus consolas (también sirve `Ctrl+C` en cada consola):

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\detener-todo.ps1
```

### Orden de arranque y direcciones

El orden importa solo porque cada aplicación consulta a las anteriores; el script lo respeta y espera a que cada
una responda en `/actuator/health` antes de pasar a la siguiente.

| # | Aplicación | URL | Estado de salud |
|---|---|---|---|
| 1 | usuarios-service | <http://localhost:8091> | <http://localhost:8091/actuator/health> |
| 2 | catalogo-service | <http://localhost:8092> | <http://localhost:8092/actuator/health> |
| 3 | inventario-service | <http://localhost:8093> | <http://localhost:8093/actuator/health> |
| 4 | despachos-service | <http://localhost:8094> | <http://localhost:8094/actuator/health> |
| 5 | **portal-web** | **<http://localhost:8090>** | <http://localhost:8090/actuator/health> |

Arrancar o detener solo una aplicación (por ejemplo, para simular una caída):

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\detener-todo.ps1  -Apps inventario
powershell -ExecutionPolicy Bypass -File .\scripts\iniciar-todo.ps1  -Apps inventario
```

### Arranque manual o desde Spring Tools

Cada aplicación es un proyecto Maven independiente (con su `pom.xml` y su Maven Wrapper). Desde una consola:

```powershell
cd usuarios-service
.\mvnw.cmd spring-boot:run
```

Repita en otra consola para `catalogo-service`, `inventario-service`, `despachos-service` y `portal-web`, en ese
orden. En Spring Tools: *File ▸ Import ▸ Existing Maven Projects* sobre la raíz, y *Run As ▸ Spring Boot App* en la
clase `…Application` de cada proyecto. Si MariaDB no está en `localhost:3306`, defina `DB_HOST` y `DB_PORT` en
*Run Configurations ▸ Environment*.

### Cuentas de demostración

Contraseña de todas: **`Demo2026*`**. Son solo para pruebas locales.

| Usuario | Rol | Qué puede hacer |
|---|---|---|
| `admin` | Administrador | Todo, incluida la gestión de usuarios y roles. |
| `coordinador` | Coordinador logístico | Catálogos, entradas, salidas, transferencias, despachos (crear, asignar, cancelar), inventario y reportes. |
| `auxiliar` | Auxiliar de bodega | Consulta catálogos; registra entradas, salidas y transferencias; da salida a los despachos; consulta inventario. |
| `transportador` | Transportador | Solo sus despachos: los ve y registra la entrega o la devolución. |

Quien se registra desde la pantalla de acceso queda **sin rol** hasta que el administrador le asigne uno (el portal se
lo indica); la única excepción es el primer usuario de una base de usuarios vacía, que queda como administrador. La
pantalla de acceso muestra botones para entrar con las cuentas de demostración; se apagan con
`logistica.portal.mostrar-cuentas-demo=false` (o la variable `MOSTRAR_CUENTAS_DEMO=false`).

---

## 4. Claves de laboratorio y configuración

Todo lo que cambia entre una máquina y otra se puede definir con variables de entorno (o en `.env`, que
`iniciar-todo.ps1` reparte a las aplicaciones). Los valores por omisión sirven para el laboratorio.

| Variable | Por omisión | Para qué |
|---|---|---|
| `DB_HOST`, `DB_PORT` | `localhost`, `3306` | Dónde corre MariaDB. |
| `DB_ROOT_USUARIO`, `DB_ROOT_CLAVE` | `root`, *(se pide)* | Solo `preparar-bases.ps1`. **No** se entregan a las aplicaciones. |
| `USUARIOS_DB_USUARIO` / `_CLAVE` | `svc_usuarios` / `lab_usuarios_2026` | Cuenta SQL de usuarios-service. |
| `CATALOGO_DB_USUARIO` / `_CLAVE` | `svc_catalogo` / `lab_catalogo_2026` | Cuenta SQL de catalogo-service. |
| `INVENTARIO_DB_USUARIO` / `_CLAVE` | `svc_inventario` / `lab_inventario_2026` | Cuenta SQL de inventario-service. |
| `DESPACHOS_DB_USUARIO` / `_CLAVE` | `svc_despachos` / `lab_despachos_2026` | Cuenta SQL de despachos-service. |
| `JWT_SECRETO` | una clave de laboratorio ya incluida | Clave con la que usuarios-service firma los tokens y con la que los demás los verifican. **Debe ser la misma en los cuatro servicios** y tener al menos 32 caracteres. |
| `USUARIOS_URL`, `CATALOGO_URL`, `INVENTARIO_URL`, `DESPACHOS_URL` | `http://localhost:809x` | Dónde está cada servicio (si corren en otra máquina). |
| `MOSTRAR_CUENTAS_DEMO` | `true` | Botones de cuentas de ejemplo en la pantalla de acceso. |

Si cambia las claves SQL de [`sql/00_cuentas_y_bases.sql`](sql/00_cuentas_y_bases.sql), cambie también la variable
correspondiente. En un entorno real, las claves y el secreto JWT nunca se escriben en el repositorio.

---

## 5. Protección de las APIs

* **Autenticación.** `POST /api/auth/login` (usuarios-service) devuelve un **JWT firmado con HS256** (vigencia 8 h). Las
  demás APIs lo exigen en la cabecera `Authorization: Bearer <token>`; sin token responden `401`.
* **Autorización por rol.** El token lleva el rol (`roles`). Cada API vuelve a comprobarlo (`403` si no corresponde),
  aunque alguien la llame directamente saltándose el portal: el portal es la primera barrera, la API la segunda.
* **El portal retransmite el token** del usuario con sesión en cada llamada que hace a un servicio, de modo que cada
  servicio sabe quién pide la operación.
* **Bloqueo de cuentas.** Cinco intentos fallidos bloquean la cuenta 15 minutos; el administrador puede desbloquearla.
* **Sin sesión de servidor en las APIs** (stateless) y errores en un formato único (*problem+json*, RFC 9457) con un
  campo `codigo` estable para programas: `VALIDACION` (400), `NO_AUTENTICADO` (401), `SIN_PERMISO` (403),
  `NO_ENCONTRADO` (404), `DUPLICADO` y `CONFLICTO` (409), `REGLA_NEGOCIO` (422), `SERVICIO_NO_DISPONIBLE` (503).

### Ejemplo de solicitud por API

Iniciar sesión, guardar el token y crear un despacho (PowerShell):

```powershell
$login = Invoke-RestMethod -Method Post -Uri http://localhost:8091/api/auth/login -ContentType 'application/json' `
    -Body '{"login":"coordinador","password":"Demo2026*"}'
$cab = @{ Authorization = "Bearer $($login.token)" }

# Consultar cuánto hay del producto 1 en la bodega 1 (inventario-service)
Invoke-RestMethod -Uri 'http://localhost:8093/api/existencias?bodegaId=1&productoId=1' -Headers $cab

# Crear un despacho (despachos-service; comprueba el stock en inventario-service)
Invoke-RestMethod -Method Post -Uri http://localhost:8094/api/despachos -Headers $cab -ContentType 'application/json' -Body @'
{ "clienteId": 1, "bodegaId": 1, "transportadorId": 4, "direccionEntrega": "Calle 1 # 2-3",
  "lineas": [ { "productoId": 1, "cantidad": 5 } ] }
'@
```

> **Acentos en Windows PowerShell 5.1.** El `Invoke-RestMethod` de esa versión lee las respuestas JSON como Latin-1, así
> que en la consola los acentos pueden verse mal (por ejemplo «La BahÃ­a»). Es solo la pantalla: los datos están bien.
> Con PowerShell 7 se ven correctos.

El mismo recorrido con `curl`:

```bash
TOKEN=$(curl -s -X POST http://localhost:8091/api/auth/login -H 'Content-Type: application/json' \
        -d '{"login":"coordinador","password":"Demo2026*"}' | sed -E 's/.*"token":"([^"]+)".*/\1/')
curl -s http://localhost:8093/api/existencias?bodegaId=1\&productoId=1 -H "Authorization: Bearer $TOKEN"
```

Una respuesta de error (por ejemplo, pedir más unidades de las que hay) se ve así:

```json
{ "status": 422, "codigo": "REGLA_NEGOCIO",
  "detail": "Existencias insuficientes de Arroz 500 g en Bodega Puerto: disponible 155, solicitado 999999." }
```

### Contratos HTTP (resumen)

| Servicio | Rutas principales |
|---|---|
| **usuarios** | `POST /api/auth/login`, `POST /api/auth/registro`, `GET /api/usuarios` · `/{id}` · `/yo` · `/transportadores`, `PUT /api/usuarios/{id}` (roles y estado), `POST /api/usuarios/{id}/desbloquear` |
| **catálogo** | `/api/categorias`, `/api/productos`, `/api/proveedores`, `/api/clientes`: `GET` (lista y detalle), `POST`, `PUT /{id}`, `PATCH /{id}/estado`, `DELETE` (solo categorías sin productos) |
| **inventario** | `/api/bodegas`, `/api/entradas`, `/api/salidas`, `/api/transferencias` (más `POST /{id}/anulacion`), `POST /api/operaciones` (orden idempotente para otros servicios), `GET /api/existencias` · `/resumen` · `/alertas`, `GET /api/movimientos` · `/mensual`, `GET /api/reportes/*.csv` |
| **despachos** | `GET /api/despachos[?estado=]` · `/resumen` · `/{id}`, `POST /api/despachos`, `POST /api/despachos/{id}/asignacion` · `/salida` · `/entrega` · `/devolucion` · `/cancelacion` |

---

## 6. El flujo integrado: de la orden a la entrega

El recorrido que cruza **cuatro servicios** y queda guardado de punta a punta:

1. **Crear el despacho** (despachos): se valida el cliente y los productos en *catálogo*, el transportador en
   *usuarios* y se comprueba en *inventario* que hay existencias suficientes. Se guarda en `logistica_despachos` con
   copias del nombre del cliente, la bodega y los productos. **Todavía no se mueve inventario.**
2. **Dar salida** (despachos → inventario): despachos le ordena a inventario descontar la mercancía; inventario
   guarda la salida y el movimiento en `logistica_inventario`; despachos pasa el despacho a *En ruta*.
3. **Entregar** o **devolver** (despachos): *Entregado* cierra el despacho; *Devuelto* le ordena a inventario que la
   mercancía regrese a la bodega.
4. **Cancelar** un despacho que todavía no salió no mueve nada.

Estados: `PENDIENTE → EN_RUTA → ENTREGADO | DEVUELTO` y `PENDIENTE → CANCELADO`. Cada paso queda en el historial
(fecha, estado, usuario, detalle). [`scripts/probar-flujo.ps1`](scripts/probar-flujo.ps1) recorre todo esto y lo
comprueba leyendo el stock directamente en inventario (ver [sección 8](#8-pruebas)).

---

## 7. Fallas parciales: qué pasa si algo se cae a mitad de camino

Una transacción de base de datos no puede abarcar dos servicios: «dar salida» cambia datos en **dos** (el despacho en
despachos, las existencias en inventario). Estas son las decisiones que lo hacen seguro:

**Tiempos de espera.** Todas las llamadas entre aplicaciones tienen límite: 2 s para conectar y 8 s para recibir la
respuesta (15 s del portal a despachos). **Regla: quien llama espera más que quien es llamado**; si no, el portal se
rendiría al mismo tiempo que despachos y se quedaría sin saber qué pasó.

**Nunca se reintenta una escritura sin comprobar si ya se ejecutó.** No hay reintentos automáticos en ninguna capa.

**Órdenes idempotentes.** Cada orden entre servicios lleva una *clave de operación fija* (por ejemplo,
`DSP-00012-SALIDA`). Inventario guarda esa clave (única) junto con la salida: si la misma orden llega dos veces,
responde «ya estaba hecha» con el mismo resultado y **no descuenta de nuevo**.

**Dar salida, paso a paso** (tres fases, ninguna con una transacción abierta durante la llamada de red):

| Fase | Qué ocurre | Si se corta aquí |
|---|---|---|
| 1 | Despachos anota *«salida pendiente de confirmar»* en el despacho y confirma esa anotación. | Nada se movió: el despacho sigue igual. |
| 2 | Despachos le ordena a inventario la salida (con la clave fija). | **Fallo definitivo** (inventario apagado, rechazó la orden, sin existencias): se borra la anotación; el despacho queda como estaba y se informa el motivo. **Fallo dudoso** (se agotó el tiempo esperando, error 5xx, respuesta perdida): se conserva la anotación. |
| 3 | Despachos pasa a *En ruta*, borra la anotación y registra el historial. | Si se cae aquí, la anotación permanece: la orden ya está en inventario. |

**Cómo se recupera.** Un despacho con la anotación pendiente se muestra como *«Por confirmar»* y el tablero lo avisa.
Para completarlo basta **repetir la misma acción**: como la clave es la misma, inventario responde «ya hecha» (sin
descontar otra vez) y el despacho termina de pasar a *En ruta*. Mientras está pendiente, solo se admite repetir esa
misma operación (por ejemplo, no se puede cancelar un despacho cuya salida podría haberse ejecutado). Lo mismo aplica
a la devolución.

**En el portal**, ningún bloque depende de todos los servicios: si uno no responde, solo ese bloque muestra un aviso
(el tablero sigue con las demás cifras; la lista de despachos sigue aunque falle su conteo). Un envío de formulario que
no recibió respuesta pide revisar la lista antes de intentarlo de nuevo, para no duplicar un documento.

La falla con inventario apagado se prueba de punta a punta con `scripts/probar-flujo.ps1`; la del tiempo agotado y la
de la respuesta perdida, con `FallasParcialesApiTest` (despachos-service).

---

## 8. Pruebas

**Automáticas** (se ejecutan sin necesidad de tener nada encendido: usan una base H2 en memoria y dobles de los demás
servicios):

```powershell
cd usuarios-service;   .\mvnw.cmd test
cd ..\catalogo-service; .\mvnw.cmd test    # y así en inventario-service, despachos-service y portal-web
```

| Aplicación | Pruebas | Qué cubren |
|---|---|---|
| usuarios-service | 17 | Inicio de sesión, bloqueo a los 5 intentos y desbloqueo, registro, roles, JWT, permisos. |
| catalogo-service | 36 | Reglas de productos y categorías, validaciones, 404, duplicados, permisos por rol. |
| inventario-service | 52 | Entradas, salidas, transferencias, anulaciones, stock insuficiente, operaciones idempotentes, bloqueos de fila, informes CSV, permisos. |
| despachos-service | 65 | Máquina de estados, creación con comprobaciones, saga de salida/devolución, **fallas parciales** (tiempo agotado, inventario caído, respuesta perdida, 409 duplicado), clientes HTTP, seguridad. |
| portal-web | 55 | Tablero por rol y con módulos caídos, matriz de permisos por página, destino tras iniciar sesión, mensajes de despachos ante cada falla, relevo del token y tiempos de espera contra un servidor real, traducción de errores. |
| **Total** | **225** | |

**De punta a punta**, contra los servicios en marcha (necesita los datos de demostración):

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\probar-flujo.ps1            # incluye apagar inventario a mitad del flujo
powershell -ExecutionPolicy Bypass -File .\scripts\probar-flujo.ps1 -SinFalla  # sin esa parte
```

Resultado de la última ejecución (35 comprobaciones; cada fila muestra lo esperado y lo obtenido, y el script termina
con código 0 solo si todas coinciden). El stock se lee en inventario, no en el servicio que dio la orden:

| Prueba | Esperado | Obtenido |
|---|---|---|
| Despachos sin token | 401 | 401 |
| Un transportador no puede crear despachos / consultar inventario | 403 / 403 | 403 / 403 |
| Despacho sin datos | 400, `VALIDACION`, señala `clienteId` | 400, `VALIDACION`, `clienteId` |
| Pedir más unidades de las que hay | 422 «Existencias insuficientes… disponible N» | 422, con el mensaje |
| Crear despacho de 5 unidades | 201, `PENDIENTE`, stock sin cambio | 201, `PENDIENTE`, 160 → 160 |
| Dar salida | `EN_RUTA`, stock −5 | `EN_RUTA`, 160 → 155 |
| Repetir «dar salida» | `EN_RUTA`, **no** descuenta otra vez | `EN_RUTA`, 155 → 155 |
| Entregar | `ENTREGADO`, stock sin cambio | `ENTREGADO`, 155 → 155 |
| Devolver sin motivo | 422 | 422 |
| Salida de 3 y devolución con motivo | stock −3, luego +3 | 152, luego 155 |
| Cancelar pendiente / cancelar uno que ya salió | `CANCELADO` / 422 | `CANCELADO` / 422 |
| **Inventario apagado**: dar salida | 503 `SERVICIO_NO_DISPONIBLE`, despacho sigue `PENDIENTE` | 503, `PENDIENTE` |
| **Inventario de vuelta**: repetir la orden | `EN_RUTA`, descontado **una** sola vez | `EN_RUTA`, 155 → 151 |

**Comparación con la versión anterior (monolito).** Las pantallas y reglas de negocio son las mismas, salvo las dos
funciones que solo conserva el monolito (ver [sección 9](#9-qué-se-migró-qué-se-conservó-y-qué-queda-pendiente)); lo
que cambia es *dónde* se ejecutan:

| | Monolito (`monolito-referencia`) | Microservicios |
|---|---|---|
| Despliegue | Un solo programa, puerto 8080 | Un portal y cuatro servicios, cada uno con su puerto |
| Datos | Una base de datos; llaves foráneas entre módulos | Un esquema por servicio; solo identificadores entre servicios |
| Transacciones | Una sola abarca entradas, existencias y despachos | Una por servicio; lo que cruza servicios usa órdenes idempotentes y recuperación |
| Si un módulo falla | Cae todo el programa | Solo falla lo que depende de ese módulo; el resto sigue |
| Seguridad | Sesión del navegador | Sesión en el portal + token firmado que cada API verifica |
| Despachos y stock | Mismo programa y misma transacción | Orden entre servicios con clave de operación (sección 7) |

---

## 9. Qué se migró, qué se conservó y qué queda pendiente

**Migrado** (misma funcionalidad que el monolito, salvo lo que indica la tabla siguiente, ahora detrás de una API
propia): usuarios y roles; categorías,
productos, proveedores y clientes; bodegas; entradas, salidas (con sus conceptos), transferencias y anulaciones;
inventario con mínimos, máximos y alertas; movimientos y reportes (CSV); despachos con estados y seguimiento.

**Se mantuvo:** reglas de negocio y mensajes de validación; los cuatro roles y sus permisos; los datos de demostración
(reescritos por servicio) y las mismas pantallas (con diseño nuevo).

**Solo en la versión anterior.** Comparadas las rutas y las pantallas de ambas versiones, estas son las dos funciones
que el monolito tiene y esta versión **no**; siguen disponibles en [`monolito-referencia/`](monolito-referencia/):

| Función | En el monolito | En esta versión | Por qué |
|---|---|---|---|
| Eliminar productos, clientes, proveedores y bodegas | Borrado definitivo; la base de datos lo impedía si tenían registros relacionados | Solo se pueden **inactivar** (`PATCH /{id}/estado`). Las categorías sin productos sí se siguen eliminando | Sin llaves foráneas entre servicios, ya nadie impide borrar un producto que inventario o despachos todavía referencian por su identificador; inactivar conserva el historial y evita identificadores huérfanos |
| Reportes imprimibles (`/reportes/inventario` y `/reportes/movimientos`) | Páginas con totales y botón «Imprimir / PDF», además del CSV | La información se consulta en *Existencias* y *Movimientos* (con sus filtros) y se descarga en CSV; **no** hay páginas de impresión ni el botón | Quedó fuera del alcance de la migración; el CSV, que abre Excel, cubre el uso de exportar |

**Nuevo en esta versión:** tablero por rol con cifras de cada módulo; estado de los módulos en vivo para el
administrador; confirmaciones y mensajes de error en las pantallas; bloqueo de cuentas por intentos fallidos;
operaciones idempotentes y recuperación de fallas parciales entre inventario y despachos.

**Otros pendientes y límites (decisiones conscientes de este laboratorio):**

* **Datos del proyecto anterior:** no se trasladan registros. Cada servicio carga sus propios datos ficticios
  (`sql/<servicio>/02_datos_demo.sql`); los datos de prueba del monolito quedan en `monolito-referencia/sql` solo como
  referencia, por lo que no hay procedimiento de migración de identificadores.
* **Sin paginación:** las listas traen hasta 300 registros (los despachos, los más recientes). Suficiente para el
  laboratorio; un sistema real paginaría en la API.
* **Idempotencia parcial:** son idempotentes las órdenes entre servicios (`POST /api/operaciones` y los comandos de
  estado de un despacho). Crear una entrada, una salida, una transferencia o un despacho desde el portal **no** lleva
  clave de idempotencia: si se pierde la respuesta, el portal pide revisar la lista antes de repetir, pero un doble clic
  muy rápido podría crear dos documentos.
* **Sin reintentos automáticos** (a propósito, ver sección 7) ni *circuit breaker*, gateway ni descubrimiento de
  servicios: las direcciones se configuran por variable de entorno.
* **Sin Docker:** se arranca con los scripts o con Spring Tools.
* **Token sin renovación:** el JWT dura 8 h; al vencer, el portal lleva a iniciar sesión de nuevo. No hay *refresh
  token* ni revocación anticipada.
* **Una sola instancia de MariaDB** (permitido para el laboratorio): los esquemas y las cuentas están separados, pero
  si MariaDB cae, caen los cuatro servicios.
* **Clave compartida del JWT (HS256):** simple para el laboratorio; en producción conviene un par de llaves
  (RS256) para que los servicios solo puedan verificar, no emitir tokens.

---

## 10. Estructura del repositorio

```
.
├── README.md                    este archivo
├── .env.example                 plantilla de configuración local (copiar como .env)
├── scripts/
│   ├── preparar-bases.ps1       crea esquemas, cuentas, tablas y datos
│   ├── iniciar-todo.ps1         arranca las 5 aplicaciones en orden (-Apps para algunas, -Oculto sin consolas)
│   ├── detener-todo.ps1         las detiene
│   └── probar-flujo.ps1         prueba de punta a punta con «esperado / obtenido»
├── sql/
│   ├── 00_cuentas_y_bases.sql   esquemas y cuentas (administrador)
│   └── <servicio>/01_esquema.sql, 02_datos_demo.sql
├── usuarios-service/  catalogo-service/  inventario-service/  despachos-service/
│   └── src/main/java/…/{web,servicio,dominio,repositorio,cliente,seguridad,config}
├── portal-web/
│   └── src/main/{java/…/{web,cliente,dto,formulario,seguridad,config},resources/{templates,static}}
└── monolito-referencia/         la versión anterior (un solo programa), solo para comparar: no es el punto de arranque
```

Todo el código está comentado en español para quien lo lea por primera vez: cada clase explica su responsabilidad y
las decisiones que no se ven a simple vista (por qué se hace una llamada antes de abrir una transacción, por qué un
tiempo de espera es mayor que otro…). Para quien trabaje en las pantallas, el administrador tiene en el portal una
*guía de estilo* con los componentes de la interfaz (`/guia-de-estilo`).

## 11. Si algo no funciona

| Síntoma | Causa probable | Qué hacer |
|---|---|---|
| `preparar-bases.ps1`: «No encontré el cliente de MariaDB» | `mariadb.exe` no está en el PATH | Agregue `C:\Program Files\MariaDB …\bin` al PATH. |
| «Access denied» al arrancar un servicio | Las cuentas `svc_*` no existen o MariaDB está en otro puerto | Ejecute `preparar-bases.ps1` y revise `DB_PORT` en `.env`. |
| «El puerto 809x está ocupado» | Otra aplicación (o una ejecución anterior) usa el puerto | `detener-todo.ps1`, o cierre el proceso que lo usa. |
| El portal muestra «módulo no disponible» | Ese servicio no está encendido | Arránquelo (`iniciar-todo.ps1 -Apps <nombre>`); el resto del portal sigue funcionando. |
| `401` en todas las APIs tras cambiar `JWT_SECRETO` | Los servicios no comparten la misma clave | Defina la misma `JWT_SECRETO` en los cuatro y reinícielos. |
| Cuenta bloqueada | 5 intentos fallidos | Espere 15 minutos o pida al administrador que la desbloquee en *Usuarios y roles*. |
| La primera vez tarda mucho | Maven descarga dependencias | Es normal; las siguientes veces arranca en segundos. |
