<#
  Valida os dados de demonstracao e as funcionalidades principais contra os JARs em execucao.
    .\deploy\validar-demo.ps1 -Fase A     # banco novo: 4 usuarios, 5 veiculos, fotos, cadastro, upload, venda, exclusao, logs
    (reiniciar os dois JARs)
    .\deploy\validar-demo.ps1 -Fase B     # depois do reinicio: nada duplicado, nada desfeito, tudo persistido
  -Fotos: pasta com as 5 fotos ORIGINAIS (somente para comparar os bytes servidos; os JARs nao a usam).
#>
param(
    [Parameter(Mandatory)][ValidateSet('A', 'B')][string]$Fase,
    [string]$Api = 'http://localhost:8080',
    [string]$Logs = 'http://localhost:8081',
    [Parameter(Mandatory)][string]$Senha,   # a senha de demonstracao (DEMO_USERS_PASSWORD do .env); nao fica no script
    [string]$Fotos = 'C:\Users\Usuario\Desktop\carros',
    [string]$Estado = (Join-Path $env:TEMP 'validar-demo-estado.json')
)
$ErrorActionPreference = 'Stop'
$falhas = 0
function Resultado($nome, $ok, $detalhe = '') {
    if ($ok) { Write-Host ("OK     {0} {1}" -f $nome, $detalhe) -ForegroundColor Green }
    else { Write-Host ("FALHA  {0} {1}" -f $nome, $detalhe) -ForegroundColor Red; $script:falhas++ }
}
function Chamar($metodo, $url, $corpo = $null, $token = $null) {
    $h = @{}; if ($token) { $h['Authorization'] = "Bearer $token" }
    try {
        $p = @{ Method = $metodo; Uri = $url; Headers = $h; UseBasicParsing = $true }
        if ($corpo) { $p.Body = ($corpo | ConvertTo-Json); $p.ContentType = 'application/json' }
        $r = Invoke-WebRequest @p
        return [pscustomobject]@{ Status = [int]$r.StatusCode; Corpo = $(if ($r.Content) { try { $r.Content | ConvertFrom-Json } catch { $null } }) }
    } catch {
        if (-not $_.Exception.Response) { throw }
        return [pscustomobject]@{ Status = [int]$_.Exception.Response.StatusCode; Corpo = $null }
    }
}
function Login($email) { (Chamar POST "$Api/auth/login" @{ email = $email; senha = $Senha }).Corpo.token }
function Md5Bytes([byte[]]$b) { ([BitConverter]::ToString([Security.Cryptography.MD5]::Create().ComputeHash($b))).Replace('-', '') }
function Foto($id) { $r = Invoke-WebRequest "$Api/carros/$id/foto" -UseBasicParsing; [pscustomobject]@{ Tipo = $r.Headers['Content-Type']; Md5 = (Md5Bytes $r.Content) ; Bytes = $r.RawContentLength } }
function Md5Arquivo($caminho) { Md5Bytes ([IO.File]::ReadAllBytes($caminho)) }
function NovaImagem($cor, $largura) {
    Add-Type -AssemblyName System.Drawing
    $arq = Join-Path $env:TEMP ("img-" + [guid]::NewGuid().ToString('N') + '.png')
    $bmp = New-Object Drawing.Bitmap $largura, 120; $g = [Drawing.Graphics]::FromImage($bmp); $g.Clear([Drawing.Color]::$cor); $g.Dispose(); $bmp.Save($arq, [Drawing.Imaging.ImageFormat]::Png); $bmp.Dispose(); $arq
}
$arquivoDoModelo = @{ '208' = 'peugeot.jpg'; 'Corsa Classic' = 'classic.jpg'; 'Sentra' = 'sentra.jpg'; 'Corolla' = 'corolla.jpg'; 'Focus Hatch' = 'fordfous.jpg' }
$emails = 'paulo@lojacarro.com', 'lucas@lojacarro.com', 'brunno@lojacarro.com', 'emanuel@lojacarro.com'

# ---------- logins (as duas fases) ----------
$tok = @{}
foreach ($e in $emails) { $tok[$e] = Login $e; Resultado "Login $e" ([bool]$tok[$e]) }
$admin = $tok['paulo@lojacarro.com']; $gerente = $tok['lucas@lojacarro.com']; $vendedor = $tok['brunno@lojacarro.com']; $cliente = $tok['emanuel@lojacarro.com']
$me = @{}; foreach ($e in $emails) { $me[$e] = (Chamar GET "$Api/auth/me" $null $tok[$e]).Corpo }
Resultado 'Perfis corretos (ADMIN, GERENTE, VENDEDOR, CLIENT)' (($me[$emails[0]].perfil -eq 'ADMIN') -and ($me[$emails[1]].perfil -eq 'GERENTE') -and ($me[$emails[2]].perfil -eq 'VENDEDOR') -and ($me[$emails[3]].perfil -eq 'CLIENT'))
Resultado 'Nomes corretos (Paulo, Lucas, Brunno, Emanuel)' (($me[$emails[0]].nome -eq 'Paulo') -and ($me[$emails[1]].nome -eq 'Lucas') -and ($me[$emails[2]].nome -eq 'Brunno') -and ($me[$emails[3]].nome -eq 'Emanuel'))
Resultado 'Permissoes: /usuarios (admin 200, gerente 200, vendedor 200, cliente 403)' (((Chamar GET "$Api/usuarios" $null $admin).Status -eq 200) -and ((Chamar GET "$Api/usuarios" $null $gerente).Status -eq 200) -and ((Chamar GET "$Api/usuarios" $null $vendedor).Status -eq 200) -and ((Chamar GET "$Api/usuarios" $null $cliente).Status -eq 403))
Resultado 'Permissoes: /contabilidade (admin 200, gerente 403, vendedor 403)' (((Chamar GET "$Api/contabilidade" $null $admin).Status -eq 200) -and ((Chamar GET "$Api/contabilidade" $null $gerente).Status -eq 403) -and ((Chamar GET "$Api/contabilidade" $null $vendedor).Status -eq 403))

$todos = (Chamar GET "$Api/carros" $null $admin).Corpo
$porModelo = @{}; foreach ($c in $todos) { $porModelo[$c.modelo] = $c }

if ($Fase -eq 'A') {
    # ---------- usuarios: sem duplicidade ----------
    $lista = (Chamar GET "$Api/usuarios" $null $admin).Corpo
    Resultado 'Cada usuario de demonstracao existe uma unica vez' (($emails | ForEach-Object { $e = $_; @($lista | Where-Object { $_.email -eq $e }).Count -eq 1 }) -notcontains $false)

    # ---------- 5 veiculos e fotos exatas ----------
    Resultado 'Cinco veiculos de demonstracao no catalogo' ($todos.Count -eq 5) "($($todos.Count))"
    $esperado = @{ '208' = @('Peugeot', 2014, 35900); 'Corsa Classic' = @('Chevrolet', 2012, 24900); 'Sentra' = @('Nissan', 2012, 34900); 'Corolla' = @('Toyota', 2020, 109900); 'Focus Hatch' = @('Ford', 2018, 65900) }
    foreach ($m in $esperado.Keys) {
        $c = $porModelo[$m]
        Resultado "Veiculo $($esperado[$m][0]) $m" ($c -and $c.marca -eq $esperado[$m][0] -and $c.status -eq 'DISPONIVEL' -and [int]$c.anoFabricacao -eq $esperado[$m][1] -and [decimal]$c.preco -eq $esperado[$m][2]) "(cor $($c.cor), $($c.quilometragem) km, $($c.combustivel), $($c.cambio))"
        $f = Foto $c.id
        Resultado "  foto do $m e exatamente o arquivo escolhido" (($f.Tipo -like 'image/jpeg*') -and ($f.Md5 -eq (Md5Arquivo (Join-Path $Fotos $arquivoDoModelo[$m])))) "($($f.Bytes) bytes)"
    }
    $visitante = (Chamar GET "$Api/carros").Corpo
    Resultado 'Visitante (sem login) ve os 5 veiculos' ($visitante.Count -eq 5)

    # ---------- novo veiculo + upload + substituicao ----------
    $novo = Chamar POST "$Api/carros" @{ marca = 'Honda'; modelo = "Civic $(Get-Random)"; anoFabricacao = 2019; anoModelo = 2019; cor = 'Azul'; quilometragem = 30000; combustivel = 'FLEX'; cambio = 'AUTOMATICO'; preco = 98000; descricao = 'Cadastrado na validacao'; status = 'DISPONIVEL' } $vendedor
    Resultado 'Novo veiculo cadastrado (vendedor)' ($novo.Status -eq 201) "(status $($novo.Status))"
    $idNovo = $novo.Corpo.id
    $img1 = NovaImagem 'Blue' 200; $up = & curl.exe -s -o NUL -w '%{http_code}' -X POST "$Api/carros/$idNovo/foto" -H "Authorization: Bearer $vendedor" -F "arquivo=@$img1;type=image/png"
    Resultado 'Upload de foto do novo veiculo' ($up -eq '200' -and (Foto $idNovo).Md5 -eq (Md5Arquivo $img1)) "(status $up)"
    $img2 = NovaImagem 'Green' 310; $idPeugeot = $porModelo['208'].id
    $sub = & curl.exe -s -o NUL -w '%{http_code}' -X POST "$Api/carros/$idPeugeot/foto" -H "Authorization: Bearer $admin" -F "arquivo=@$img2;type=image/png"
    Resultado 'Substituicao da foto de um veiculo de demonstracao' ($sub -eq '200' -and (Foto $idPeugeot).Md5 -eq (Md5Arquivo $img2)) "(status $sub)"
    $txt = Join-Path $env:TEMP 'nao-e-imagem.png'; 'texto' | Set-Content $txt
    $ruim = & curl.exe -s -o NUL -w '%{http_code}' -X POST "$Api/carros/$idNovo/foto" -H "Authorization: Bearer $vendedor" -F "arquivo=@$txt;type=image/png"
    Resultado 'Arquivo que nao e imagem e recusado' ($ruim -eq '415') "(status $ruim)"
    $edit = Chamar PUT "$Api/carros/$idNovo" @{ marca = 'Honda'; modelo = $novo.Corpo.modelo; anoFabricacao = 2019; anoModelo = 2019; cor = 'Vermelho'; quilometragem = 31000; combustivel = 'FLEX'; cambio = 'AUTOMATICO'; preco = 97000; descricao = 'Editado'; status = 'DISPONIVEL' } $admin
    Resultado 'Edicao de veiculo' ($edit.Status -eq 200 -and $edit.Corpo.cor -eq 'Vermelho')
    $busca = (Chamar GET "$Api/carros?marca=Toyota").Corpo
    Resultado 'Filtro por marca (Toyota)' (@($busca).Count -eq 1 -and $busca[0].modelo -eq 'Corolla')

    # ---------- cliente, test drive, venda, exclusao logica ----------
    $emailNovo = "novo$(Get-Random)@teste.local"
    $reg = Chamar POST "$Api/auth/register" @{ nome = 'Cliente Novo'; email = $emailNovo; senha = 'SenhaCliente123' }
    Resultado 'Cadastro de novo cliente' ($reg.Status -eq 201)
    $dia = (Get-Date).AddDays(3); while ($dia.DayOfWeek -eq 'Sunday') { $dia = $dia.AddDays(1) }
    $td = Chamar POST "$Api/test-drives" @{ carroId = $porModelo['Corolla'].id; dataHora = $dia.ToString('yyyy-MM-dd') + 'T10:00:00' } $cliente
    Resultado 'Agendamento de test drive (Emanuel, Corolla)' ($td.Status -eq 201)
    $cn = Chamar PATCH "$Api/test-drives/$($td.Corpo.id)/cancelar" $null $cliente
    Resultado 'Cancelamento do test drive' ($cn.Status -eq 200)
    $idSentra = $porModelo['Sentra'].id
    $v = Chamar POST "$Api/vendas" @{ carroId = $idSentra; usuarioId = $me[$emails[3]].id; valor = 33000 } $vendedor
    Resultado 'Venda do Sentra (vendedor)' ($v.Status -eq 201)
    Resultado 'Sentra passou a VENDIDO' ((Chamar GET "$Api/carros/$idSentra" $null $admin).Corpo.status -eq 'VENDIDO')
    $idCorsa = $porModelo['Corsa Classic'].id
    Resultado 'Exclusao logica do Corsa Classic (admin)' ((Chamar DELETE "$Api/carros/$idCorsa" $null $admin).Status -eq 204)

    # ---------- logs pelo RabbitMQ ----------
    Start-Sleep 4
    $lg = Chamar GET "$Logs/logs" $null $admin
    $acoes = @($lg.Corpo.content | ForEach-Object { $_.acao })
    Resultado 'Administrador consulta os logs (logs-api)' ($lg.Status -eq 200) "($($lg.Corpo.content.Count) registros)"
    foreach ($a in 'LOGIN', 'USUARIO_CRIADO', 'CARRO_CRIADO', 'CARRO_ATUALIZADO', 'CARRO_FOTO_ATUALIZADA', 'CARRO_STATUS_ALTERADO', 'CARRO_EXCLUIDO', 'TEST_DRIVE_AGENDADO', 'TEST_DRIVE_CANCELADO', 'VENDA_CRIADA') {
        Resultado "Log recebido pelo RabbitMQ e gravado: $a" ($acoes -contains $a)
    }
    Resultado 'Cliente nao consulta os logs' ((Chamar GET "$Logs/logs" $null $cliente).Status -eq 403)

    @{ idNovo = $idNovo; idPeugeot = $idPeugeot; idSentra = $idSentra; idCorsa = $idCorsa; md5Novo = (Md5Arquivo $img1); md5Peugeot = (Md5Arquivo $img2); emailNovo = $emailNovo } | ConvertTo-Json | Set-Content $Estado
    Write-Host "`nEstado salvo em $Estado. Reinicie os dois JARs e rode -Fase B." -ForegroundColor Cyan
}
else {
    $s = Get-Content $Estado -Raw | ConvertFrom-Json
    $lista = (Chamar GET "$Api/usuarios" $null $admin).Corpo
    Resultado 'Apos reiniciar: usuarios de demonstracao sem duplicar' (($emails | ForEach-Object { $e = $_; @($lista | Where-Object { $_.email -eq $e }).Count -eq 1 }) -notcontains $false)
    Resultado 'Apos reiniciar: cliente cadastrado antes continua existindo' (@($lista | Where-Object { $_.email -eq $s.emailNovo }).Count -eq 1)
    Resultado 'Apos reiniciar: 5 veiculos (4 demo restantes + 1 novo), sem recriar o excluido' ($todos.Count -eq 5 -and -not $porModelo.ContainsKey('Corsa Classic')) "($($todos.Count): $((($todos | ForEach-Object { $_.modelo }) -join ', ')))"
    Resultado 'Apos reiniciar: Sentra vendido continua VENDIDO' ($porModelo['Sentra'].status -eq 'VENDIDO')
    Resultado 'Apos reiniciar: Corsa excluido continua excluido (404)' ((Chamar GET "$Api/carros/$($s.idCorsa)" $null $admin).Status -eq 404)
    Resultado 'Apos reiniciar: foto substituida do Peugeot foi preservada' ((Foto $s.idPeugeot).Md5 -eq $s.md5Peugeot)
    Resultado 'Apos reiniciar: veiculo novo e sua foto persistem' ((Foto $s.idNovo).Md5 -eq $s.md5Novo)
    foreach ($m in 'Corolla', 'Focus Hatch') {
        Resultado "Apos reiniciar: foto do $m continua a original" ((Foto $porModelo[$m].id).Md5 -eq (Md5Arquivo (Join-Path $Fotos $arquivoDoModelo[$m])))
    }
    Resultado 'Apos reiniciar: visitante ve os 3 DISPONIVEIS + o novo' ((Chamar GET "$Api/carros").Corpo.Count -eq 4)
}
Write-Host ''
if ($falhas -eq 0) { Write-Host 'Todas as verificacoes passaram.' -ForegroundColor Green } else { Write-Host "$falhas verificacao(oes) falharam." -ForegroundColor Red; exit 1 }
