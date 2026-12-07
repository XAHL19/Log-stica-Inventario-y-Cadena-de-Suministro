<#
.SYNOPSIS
    Detiene el portal y los microservicios (todos o solo los que indique).

.DESCRIPTION
    Para cada aplicacion busca el proceso que escucha en su puerto y lo cierra junto con sus hijos;
    tambien cierra la consola que la lanzo. En una consola abierta a mano basta con Ctrl+C.

.PARAMETER Apps
    Cuales detener: usuarios, catalogo, inventario, despachos, portal. Por defecto, todas.

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File .\scripts\detener-todo.ps1
    powershell -ExecutionPolicy Bypass -File .\scripts\detener-todo.ps1 -Apps inventario     # simula una caida
#>
param(
    [string[]] $Apps = @('portal', 'despachos', 'inventario', 'catalogo', 'usuarios')
)

$puertos = @{ usuarios = 8091; catalogo = 8092; inventario = 8093; despachos = 8094; portal = 8090 }

# Con "powershell -File ... -Apps usuarios,portal" la lista llega como un solo texto: se separa por comas.
$Apps = @($Apps | ForEach-Object { $_ -split ',' } | ForEach-Object { $_.Trim().ToLowerInvariant() } | Where-Object { $_ })
$desconocidas = @($Apps | Where-Object { -not $puertos.ContainsKey($_) })
if ($desconocidas.Count -gt 0) { throw "Aplicacion desconocida: $($desconocidas -join ', '). Use: $($puertos.Keys -join ', ')" }
$carpetaEjecucion = Join-Path (Split-Path -Parent $PSScriptRoot) '.ejecucion'

# Cierra un proceso y todos los que lanzo. Se hace a traves de cmd para que el aviso "no se encontro el proceso"
# (que taskkill da si el proceso ya se cerro mientras tanto, algo normal aqui) no aparezca como error ni cambie
# el codigo de salida del script.
function Cerrar-Arbol([int] $idProceso) {
    $null = & cmd.exe /c "taskkill.exe /PID $idProceso /T /F >nul 2>&1"
}

foreach ($nombre in $Apps) {
    $detenida = $false
    # 1) el proceso Java que escucha en el puerto de la aplicacion
    $escuchas = Get-NetTCPConnection -State Listen -LocalPort $puertos[$nombre] -ErrorAction SilentlyContinue
    foreach ($e in $escuchas) {
        Cerrar-Arbol $e.OwningProcess
        $detenida = $true
    }
    # 2) la consola (PowerShell) que la lanzo, si quedo abierta
    $archivoPid = Join-Path $carpetaEjecucion "$nombre.pid"
    if (Test-Path $archivoPid) {
        $idConsola = [int](Get-Content $archivoPid)
        if (Get-Process -Id $idConsola -ErrorAction SilentlyContinue) { Cerrar-Arbol $idConsola }
        Remove-Item $archivoPid -Force
    }
    if ($detenida) { Write-Host "[$nombre] detenida (puerto $($puertos[$nombre]))" }
    else { Write-Host "[$nombre] no estaba en marcha" }
}
exit 0
