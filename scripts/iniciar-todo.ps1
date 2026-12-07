<#
.SYNOPSIS
    Arranca el portal y los microservicios, cada uno en su propia consola de PowerShell.

.DESCRIPTION
    Orden de arranque (cada aplicacion espera a que la anterior responda en /actuator/health):
      1. usuarios-service    8091   no depende de nadie
      2. catalogo-service    8092   no depende de otros servicios
      3. inventario-service  8093   consulta a catalogo (productos, proveedores, clientes)
      4. despachos-service   8094   consulta a usuarios, catalogo e inventario
      5. portal-web          8090   consume las APIs de los cuatro

    Cada aplicacion se compila y arranca con su propio Maven Wrapper (mvnw spring-boot:run).
    La primera vez Maven descarga dependencias y tarda mas.

    Variables de entorno que reparte a las aplicaciones (desde el archivo .env de la raiz o del entorno):
      DB_HOST, DB_PORT   donde corre MariaDB (por defecto localhost:3306)
      JWT_SECRETO        clave compartida para firmar y verificar los tokens (opcional)

.PARAMETER Apps
    Cuales arrancar: usuarios, catalogo, inventario, despachos, portal. Por defecto, todas.
    Sirve tambien para volver a levantar una sola despues de detenerla.

.PARAMETER Oculto
    No abre consolas: guarda la salida de cada aplicacion en .ejecucion\<app>.log (para pruebas automaticas).

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File .\scripts\iniciar-todo.ps1
    powershell -ExecutionPolicy Bypass -File .\scripts\iniciar-todo.ps1 -Apps inventario
#>
param(
    [string[]] $Apps = @('usuarios', 'catalogo', 'inventario', 'despachos', 'portal'),
    [switch] $Oculto,
    [int] $EsperaMaximaSegundos = 180
)

$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent $PSScriptRoot

# Con "powershell -File ... -Apps usuarios,portal" la lista llega como UN solo texto: se separa por comas
# y se valida a mano (un ValidateSet rechazaria el texto completo).
$Apps = @($Apps | ForEach-Object { $_ -split ',' } | ForEach-Object { $_.Trim().ToLowerInvariant() } | Where-Object { $_ })
$appsValidas = 'usuarios', 'catalogo', 'inventario', 'despachos', 'portal'
$desconocidas = @($Apps | Where-Object { $appsValidas -notcontains $_ })
if ($desconocidas.Count -gt 0) { throw "Aplicacion desconocida: $($desconocidas -join ', '). Use: $($appsValidas -join ', ')" }
$catalogoApps = [ordered]@{
    usuarios   = @{ Carpeta = 'usuarios-service';   Puerto = 8091 }
    catalogo   = @{ Carpeta = 'catalogo-service';   Puerto = 8092 }
    inventario = @{ Carpeta = 'inventario-service'; Puerto = 8093 }
    despachos  = @{ Carpeta = 'despachos-service';  Puerto = 8094 }
    portal     = @{ Carpeta = 'portal-web';         Puerto = 8090 }
}

# ---------------------------------------------------------------- variables de entorno desde .env
$archivoEnv = Join-Path $raiz '.env'
if (Test-Path $archivoEnv) {
    foreach ($linea in Get-Content $archivoEnv) {
        if ($linea -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$' -and -not $linea.TrimStart().StartsWith('#')) {
            # Las claves de administrador no hacen falta en las aplicaciones: no se les entregan.
            if ($Matches[1] -notlike 'DB_ROOT_*') { Set-Item -Path "Env:$($Matches[1])" -Value $Matches[2].Trim() }
        }
    }
}
# Si el entorno trae datos de otra aplicacion Spring (por ejemplo el monolito), no deben pisar la configuracion.
Remove-Item Env:SPRING_DATASOURCE_URL, Env:SPRING_DATASOURCE_USERNAME, Env:SPRING_DATASOURCE_PASSWORD -ErrorAction SilentlyContinue

$carpetaEjecucion = Join-Path $raiz '.ejecucion'
New-Item -ItemType Directory -Force -Path $carpetaEjecucion | Out-Null

function Test-AppViva([int] $puerto) {
    try {
        $r = Invoke-WebRequest -Uri "http://localhost:$puerto/actuator/health" -UseBasicParsing -TimeoutSec 2
        # PowerShell 7 entrega bytes (no texto) con el tipo de contenido de Actuator; se convierte a texto.
        $texto = if ($r.Content -is [byte[]]) { [System.Text.Encoding]::UTF8.GetString($r.Content) } else { [string]$r.Content }
        return ($r.StatusCode -eq 200 -and $texto -match '"status"\s*:\s*"UP"')
    }
    catch { return $false }
}

foreach ($nombre in $catalogoApps.Keys) {
    if ($Apps -notcontains $nombre) { continue }
    $carpeta = Join-Path $raiz $catalogoApps[$nombre].Carpeta
    $puerto = $catalogoApps[$nombre].Puerto

    if (Test-AppViva $puerto) { Write-Host "[$nombre] ya estaba en marcha en el puerto $puerto"; continue }
    if (Get-NetTCPConnection -State Listen -LocalPort $puerto -ErrorAction SilentlyContinue) {
        throw "El puerto $puerto esta ocupado por otro proceso. Detengalo o ejecute scripts\detener-todo.ps1"
    }

    Write-Host "[$nombre] arrancando en el puerto $puerto ..."
    $comando = "`$Host.UI.RawUI.WindowTitle = '$nombre - puerto $puerto'; Set-Location '$carpeta'; .\mvnw.cmd -B spring-boot:run"
    if ($Oculto) {
        $registro = Join-Path $carpetaEjecucion "$nombre.log"
        $registroErr = Join-Path $carpetaEjecucion "$nombre.err.log"
        # La salida se redirige DENTRO de cmd.exe y no con -RedirectStandardOutput de Start-Process: asi la
        # aplicacion no hereda los canales de esta consola y quien llame al script (otro script, una
        # herramienta con tuberias) no se queda esperando hasta que la aplicacion termine.
        $linea = 'powershell -NoProfile -ExecutionPolicy Bypass -Command "' + $comando + '" > "' + $registro + '" 2> "' + $registroErr + '"'
        $proceso = Start-Process -FilePath cmd.exe -WindowStyle Hidden -PassThru -ArgumentList '/c', $linea
    }
    else {
        $proceso = Start-Process -FilePath powershell -PassThru `
            -ArgumentList '-NoProfile', '-NoExit', '-ExecutionPolicy', 'Bypass', '-Command', $comando
    }
    Set-Content -Path (Join-Path $carpetaEjecucion "$nombre.pid") -Value $proceso.Id

    $limite = (Get-Date).AddSeconds($EsperaMaximaSegundos)
    while (-not (Test-AppViva $puerto)) {
        if ($proceso.HasExited) { throw "[$nombre] termino antes de arrancar. Revise su consola o .ejecucion\$nombre.log" }
        if ((Get-Date) -gt $limite) { throw "[$nombre] no respondio en $EsperaMaximaSegundos s. Revise su consola." }
        Start-Sleep -Seconds 2
    }
    Write-Host "[$nombre] LISTA  ->  http://localhost:$puerto"
}

Write-Host ''
Write-Host 'Todo en marcha. Portal: http://localhost:8090   (usuario demo: admin / Demo2026*)'
Write-Host 'Para detener: powershell -ExecutionPolicy Bypass -File .\scripts\detener-todo.ps1'
