# Funcoes comuns dos scripts iniciar.ps1, parar.ps1 e status.ps1 (carregado com ". .\comum.ps1").
# Tudo e relativo a esta pasta. Nao depende de IntelliJ, Maven, Docker, Node, Python, XAMPP nem de caminhos fixos.

$script:Raiz = $PSScriptRoot
$script:ArquivoConfig = Join-Path $Raiz 'configuracao.env'
$script:ArquivoPids = Join-Path $Raiz 'dados\processos.json'

function Ler-Configuracao {
    # Le linhas CHAVE=VALOR (ignora linhas vazias e comentarios #). O valor pode conter "=".
    if (-not (Test-Path $script:ArquivoConfig)) { throw "Arquivo de configuracao nao encontrado: $script:ArquivoConfig" }
    $cfg = [ordered]@{}
    foreach ($linha in Get-Content $script:ArquivoConfig -Encoding UTF8) {
        $l = $linha.Trim()
        if ($l -eq '' -or $l.StartsWith('#')) { continue }
        $i = $l.IndexOf('=')
        if ($i -lt 1) { continue }
        $valor = $l.Substring($i + 1).Trim()
        if ($valor.Length -ge 2 -and (($valor.StartsWith('"') -and $valor.EndsWith('"')) -or ($valor.StartsWith("'") -and $valor.EndsWith("'")))) {
            $valor = $valor.Substring(1, $valor.Length - 2)
        }
        $cfg[$l.Substring(0, $i).Trim()] = $valor
    }
    return $cfg
}

function Obter($cfg, [string]$chave, [string]$padrao = '') {
    if ($cfg.Contains($chave) -and $cfg[$chave] -ne '') { return $cfg[$chave] }
    return $padrao
}

function Porta-Ocupada([int]$porta) {
    [bool](Get-NetTCPConnection -State Listen -LocalPort $porta -ErrorAction SilentlyContinue)
}

function Testar-Tcp([string]$servidor, [int]$porta, [int]$timeoutMs = 3000) {
    try {
        $c = New-Object Net.Sockets.TcpClient
        $r = $c.BeginConnect($servidor, $porta, $null, $null)
        $ok = $r.AsyncWaitHandle.WaitOne($timeoutMs) -and $c.Connected
        $c.Close()
        return $ok
    } catch { return $false }
}

function Localizar-Java($cfg) {
    $exe = Obter $cfg 'JAVA_EXE'
    if (-not $exe -and $env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin\java.exe'))) { $exe = Join-Path $env:JAVA_HOME 'bin\java.exe' }
    if (-not $exe) { $cmd = Get-Command java -ErrorAction SilentlyContinue; if ($cmd) { $exe = $cmd.Source } }
    if (-not $exe) { throw 'Java nao encontrado. Instale o Java 17 ou superior, ou informe JAVA_EXE em configuracao.env.' }
    $saida = (& cmd /c "`"$exe`" -version 2>&1" | Select-Object -First 1)
    if ($saida -notmatch '"(\d+)(?:\.(\d+))?') { throw "Nao foi possivel ler a versao do Java ($exe): $saida" }
    $maior = [int]$Matches[1]; if ($maior -eq 1) { $maior = [int]$Matches[2] }
    if ($maior -lt 17) { throw "Java $maior encontrado em $exe. Os JARs exigem Java 17 ou superior." }
    return [pscustomobject]@{ Exe = $exe; Versao = $maior; Texto = $saida }
}

function Ler-Processos {
    if (-not (Test-Path $script:ArquivoPids)) { return @() }
    return @(Get-Content $script:ArquivoPids -Raw | ConvertFrom-Json)
}

function Esta-Vivo($processoPid) { [bool](Get-Process -Id $processoPid -ErrorAction SilentlyContinue) }

function Http-Status([string]$url) {
    try { return [int](Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 5).StatusCode }
    catch { if ($_.Exception.Response) { return [int]$_.Exception.Response.StatusCode } else { return 0 } }
}
