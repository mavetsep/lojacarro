<#
  Valida a simulacao local (JARs + MySQL + RabbitMQ) pela API, como o navegador faria.
  Rode DEPOIS de "simulacao-local.ps1 iniciar". Cada linha mostra OK ou FALHA.
    .\deploy\validar-simulacao.ps1
#>
param(
    [string]$Pasta = 'D:\Simulacao-LojaCarro',
    [string]$Api = 'http://127.0.0.1:8080',
    [string]$Logs = 'http://127.0.0.1:8081',
    [string]$Origem = 'http://127.0.0.1:5180',
    [string]$ConfigEnv = ''   # configuracao.env do pacote Windows (le ADMIN_EMAIL/ADMIN_PASSWORD dela)
)
$ErrorActionPreference = 'Stop'
if ($ConfigEnv) {
    foreach ($l in Get-Content $ConfigEnv -Encoding UTF8) {
        $l = $l.Trim(); $i = $l.IndexOf('=')
        if ($l -and -not $l.StartsWith('#') -and $i -gt 0) { Set-Item -Path ('Env:' + $l.Substring(0, $i).Trim()) -Value $l.Substring($i + 1).Trim() }
    }
} else { . (Join-Path $Pasta 'ambiente.local.ps1') }
$falhas = 0
function Resultado($nome, $ok, $detalhe = '') {
    if ($ok) { Write-Host ("OK     {0} {1}" -f $nome, $detalhe) -ForegroundColor Green }
    else { Write-Host ("FALHA  {0} {1}" -f $nome, $detalhe) -ForegroundColor Red; $script:falhas++ }
}
function Chamar($metodo, $url, $corpo = $null, $token = $null, $origem = $null) {
    $h = @{}
    if ($token) { $h['Authorization'] = "Bearer $token" }
    if ($origem) { $h['Origin'] = $origem }
    try {
        $p = @{ Method = $metodo; Uri = $url; Headers = $h; UseBasicParsing = $true }
        if ($corpo) { $p.Body = ($corpo | ConvertTo-Json); $p.ContentType = 'application/json' }
        $r = Invoke-WebRequest @p
        return [pscustomobject]@{ Status = [int]$r.StatusCode; Corpo = $(if ($r.Content) { try { $r.Content | ConvertFrom-Json } catch { $null } }); Cabecalhos = $r.Headers }
    } catch {
        $resp = $_.Exception.Response
        if (-not $resp) { throw }
        return [pscustomobject]@{ Status = [int]$resp.StatusCode; Corpo = $null; Cabecalhos = $resp.Headers }
    }
}
$sufixo = Get-Date -Format 'HHmmss'
$senha = 'SenhaCliente123'
$emailCliente = "cliente$sufixo@teste.local"
$emailCliente2 = "outro$sufixo@teste.local"

# 6-8 cadastro e login
$r = Chamar POST "$Api/auth/register" @{ nome = "Cliente $sufixo"; email = $emailCliente; senha = $senha } -origem $Origem
Resultado 'Cadastro de cliente' ($r.Status -eq 201) "(status $($r.Status))"
$r = Chamar POST "$Api/auth/register" @{ nome = "Outro $sufixo"; email = $emailCliente2; senha = $senha }
$tokenCliente = (Chamar POST "$Api/auth/login" @{ email = $emailCliente; senha = $senha }).Corpo.token
Resultado 'Login de cliente' ([bool]$tokenCliente)
$tokenCliente2 = (Chamar POST "$Api/auth/login" @{ email = $emailCliente2; senha = $senha }).Corpo.token
$tokenAdmin = (Chamar POST "$Api/auth/login" @{ email = $env:ADMIN_EMAIL; senha = $env:ADMIN_PASSWORD } -origem $Origem).Corpo.token
Resultado 'Login do administrador' ([bool]$tokenAdmin)

# 9-12 veiculo e foto
$carro = Chamar POST "$Api/carros" @{ marca = 'Fiat'; modelo = "Sim$sufixo"; anoFabricacao = 2022; anoModelo = 2022; cor = 'Azul'; quilometragem = 1000; combustivel = 'FLEX'; cambio = 'MANUAL'; preco = 55000; descricao = 'Simulacao'; status = 'DISPONIVEL' } $tokenAdmin
Resultado 'Cadastro de veiculo' ($carro.Status -eq 201) "(status $($carro.Status))"
$idCarro = $carro.Corpo.id
Add-Type -AssemblyName System.Drawing
$png = Join-Path $env:TEMP "foto-sim-$sufixo.png"
$bmp = New-Object Drawing.Bitmap 200, 120; $g = [Drawing.Graphics]::FromImage($bmp); $g.Clear([Drawing.Color]::SteelBlue); $g.Dispose(); $bmp.Save($png, [Drawing.Imaging.ImageFormat]::Png); $bmp.Dispose()
$up = & curl.exe -s -o NUL -w '%{http_code}' -X POST "$Api/carros/$idCarro/foto" -H "Authorization: Bearer $tokenAdmin" -F "arquivo=@$png;type=image/png"
Resultado 'Upload de fotografia' ($up -eq '200') "(status $up)"
$foto = Invoke-WebRequest "$Api/carros/$idCarro/foto" -UseBasicParsing
Resultado 'Visualizacao da fotografia' ($foto.StatusCode -eq 200 -and $foto.Headers['Content-Type'] -like 'image/*') "($($foto.Headers['Content-Type']), $($foto.RawContentLength) bytes)"
Remove-Item $png -ErrorAction SilentlyContinue
$ed = Chamar PUT "$Api/carros/$idCarro" @{ marca = 'Fiat'; modelo = "Sim$sufixo"; anoFabricacao = 2022; anoModelo = 2022; cor = 'Vermelho'; quilometragem = 1500; combustivel = 'FLEX'; cambio = 'MANUAL'; preco = 56000; descricao = 'Editado'; status = 'DISPONIVEL' } $tokenAdmin
Resultado 'Edicao de veiculo' ($ed.Status -eq 200 -and $ed.Corpo.cor -eq 'Vermelho') "(status $($ed.Status))"

# 13-16 test drive
$dia = (Get-Date).AddDays(3); while ($dia.DayOfWeek -eq 'Sunday') { $dia = $dia.AddDays(1) }
$horario = $dia.ToString('yyyy-MM-dd') + 'T10:00:00'
$td = Chamar POST "$Api/test-drives" @{ carroId = $idCarro; dataHora = $horario } $tokenCliente
Resultado 'Agendamento de test drive' ($td.Status -eq 201) "(status $($td.Status))"
$idTd = $td.Corpo.id
$conf = Chamar POST "$Api/test-drives" @{ carroId = $idCarro; dataHora = $horario } $tokenCliente2
Resultado 'Conflito de horario (outro cliente, mesmo carro e horario)' ($conf.Status -eq 409) "(status $($conf.Status))"
$alheio = Chamar GET "$Api/test-drives/$idTd" $null $tokenCliente2
Resultado 'Cliente nao ve agendamento de outro cliente' ($alheio.Status -eq 404) "(status $($alheio.Status))"
$canc = Chamar PATCH "$Api/test-drives/$idTd/cancelar" $null $tokenCliente
Resultado 'Cancelamento' ($canc.Status -eq 200) "(status $($canc.Status))"
$novo = Chamar POST "$Api/test-drives" @{ carroId = $idCarro; dataHora = $horario } $tokenCliente2
Resultado 'Liberacao do horario apos cancelar' ($novo.Status -eq 201) "(status $($novo.Status))"

# 17 protecao
Resultado 'Sem token -> 401' ((Chamar GET "$Api/test-drives/meus").Status -eq 401)
Resultado 'Token invalido -> 401' ((Chamar GET "$Api/test-drives/meus" $null 'abc.def.ghi').Status -eq 401)
Resultado 'Cliente em /usuarios -> 403' ((Chamar GET "$Api/usuarios" $null $tokenCliente).Status -eq 403)
Resultado 'Cliente cadastrando carro -> 403' ((Chamar POST "$Api/carros" @{ marca = 'X' } $tokenCliente).Status -eq 403)

# 18 CORS
$pre = Chamar OPTIONS "$Api/test-drives" $null $null $Origem
$ok = $pre.Cabecalhos['Access-Control-Allow-Origin'] -eq $Origem
Resultado 'CORS: preflight da origem do frontend' ($pre.Status -eq 200 -and $ok) "(status $($pre.Status))"
$ruim = Chamar OPTIONS "$Api/test-drives" $null $null 'http://site-malicioso.example'
Resultado 'CORS: origem desconhecida recusada' ($ruim.Status -eq 403 -and -not $ruim.Cabecalhos['Access-Control-Allow-Origin']) "(status $($ruim.Status))"

# 19-22 RabbitMQ + logs
Start-Sleep 3
$cl = Chamar GET "$Logs/logs" $null $tokenCliente
Resultado 'Cliente nao consulta logs -> 403' ($cl.Status -eq 403) "(status $($cl.Status))"
Resultado 'Logs sem token -> 401' ((Chamar GET "$Logs/logs").Status -eq 401)
$lg = Chamar GET "$Logs/logs" $null $tokenAdmin -origem $Origem
Resultado 'Administrador consulta logs' ($lg.Status -eq 200) "(status $($lg.Status), $($lg.Corpo.content.Count) registros)"
$acoes = @($lg.Corpo.content | ForEach-Object { $_.acao })
foreach ($a in 'LOGIN', 'USUARIO_CRIADO', 'CARRO_CRIADO', 'CARRO_ATUALIZADO', 'TEST_DRIVE_AGENDADO', 'TEST_DRIVE_CANCELADO') {
    Resultado "Log gravado pelo logs-api (via RabbitMQ): $a" ($acoes -contains $a)
}
$texto = ($lg.Corpo.content | ConvertTo-Json -Depth 5)
Resultado 'Logs nao contem senha nem token' (($texto -notmatch [regex]::Escape($senha)) -and ($texto -notmatch [regex]::Escape($tokenAdmin)))
$ultimo = $lg.Corpo.content | Where-Object { $_.acao -eq 'TEST_DRIVE_AGENDADO' } | Select-Object -First 1
Write-Host ("       exemplo: horario={0} usuario={1} acao={2} detalhes={3}" -f $ultimo.ocorridoEm, $ultimo.usuario, $ultimo.acao, $ultimo.descricao)

Write-Host ''
if ($falhas -eq 0) { Write-Host 'Todas as verificacoes passaram.' -ForegroundColor Green } else { Write-Host "$falhas verificacao(oes) falharam." -ForegroundColor Red; exit 1 }
