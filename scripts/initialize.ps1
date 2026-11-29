$ErrorActionPreference = 'Stop'
$path = Join-Path (Split-Path $PSScriptRoot -Parent) '.env'
if (Test-Path $path) { Write-Host '.env ya existe; se conserva.'; exit 0 }
$keys = @('DB_PASSWORD','RABBITMQ_PASSWORD','RABBITMQ_COOKIE','KC_ADMIN_PASSWORD','DEMO_ADMIN_PASSWORD','DEMO_CLIENT_PASSWORD')
$lines = foreach ($key in $keys) {
 $bytes = New-Object byte[] 18
 $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
 $rng.GetBytes($bytes); $rng.Dispose()
 $value = [BitConverter]::ToString($bytes).Replace('-', '').ToLowerInvariant()
 "$key=$value"
}
[System.IO.File]::WriteAllLines($path, $lines, (New-Object System.Text.UTF8Encoding($false)))
Write-Host 'Configuración creada. Consulta .env localmente para las claves de acceso.'
