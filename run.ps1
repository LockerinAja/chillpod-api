
$ErrorActionPreference = "Stop"

Set-Location $PSScriptRoot

$envFile = Join-Path $PSScriptRoot ".env"

if (-not (Test-Path $envFile)) {
    throw "File .env tidak ditemukan: $envFile"
}

# Daftar variabel yang diizinkan
$allowedVariables = @(
    "SERVER_PORT",
    "DB_URL",
    "DB_USERNAME",
    "DB_PASSWORD"
)

# Baca .env dan simpan ke Windows User Environment
foreach ($line in Get-Content $envFile) {
    $line = $line.Trim()

    if ([string]::IsNullOrWhiteSpace($line) -or $line.StartsWith("#")) {
        continue
    }

    $parts = $line -split "=", 2

    if ($parts.Count -ne 2) {
        throw "Format .env tidak valid."
    }

    $name = $parts[0].Trim()
    $value = $parts[1].Trim()

    if ($name -notin $allowedVariables) {
        throw "Variabel tidak diizinkan atau tidak dikenal: $name"
    }

    # Hapus tanda kutip pembungkus
    if (
        $value.Length -ge 2 -and
        (
            ($value.StartsWith('"') -and $value.EndsWith('"')) -or
            ($value.StartsWith("'") -and $value.EndsWith("'"))
        )
    ) {
        $value = $value.Substring(1, $value.Length - 2)
    }

    # Simpan secara persisten untuk akun Windows saat ini
    [Environment]::SetEnvironmentVariable(
        $name,
        $value,
        [EnvironmentVariableTarget]::User
    )

    # Perbarui environment pada proses PowerShell saat ini
    Set-Item -Path "Env:$name" -Value $value
}

# Validasi konfigurasi wajib
foreach ($name in @("DB_URL", "DB_USERNAME", "DB_PASSWORD")) {
    if ([string]::IsNullOrWhiteSpace(
        [Environment]::GetEnvironmentVariable($name, "Process")
    )) {
        throw "Variabel $name belum diisi."
    }
}

Write-Host "Environment variables tersimpan pada scope User."
Write-Host "DB_URL tersedia: $([bool]$env:DB_URL)"
Write-Host "DB_USERNAME tersedia: $([bool]$env:DB_USERNAME)"
Write-Host "DB_PASSWORD tersedia: $([bool]$env:DB_PASSWORD)"
Write-Host "Menjalankan Spring Boot..."

# Jalankan Spring Boot menggunakan Maven Wrapper
.\mvnw.cmd spring-boot:run