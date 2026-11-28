# Compila o projeto e abre uma janela do PowerShell para cada nó listado em nos.txt
param([int]$Geracoes = 30000)

# 1 - Java e compilação
Set-Location $PSScriptRoot
. .\java.ps1
.\mvnw.cmd -q package
if ($LASTEXITCODE -ne 0) {
    Write-Host "Erro na compilação"
    exit 1
}

# 2 - Um processo por nó
$linhas = Get-Content nos.txt | Where-Object { $_.Trim() -ne "" -and -not $_.StartsWith("#") }
foreach ($linha in $linhas) {
    $id = ($linha.Trim() -split "\s+")[0]
    $comando = "`$Host.UI.RawUI.WindowTitle = 'No $id'; & '$java' -Dgeracoes=$Geracoes -jar target/jobshop-distribuido.jar $id"
    Start-Process powershell -WorkingDirectory $PSScriptRoot -ArgumentList "-NoExit", "-Command", $comando
}
