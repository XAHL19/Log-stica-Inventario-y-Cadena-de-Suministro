<#
.SYNOPSIS
    Crea los esquemas, las cuentas y las tablas de los microservicios en MariaDB y carga los datos ficticios.

.DESCRIPTION
    Ejecuta, con el usuario administrador (root) de MariaDB y en este orden:
      1. sql/00_cuentas_y_bases.sql        un esquema y una cuenta por servicio
      2. sql/<servicio>/01_esquema.sql      las tablas que POSEE cada servicio
      3. sql/<servicio>/02_datos_demo.sql   datos de demostracion (se omite con -SinDatosDemo)

    Es repetible: se puede ejecutar varias veces sin duplicar datos. Con -Recrear borra primero
    los cuatro esquemas (se pierden sus datos) y los deja como nuevos.

    Conexion: lee DB_HOST, DB_PORT, DB_ROOT_USUARIO y DB_ROOT_CLAVE del archivo .env de la raiz
    (ver .env.example). Si no hay clave, la pide por pantalla. La clave solo se pasa al cliente
    de MariaDB por una variable de entorno de este proceso; no se escribe en ningun archivo.

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File .\scripts\preparar-bases.ps1
    powershell -ExecutionPolicy Bypass -File .\scripts\preparar-bases.ps1 -Recrear
#>
param(
    [switch] $Recrear,
    [switch] $SinDatosDemo,
    [string[]] $Servicios = @('usuarios', 'catalogo', 'inventario', 'despachos')
)

$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent $PSScriptRoot

# ---------------------------------------------------------------- configuracion (.env)
$config = @{}
$archivoEnv = Join-Path $raiz '.env'
if (Test-Path $archivoEnv) {
    foreach ($linea in Get-Content $archivoEnv) {
        if ($linea -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$' -and -not $linea.TrimStart().StartsWith('#')) {
            $config[$Matches[1]] = $Matches[2].Trim()
        }
    }
}
function Get-Valor([string] $nombre, [string] $porDefecto) {
    if ($config.ContainsKey($nombre) -and $config[$nombre]) { return $config[$nombre] }
    $deEntorno = [Environment]::GetEnvironmentVariable($nombre)
    if ($deEntorno) { return $deEntorno }
    return $porDefecto
}
$hostDb = Get-Valor 'DB_HOST' '127.0.0.1'
$puerto = Get-Valor 'DB_PORT' '3306'
$usuario = Get-Valor 'DB_ROOT_USUARIO' 'root'
$clave = Get-Valor 'DB_ROOT_CLAVE' ''
if (-not $clave) {
    $segura = Read-Host "Clave de '$usuario' en MariaDB ($hostDb`:$puerto)" -AsSecureString
    $clave = [System.Net.NetworkCredential]::new('', $segura).Password
}

# ---------------------------------------------------------------- cliente de MariaDB
function Get-ClienteSql {
    foreach ($nombre in 'mariadb', 'mysql') {
        $comando = Get-Command $nombre -ErrorAction SilentlyContinue
        if ($comando) { return $comando.Source }
    }
    $buscar = @('C:\Program Files\MariaDB*\bin\mariadb.exe', 'C:\Program Files\MySQL\*\bin\mysql.exe', 'C:\xampp\mysql\bin\mysql.exe')
    foreach ($patron in $buscar) {
        $encontrado = Get-ChildItem $patron -ErrorAction SilentlyContinue | Select-Object -First 1
        if ($encontrado) { return $encontrado.FullName }
    }
    throw 'No encontre el cliente de MariaDB (mariadb.exe). Agreguelo al PATH o instale MariaDB.'
}
$cliente = Get-ClienteSql
Write-Host "Cliente SQL : $cliente"
Write-Host "Servidor    : $hostDb`:$puerto  (usuario $usuario)"

# ---------------------------------------------------------------- ejecucion
$env:MYSQL_PWD = $clave   # variable de entorno solo de este proceso
$argumentosBase = @("--host=$hostDb", "--port=$puerto", "--user=$usuario", '--default-character-set=utf8mb4')

function Invoke-ArchivoSql([string] $archivo) {
    $salida = [System.IO.Path]::GetTempFileName()
    $errores = [System.IO.Path]::GetTempFileName()
    try {
        $p = Start-Process -FilePath $cliente -ArgumentList $argumentosBase -RedirectStandardInput $archivo `
            -RedirectStandardOutput $salida -RedirectStandardError $errores -Wait -PassThru -NoNewWindow
        if ($p.ExitCode -ne 0) {
            throw "Fallo $archivo :`n$(Get-Content $errores -Raw)"
        }
        Write-Host ("  OK  " + (Resolve-Path -Relative $archivo))
    }
    finally { Remove-Item $salida, $errores -Force -ErrorAction SilentlyContinue }
}

function Invoke-ConsultaSql([string] $sql) {
    & $cliente @argumentosBase --table --execute=$sql
    if ($LASTEXITCODE -ne 0) { throw "Fallo la consulta: $sql" }
}

Push-Location $raiz
try {
    if ($Recrear) {
        Write-Host 'Recreando: se borran los cuatro esquemas de los servicios...'
        Invoke-ConsultaSql 'DROP DATABASE IF EXISTS logistica_usuarios; DROP DATABASE IF EXISTS logistica_catalogo; DROP DATABASE IF EXISTS logistica_inventario; DROP DATABASE IF EXISTS logistica_despachos;'
    }

    Write-Host 'Paso 0: esquemas y cuentas'
    Invoke-ArchivoSql (Join-Path $raiz 'sql\00_cuentas_y_bases.sql')

    foreach ($servicio in $Servicios) {
        $carpeta = Join-Path $raiz "sql\$servicio"
        $esquema = Join-Path $carpeta '01_esquema.sql'
        if (-not (Test-Path $esquema)) { Write-Warning "No hay sql\$servicio\01_esquema.sql; se omite $servicio"; continue }
        Write-Host "Servicio ${servicio}: tablas y datos"
        Invoke-ArchivoSql $esquema
        $datos = Join-Path $carpeta '02_datos_demo.sql'
        if ((-not $SinDatosDemo) -and (Test-Path $datos)) { Invoke-ArchivoSql $datos }
    }

    Write-Host ''
    Write-Host 'Tablas por esquema:'
    Invoke-ConsultaSql "SELECT table_schema AS esquema, COUNT(*) AS tablas FROM information_schema.tables WHERE table_schema LIKE 'logistica\_%' GROUP BY table_schema ORDER BY table_schema;"
}
finally {
    Pop-Location
    Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
}
