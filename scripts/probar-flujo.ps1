<#
.SYNOPSIS
    Prueba de punta a punta del flujo de despachos contra los servicios en marcha, con "esperado" y "obtenido".

.DESCRIPTION
    Recorre un despacho completo a traves de TRES servicios (despachos -> catalogo/usuarios -> inventario) y comprueba
    que el resultado quedo guardado donde corresponde (el stock se lee de la base de datos de inventario, no del
    servicio que dio la orden). Tambien prueba los errores esperados y, al final, una FALLA PARCIAL: apaga inventario,
    intenta dar salida a un despacho, lo vuelve a encender, repite la orden y comprueba que la mercancia se desconto
    UNA sola vez.

    Las pruebas no dependen de cuantos datos haya: miden diferencias (stock antes y despues), no valores fijos.
    Usan las cuentas de demostracion (admin, coordinador, auxiliar, transportador; clave Demo2026*), por lo que el
    sistema debe haberse cargado con los scripts de sql/ (ver README).

    Al terminar muestra la tabla de resultados y sale con codigo 0 si todo coincidio, o con 1 si algo fallo.

.PARAMETER SinFalla
    Omite la prueba de falla parcial (la que apaga y vuelve a encender inventario).

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File .\scripts\probar-flujo.ps1
    powershell -ExecutionPolicy Bypass -File .\scripts\probar-flujo.ps1 -SinFalla
#>
param(
    [switch] $SinFalla,
    [string] $Usuarios   = 'http://localhost:8091',
    [string] $Catalogo   = 'http://localhost:8092',
    [string] $Inventario = 'http://localhost:8093',
    [string] $Despachos  = 'http://localhost:8094'
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Net.Http
$http = New-Object System.Net.Http.HttpClient
$http.Timeout = [TimeSpan]::FromSeconds(60)

# ---------------------------------------------------------------- utilidades

# Llama a una API y devuelve el estado HTTP, el texto y el JSON ya leido. Funciona igual en PowerShell 5.1 y 7.
function Llamar([string] $metodo, [string] $url, [string] $token, [string] $cuerpo) {
    $peticion = New-Object System.Net.Http.HttpRequestMessage((New-Object System.Net.Http.HttpMethod($metodo)), $url)
    if ($token)  { $peticion.Headers.Authorization = New-Object System.Net.Http.Headers.AuthenticationHeaderValue('Bearer', $token) }
    if ($cuerpo) { $peticion.Content = New-Object System.Net.Http.StringContent($cuerpo, [System.Text.Encoding]::UTF8, 'application/json') }
    $respuesta = $http.SendAsync($peticion).GetAwaiter().GetResult()
    $texto = $respuesta.Content.ReadAsStringAsync().GetAwaiter().GetResult()
    $json = $null
    if ($texto) { try { $json = $texto | ConvertFrom-Json } catch { $json = $null } }
    return [pscustomobject]@{ Estado = [int]$respuesta.StatusCode; Texto = $texto; Json = $json }
}

function Entrar([string] $login) {
    $r = Llamar 'POST' "$Usuarios/api/auth/login" $null (@{ login = $login; password = 'Demo2026*' } | ConvertTo-Json -Compress)
    if ($r.Estado -ne 200) { throw "No se pudo iniciar sesion como '$login' (HTTP $($r.Estado)). Estan encendidos los servicios y cargadas las cuentas de demostracion?" }
    return $r.Json.token
}

$resultados = New-Object System.Collections.Generic.List[object]
function Verificar([string] $prueba, $esperado, $obtenido) {
    $ok = ("$esperado" -eq "$obtenido")
    $resultados.Add([pscustomobject]@{ Prueba = $prueba; Esperado = "$esperado"; Obtenido = "$obtenido"; Resultado = $(if ($ok) { 'OK' } else { 'FALLA' }) })
    $marca = if ($ok) { '  ok   ' } else { '  FALLA' }
    Write-Host ("{0} {1}  (esperado: {2} | obtenido: {3})" -f $marca, $prueba, $esperado, $obtenido) -ForegroundColor $(if ($ok) { 'Green' } else { 'Red' })
}

# Cuantas unidades hay de un producto en una bodega, leido en inventario.
function Stock([string] $token, [int] $bodega, [int] $producto) {
    $r = Llamar 'GET' "$Inventario/api/existencias?bodegaId=$bodega&productoId=$producto" $token
    $filas = @($r.Json)
    if ($filas.Count -eq 0 -or $null -eq $filas[0]) { return 0 }
    return [int]$filas[0].cantidad
}

function NuevoDespacho([string] $token, [int] $cantidad) {
    $cuerpo = @{
        clienteId = 1; bodegaId = 1; transportadorId = 4; direccionEntrega = 'Calle de prueba 1 # 2-3'
        observacion = 'Prueba automatica de flujo'
        lineas = @(@{ productoId = 1; cantidad = $cantidad })
    } | ConvertTo-Json -Depth 5 -Compress
    return Llamar 'POST' "$Despachos/api/despachos" $token $cuerpo
}

# ---------------------------------------------------------------- inicio de sesion
Write-Host "`n== Cuentas y seguridad ==" -ForegroundColor Cyan
$coord  = Entrar 'coordinador'
$aux    = Entrar 'auxiliar'
$transp = Entrar 'transportador'
Verificar 'Inicio de sesion de las tres cuentas de trabajo' 'con token' $(if ($coord -and $aux -and $transp) { 'con token' } else { 'sin token' })

$r = Llamar 'GET' "$Despachos/api/despachos" $null
Verificar 'Despachos sin token' '401' $r.Estado

$r = Llamar 'POST' "$Despachos/api/despachos" $transp '{}'
Verificar 'Un transportador no puede crear despachos (segunda barrera, en el servicio)' '403' $r.Estado

$r = Llamar 'GET' "$Inventario/api/existencias" $transp
Verificar 'Un transportador no puede consultar el inventario' '403' $r.Estado

# ---------------------------------------------------------------- validaciones y reglas de negocio
Write-Host "`n== Validaciones y reglas de negocio ==" -ForegroundColor Cyan
$r = Llamar 'POST' "$Despachos/api/despachos" $coord '{}'
Verificar 'Despacho sin datos: HTTP' '400' $r.Estado
Verificar 'Despacho sin datos: codigo de error' 'VALIDACION' $r.Json.codigo
Verificar 'Despacho sin datos: se senala el campo clienteId' 'True' ([bool]($r.Json.errores.PSObject.Properties.Name -contains 'clienteId'))

$stock0 = Stock $aux 1 1
$r = NuevoDespacho $coord ($stock0 + 1000)
Verificar 'Pedir mas unidades de las que hay: HTTP' '422' $r.Estado
Verificar 'Pedir mas unidades de las que hay: el mensaje dice cuanto hay' 'True' ([bool]($r.Json.detail -like "Existencias insuficientes*disponible $stock0*"))

# ---------------------------------------------------------------- flujo completo: crear, sacar, entregar
Write-Host "`n== Flujo integrado: crear -> salir de bodega -> entregar ==" -ForegroundColor Cyan
$r = NuevoDespacho $coord 5
$d1 = $r.Json
Verificar 'Crear despacho: HTTP' '201' $r.Estado
Verificar 'Crear despacho: queda PENDIENTE' 'PENDIENTE' $d1.estado
Verificar 'Crear despacho: todavia no mueve inventario' $stock0 (Stock $aux 1 1)

$r = Llamar 'POST' "$Despachos/api/despachos/$($d1.id)/salida" $aux
Verificar 'Dar salida (auxiliar): HTTP' '200' $r.Estado
Verificar 'Dar salida: pasa a EN_RUTA' 'EN_RUTA' $r.Json.estado
Verificar 'Dar salida: el inventario baja 5 unidades (leido en inventario)' ($stock0 - 5) (Stock $aux 1 1)

$r = Llamar 'POST' "$Despachos/api/despachos/$($d1.id)/salida" $aux
Verificar 'Repetir "dar salida": sigue EN_RUTA, sin error' 'EN_RUTA' $r.Json.estado
Verificar 'Repetir "dar salida": NO se descuenta dos veces' ($stock0 - 5) (Stock $aux 1 1)

$r = Llamar 'POST' "$Despachos/api/despachos/$($d1.id)/entrega" $transp '{"nota":"Recibio el encargado"}'
Verificar 'Entregar (transportador): ENTREGADO' 'ENTREGADO' $r.Json.estado
Verificar 'Entregar: el inventario no cambia' ($stock0 - 5) (Stock $aux 1 1)

$r = Llamar 'GET' "$Despachos/api/despachos/$($d1.id)" $transp
Verificar 'El transportador ve el historial completo' 'True' ([bool]($r.Json.seguimiento.Count -ge 3))

# ---------------------------------------------------------------- devolucion y cancelacion
Write-Host "`n== Devolucion y cancelacion ==" -ForegroundColor Cyan
$stock1 = Stock $aux 1 1
$d2 = (NuevoDespacho $coord 3).Json
$null = Llamar 'POST' "$Despachos/api/despachos/$($d2.id)/salida" $aux
Verificar 'Segundo despacho en ruta: el inventario baja 3' ($stock1 - 3) (Stock $aux 1 1)

$r = Llamar 'POST' "$Despachos/api/despachos/$($d2.id)/devolucion" $transp '{}'
Verificar 'Devolver sin explicar el motivo se rechaza' '422' $r.Estado

$r = Llamar 'POST' "$Despachos/api/despachos/$($d2.id)/devolucion" $transp '{"nota":"El cliente cerro el local"}'
Verificar 'Devolver con motivo: DEVUELTO' 'DEVUELTO' $r.Json.estado
Verificar 'Devolver: la mercancia vuelve a la bodega' $stock1 (Stock $aux 1 1)

$d3 = (NuevoDespacho $coord 2).Json
$r = Llamar 'POST' "$Despachos/api/despachos/$($d3.id)/cancelacion" $coord '{"nota":"Pedido duplicado"}'
Verificar 'Cancelar un despacho pendiente: CANCELADO' 'CANCELADO' $r.Json.estado
Verificar 'Cancelar: el inventario no cambia' $stock1 (Stock $aux 1 1)

$d4 = (NuevoDespacho $coord 1).Json
$null = Llamar 'POST' "$Despachos/api/despachos/$($d4.id)/salida" $aux
$r = Llamar 'POST' "$Despachos/api/despachos/$($d4.id)/cancelacion" $coord '{}'
Verificar 'No se puede cancelar un despacho que ya salio: HTTP' '422' $r.Estado
$null = Llamar 'POST' "$Despachos/api/despachos/$($d4.id)/devolucion" $transp '{"nota":"Limpieza de la prueba"}'

$r = Llamar 'GET' "$Despachos/api/despachos/resumen" $coord
$lista = Llamar 'GET' "$Despachos/api/despachos" $coord
Verificar 'El resumen cuenta lo mismo que la lista' @($lista.Json).Count $r.Json.total

# ---------------------------------------------------------------- falla parcial
if ($SinFalla) {
    Write-Host "`n== Falla parcial: omitida (-SinFalla) ==" -ForegroundColor Yellow
}
else {
    Write-Host "`n== Falla parcial: inventario se apaga a mitad del flujo ==" -ForegroundColor Cyan
    $stock2 = Stock $aux 1 1
    $d5 = (NuevoDespacho $coord 4).Json

    $null = & (Join-Path $PSScriptRoot 'detener-todo.ps1') -Apps inventario
    Start-Sleep -Seconds 2

    $r = Llamar 'POST' "$Despachos/api/despachos/$($d5.id)/salida" $aux
    Verificar 'Con inventario apagado, dar salida responde 503' '503' $r.Estado
    Verificar 'El error explica que el servicio no esta disponible' 'SERVICIO_NO_DISPONIBLE' $r.Json.codigo
    $r = Llamar 'GET' "$Despachos/api/despachos/$($d5.id)" $coord
    Verificar 'El despacho no cambio: sigue PENDIENTE' 'PENDIENTE' $r.Json.estado
    Verificar 'El despacho no queda "a medias" (se sabe que la orden nunca llego)' 'True' ($null -eq $r.Json.pendienteConfirmar)

    $null = & (Join-Path $PSScriptRoot 'iniciar-todo.ps1') -Apps inventario -Oculto

    $r = Llamar 'POST' "$Despachos/api/despachos/$($d5.id)/salida" $aux
    Verificar 'Con inventario de vuelta, repetir la orden funciona: EN_RUTA' 'EN_RUTA' $r.Json.estado
    Verificar 'La mercancia se desconto UNA sola vez' ($stock2 - 4) (Stock $aux 1 1)

    $null = Llamar 'POST' "$Despachos/api/despachos/$($d5.id)/devolucion" $transp '{"nota":"Limpieza de la prueba"}'
    Verificar 'Limpieza: el stock vuelve al valor de antes de la falla' $stock2 (Stock $aux 1 1)

    Write-Host '  (La falla por tiempo de espera agotado, donde no se sabe si inventario alcanzo a actuar, se prueba' -ForegroundColor DarkGray
    Write-Host '   con las pruebas automaticas de despachos-service: FallasParcialesApiTest.)' -ForegroundColor DarkGray
}

# ---------------------------------------------------------------- resumen
Write-Host "`n== Resultados ==" -ForegroundColor Cyan
$resultados | Format-Table -AutoSize -Wrap
$fallas = @($resultados | Where-Object { $_.Resultado -ne 'OK' }).Count
if ($fallas -eq 0) {
    Write-Host ("Las {0} comprobaciones coincidieron con lo esperado." -f $resultados.Count) -ForegroundColor Green
    exit 0
}
Write-Host ("{0} de {1} comprobaciones NO coincidieron." -f $fallas, $resultados.Count) -ForegroundColor Red
exit 1
