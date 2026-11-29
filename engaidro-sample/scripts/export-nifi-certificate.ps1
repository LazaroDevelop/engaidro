<#
.SYNOPSIS
    Saves the TLS certificate of a running NiFi as a PEM file, so the sample can trust it.

.DESCRIPTION
    NiFi generates a self-signed certificate on first start. This script connects once without validating it
    (only to read it), and writes it to engaidro-sample/config/nifi.pem, which the "local" profile uses as the
    trust store of the "nifi" SSL bundle. Compare the printed fingerprint with the one shown by your browser if
    you want to be sure you trust the right server.

.EXAMPLE
    ./engaidro-sample/scripts/export-nifi-certificate.ps1
    ./engaidro-sample/scripts/export-nifi-certificate.ps1 -NifiHost nifi.example.com -Port 9443
#>
param(
    [string] $NifiHost = 'localhost',
    [int] $Port = 8443,
    [string] $OutFile = (Join-Path $PSScriptRoot '..\config\nifi.pem')
)

$ErrorActionPreference = 'Stop'

$acceptAny = [System.Net.Security.RemoteCertificateValidationCallback] { param($s, $c, $chain, $errors) $true }
$tcp = [System.Net.Sockets.TcpClient]::new($NifiHost, $Port)
try {
    $ssl = [System.Net.Security.SslStream]::new($tcp.GetStream(), $false, $acceptAny)
    $ssl.AuthenticateAsClient($NifiHost)
    $certificate = [System.Security.Cryptography.X509Certificates.X509Certificate2]::new($ssl.RemoteCertificate)
}
finally {
    $tcp.Dispose()
}

# PEM uses 64-character lines
$base64 = [Convert]::ToBase64String($certificate.RawData)
$lines = for ($i = 0; $i -lt $base64.Length; $i += 64) { $base64.Substring($i, [Math]::Min(64, $base64.Length - $i)) }
$pem = "-----BEGIN CERTIFICATE-----`n$($lines -join "`n")`n-----END CERTIFICATE-----`n"

# Resolve relative paths against the PowerShell location (not the .NET process directory)
$target = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($OutFile)
New-Item -ItemType Directory -Force -Path (Split-Path $target) | Out-Null
[System.IO.File]::WriteAllText($target, $pem, [System.Text.Encoding]::ASCII)

Write-Host "Saved $($certificate.Subject) to $target"
Write-Host "SHA-256 fingerprint: $($certificate.GetCertHashString([System.Security.Cryptography.HashAlgorithmName]::SHA256))"
