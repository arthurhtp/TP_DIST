# Encontra um Java 21 ou mais novo e guarda o caminho em $java (usado pelos outros scripts .ps1)

# Procura primeiro no JAVA_HOME e depois em todos os java do PATH
$candidatos = @()
if ($env:JAVA_HOME) {
    $candidatos += Join-Path $env:JAVA_HOME "bin\java.exe"
}
$candidatos += (Get-Command java.exe -All -ErrorAction SilentlyContinue).Source

$java = $candidatos |
    Where-Object { $_ -and (Test-Path $_) -and (Get-Item $_).VersionInfo.FileMajorPart -ge 21 } |
    Select-Object -First 1

if (-not $java) {
    Write-Host "Java 21 ou mais novo não encontrado. Instale o JDK 21 ou aponte JAVA_HOME para ele."
    exit 1
}

# O Maven Wrapper precisa usar o mesmo Java
$env:JAVA_HOME = Split-Path (Split-Path $java)
