# Análise de desempenho: roda o sistema com 1, 2, 4 e 8 nós, várias vezes cada,
# e salva o makespan e o tempo de cada execução em resultados/desempenho.csv
param([int[]]$Quantidades = @(1, 2, 4, 8), [int]$Execucoes = 10, [int]$Geracoes = 30000)

# 1 - Java e compilação
Set-Location $PSScriptRoot
. .\java.ps1
.\mvnw.cmd -q package
if ($LASTEXITCODE -ne 0) {
    Write-Host "Erro na compilação"
    exit 1
}

New-Item -ItemType Directory -Force resultados | Out-Null
$arquivoCsv = "resultados/desempenho.csv"
"nos,execucao,makespan,tempo_ms" | Out-File $arquivoCsv -Encoding ascii

# 2 - Execuções
foreach ($quantidade in $Quantidades) {
    # Arquivo de nós só com a quantidade desta rodada
    $arquivoNos = "resultados/nos_$quantidade.txt"
    $linhas = foreach ($id in 1..$quantidade) { "$id localhost $(50050 + $id)" }
    $linhas | Out-File $arquivoNos -Encoding ascii

    foreach ($execucao in 1..$Execucoes) {
        Remove-Item logs -Recurse -Force -ErrorAction SilentlyContinue
        $processos = foreach ($id in 1..$quantidade) {
            Start-Process $java -ArgumentList "-Dgeracoes=$Geracoes", "-jar", "target/jobshop-distribuido.jar", $id, $arquivoNos -WindowStyle Hidden -PassThru
        }

        # O coordenador é o nó de maior id; espera a linha do resultado final no log dele
        $logCoordenador = "logs/no-$quantidade.log"
        $linhaFinal = $null
        $limite = (Get-Date).AddMinutes(3)
        while (-not $linhaFinal -and (Get-Date) -lt $limite) {
            Start-Sleep -Milliseconds 500
            if (Test-Path $logCoordenador) {
                $linhaFinal = Select-String -Path $logCoordenador -Pattern "RESULTADO FINAL" -CaseSensitive
            }
        }
        $processos | Stop-Process -Force -ErrorAction SilentlyContinue
        Start-Sleep 1

        if (-not $linhaFinal) {
            Write-Host "$quantidade nó(s), execução $($execucao): sem resultado no tempo limite"
            continue
        }

        # Exemplo da linha: RESULTADO FINAL: melhor makespan = 958 (ilha 2), tempo total = 5173 ms
        $linhaFinal.Line -match "makespan = (\d+).*tempo total = (\d+) ms" | Out-Null
        "$quantidade,$execucao,$($Matches[1]),$($Matches[2])" | Out-File $arquivoCsv -Append -Encoding ascii
        Write-Host "$quantidade nó(s), execução $($execucao): makespan $($Matches[1]), $($Matches[2]) ms"
    }
    Remove-Item $arquivoNos
}

# 3 - Resumo por quantidade de nós
$resumo = Import-Csv $arquivoCsv | Group-Object nos | ForEach-Object {
    $makespans = $_.Group | ForEach-Object { [double]$_.makespan }
    $tempos = $_.Group | ForEach-Object { [double]$_.tempo_ms }
    $media = ($makespans | Measure-Object -Average).Average
    $variancia = ($makespans | ForEach-Object { ($_ - $media) * ($_ - $media) } | Measure-Object -Average).Average

    [PSCustomObject]@{
        nos = [int]$_.Name
        execucoes = $_.Count
        makespan_medio = [math]::Round($media, 1)
        desvio_padrao = [math]::Round([math]::Sqrt($variancia), 1)
        melhor_makespan = ($makespans | Measure-Object -Minimum).Minimum
        tempo_medio_ms = [math]::Round(($tempos | Measure-Object -Average).Average)
    }
} | Sort-Object nos

$resumo | Export-Csv "resultados/resumo.csv" -NoTypeInformation -Encoding ascii
$resumo | Format-Table -AutoSize
